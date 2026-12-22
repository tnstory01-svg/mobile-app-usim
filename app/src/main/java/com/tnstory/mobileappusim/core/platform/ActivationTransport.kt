package com.tnstory.mobileappusim.core.platform

import android.app.Activity
import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import com.tnstory.mobileappusim.core.security.OneUseActivationSubmission
import kotlinx.coroutines.flow.StateFlow

/**
 * Pure state machine implementing the exact eSIM activation callback algebra.
 * Distinguishes app-local dispatch, Android initial/terminal callbacks,
 * non-terminal resolution UI return, management UI return, and 5-minute timeout.
 */
class ActivationCallbackReducer {
    enum class Stage {
        IDLE,
        SUBMITTING,
        DISPATCHED,
        NEEDS_RESOLUTION,
        AWAITING_TERMINAL,
        TERMINAL,
    }

    enum class CallbackKind {
        OK,
        RESOLVABLE_ERROR,
        ERROR,
    }

    data class ActivationState(
        val operationId: String? = null,
        val stage: Stage = Stage.IDLE,
        val outcome: PlatformActivationOutcome = PlatformActivationOutcome.Idle,
        val startedAtMillis: Long? = null,
        val deadlineAtMillis: Long? = null,
        val resolutionUsed: Boolean = false,
    ) {
        val hasActiveOperation: Boolean
            get() = operationId != null && (
                stage == Stage.SUBMITTING ||
                    stage == Stage.DISPATCHED ||
                    stage == Stage.NEEDS_RESOLUTION ||
                    stage == Stage.AWAITING_TERMINAL
                )
    }

    data class CallbackTransition(
        val state: ActivationState,
        val shouldAllowResolution: Boolean,
        val accepted: Boolean,
    )

    data class ResolutionTransition(
        val state: ActivationState,
        val accepted: Boolean,
    )

    fun beginSubmission(
        current: ActivationState,
        operationId: String,
        nowMillis: Long,
    ): ActivationState? {
        if (current.hasActiveOperation) {
            return null
        }
        return ActivationState(
            operationId = operationId,
            stage = Stage.SUBMITTING,
            outcome = PlatformActivationOutcome.AppSubmissionStarted,
            startedAtMillis = nowMillis,
            deadlineAtMillis = nowMillis + TIMEOUT_MILLIS,
            resolutionUsed = false,
        )
    }

    fun markDispatched(
        current: ActivationState,
        operationId: String,
        nowMillis: Long,
    ): ActivationState {
        if (current.operationId != operationId || current.stage != Stage.SUBMITTING) {
            return current
        }
        val started = current.startedAtMillis ?: nowMillis
        val deadline = current.deadlineAtMillis ?: (started + TIMEOUT_MILLIS)
        return current.copy(
            stage = Stage.DISPATCHED,
            outcome = PlatformActivationOutcome.AppSubmissionDispatched(
                operationId = operationId,
                startedAtMillis = started,
                deadlineAtMillis = deadline,
            ),
            startedAtMillis = started,
            deadlineAtMillis = deadline,
        )
    }

    fun failLocally(
        current: ActivationState,
        reason: PlatformActivationOutcome.LocalSubmissionFailureReason,
    ): ActivationState = ActivationState(
        operationId = null,
        stage = Stage.TERMINAL,
        outcome = PlatformActivationOutcome.AppSubmissionFailedLocally(reason),
        startedAtMillis = null,
        deadlineAtMillis = null,
        resolutionUsed = current.resolutionUsed,
    )

    fun expireTimedOut(
        current: ActivationState,
        nowMillis: Long,
    ): ActivationState {
        val deadline = current.deadlineAtMillis ?: return current
        return if (current.hasActiveOperation && nowMillis >= deadline) {
            ActivationState(
                operationId = null,
                stage = Stage.TERMINAL,
                outcome = PlatformActivationOutcome.PlatformOutcomeUnknown,
                startedAtMillis = null,
                deadlineAtMillis = null,
                resolutionUsed = current.resolutionUsed,
            )
        } else {
            current
        }
    }

    fun onCallback(
        current: ActivationState,
        operationId: String,
        kind: CallbackKind,
        nowMillis: Long,
    ): CallbackTransition {
        val afterTimeout = expireTimedOut(current, nowMillis)
        if (afterTimeout !== current) {
            return CallbackTransition(
                state = afterTimeout,
                shouldAllowResolution = false,
                accepted = false,
            )
        }
        if (operationId != current.operationId) {
            return CallbackTransition(
                state = current,
                shouldAllowResolution = false,
                accepted = false,
            )
        }

        return when (current.stage) {
            Stage.SUBMITTING, Stage.DISPATCHED -> when (kind) {
                CallbackKind.OK -> CallbackTransition(
                    state = ActivationState(
                        operationId = null,
                        stage = Stage.TERMINAL,
                        outcome = PlatformActivationOutcome.InitialCallbackOk,
                    ),
                    shouldAllowResolution = false,
                    accepted = true,
                )
                CallbackKind.RESOLVABLE_ERROR -> {
                    val allowResolution = !current.resolutionUsed
                    CallbackTransition(
                        state = current.copy(
                            stage = Stage.NEEDS_RESOLUTION,
                            outcome = PlatformActivationOutcome.InitialCallbackResolvableError(
                                operationId = operationId,
                                canLaunchResolution = allowResolution,
                            ),
                        ),
                        shouldAllowResolution = allowResolution,
                        accepted = true,
                    )
                }
                CallbackKind.ERROR -> CallbackTransition(
                    state = ActivationState(
                        operationId = null,
                        stage = Stage.TERMINAL,
                        outcome = PlatformActivationOutcome.InitialCallbackError,
                    ),
                    shouldAllowResolution = false,
                    accepted = true,
                )
            }

            Stage.AWAITING_TERMINAL -> when (kind) {
                CallbackKind.OK -> CallbackTransition(
                    state = ActivationState(
                        operationId = null,
                        stage = Stage.TERMINAL,
                        outcome = PlatformActivationOutcome.ResolutionCallbackOk,
                        resolutionUsed = current.resolutionUsed,
                    ),
                    shouldAllowResolution = false,
                    accepted = true,
                )
                CallbackKind.RESOLVABLE_ERROR -> CallbackTransition(
                    state = ActivationState(
                        operationId = null,
                        stage = Stage.TERMINAL,
                        outcome = PlatformActivationOutcome.ResolutionCallbackResolvableError,
                        resolutionUsed = current.resolutionUsed,
                    ),
                    shouldAllowResolution = false,
                    accepted = true,
                )
                CallbackKind.ERROR -> CallbackTransition(
                    state = ActivationState(
                        operationId = null,
                        stage = Stage.TERMINAL,
                        outcome = PlatformActivationOutcome.ResolutionCallbackError,
                        resolutionUsed = current.resolutionUsed,
                    ),
                    shouldAllowResolution = false,
                    accepted = true,
                )
            }

            Stage.IDLE, Stage.NEEDS_RESOLUTION, Stage.TERMINAL -> CallbackTransition(
                state = current,
                shouldAllowResolution = false,
                accepted = false,
            )
        }
    }

    fun beginResolution(
        current: ActivationState,
        operationId: String,
    ): ResolutionTransition {
        if (current.operationId != operationId ||
            current.stage != Stage.NEEDS_RESOLUTION ||
            current.resolutionUsed
        ) {
            return ResolutionTransition(state = current, accepted = false)
        }
        return ResolutionTransition(
            state = current.copy(
                stage = Stage.AWAITING_TERMINAL,
                outcome = PlatformActivationOutcome.ResolutionUiLaunched(operationId),
                resolutionUsed = true,
            ),
            accepted = true,
        )
    }

    fun failResolutionLaunch(current: ActivationState): ActivationState = ActivationState(
        operationId = null,
        stage = Stage.TERMINAL,
        outcome = PlatformActivationOutcome.ResolutionLaunchFailedLocally,
        resolutionUsed = true,
    )

    fun onResolutionActivityReturned(
        current: ActivationState,
        resultCode: Int,
    ): ActivationState {
        return if (current.stage == Stage.AWAITING_TERMINAL && current.operationId != null) {
            // Non-terminal return: keep awaiting the framework callback until timeout.
            current.copy(
                outcome = PlatformActivationOutcome.ResolutionUiReturned(resultCode),
            )
        } else {
            current
        }
    }

    fun recordManagementReturn(current: ActivationState): ActivationState {
        // Management Settings never proves activation and must not clobber an active callback wait.
        return if (current.hasActiveOperation) {
            current
        } else {
            current.copy(
                stage = Stage.TERMINAL,
                outcome = PlatformActivationOutcome.ManagementUiReturned,
                operationId = null,
                startedAtMillis = null,
                deadlineAtMillis = null,
            )
        }
    }

    companion object {
        const val TIMEOUT_MILLIS: Long = 5L * 60L * 1000L
    }
}

/** Port abstracting the public Android eUICC download and resolution flow. */
interface ActivationTransport {
    val outcome: StateFlow<PlatformActivationOutcome>
    val deadlineAtMillis: StateFlow<Long?>

    fun submit(submission: OneUseActivationSubmission): Boolean
    fun launchResolution(activity: Activity): Boolean
    fun onResolutionActivityResult(resultCode: Int)
    fun checkTimeout(nowMillis: Long = System.currentTimeMillis())
    fun recordManagementUiReturn()
    fun resetForRetry()
}
