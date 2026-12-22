package com.tnstory.mobileappusim.core.platform

import android.annotation.SuppressLint
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.telephony.euicc.DownloadableSubscription
import android.telephony.euicc.EuiccManager
import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import com.tnstory.mobileappusim.core.security.OneUseActivationSubmission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Public Android eUICC transport using [DownloadableSubscription.forActivationCode] and
 * [EuiccManager.downloadSubscription] with `switchAfterDownload = false` to protect the
 * user's active physical USIM.
 *
 * Persists only non-secret operation correlation tokens and status outcomes.
 */
class EuiccActivationTransport(
    private val context: Context,
    private val capabilityChecker: EsimCapabilityChecker,
    private val resolutionCoordinator: ResolutionCoordinator = ResolutionCoordinator(),
    private val reducer: ActivationCallbackReducer = ActivationCallbackReducer(),
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : ActivationTransport {
    private val lock = Any()
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var state: ActivationCallbackReducer.ActivationState = restoreState()

    private val _outcome = MutableStateFlow(state.outcome)
    override val outcome: StateFlow<PlatformActivationOutcome> = _outcome.asStateFlow()

    private val _deadlineAtMillis = MutableStateFlow(state.deadlineAtMillis)
    override val deadlineAtMillis: StateFlow<Long?> = _deadlineAtMillis.asStateFlow()

    init {
        checkTimeout(clockMillis())
    }

    override fun submit(submission: OneUseActivationSubmission): Boolean {
        if (submission.isConsumed) {
            synchronized(lock) {
                updateState(
                    reducer.failLocally(
                        state,
                        PlatformActivationOutcome.LocalSubmissionFailureReason.SUBMISSION_CONSUMED,
                    ),
                )
            }
            return false
        }

        val now = clockMillis()
        synchronized(lock) {
            updateState(reducer.expireTimedOut(state, now))
            if (state.hasActiveOperation) {
                submission.discard()
                return false
            }

            val capability = capabilityChecker.check()
            if (!capability.hasEsimHardwareFeature) {
                submission.discard()
                updateState(
                    reducer.failLocally(
                        state,
                        PlatformActivationOutcome.LocalSubmissionFailureReason.ESIM_UNSUPPORTED,
                    ),
                )
                return false
            }
            if (!capability.isEuiccEnabled) {
                submission.discard()
                updateState(
                    reducer.failLocally(
                        state,
                        PlatformActivationOutcome.LocalSubmissionFailureReason.ESIM_DISABLED,
                    ),
                )
                return false
            }

            val manager = context.getSystemService(EuiccManager::class.java)
            if (manager == null) {
                submission.discard()
                updateState(
                    reducer.failLocally(
                        state,
                        PlatformActivationOutcome.LocalSubmissionFailureReason.ESIM_DISABLED,
                    ),
                )
                return false
            }

            resolutionCoordinator.clear()
            val operationId = UUID.randomUUID().toString()
            val submittingState = reducer.beginSubmission(state, operationId, now) ?: run {
                submission.discard()
                return false
            }
            updateState(submittingState)

            return try {
                submission.consume { encodedBody ->
                    dispatchDownloadSubscription(
                        manager = manager,
                        encodedBody = encodedBody,
                        callbackIntent = callbackPendingIntent(operationId),
                    )
                }
                updateState(reducer.markDispatched(state, operationId, clockMillis()))
                true
            } catch (_: SecurityException) {
                updateState(
                    reducer.failLocally(
                        state,
                        PlatformActivationOutcome.LocalSubmissionFailureReason.REQUEST_REJECTED,
                    ),
                )
                false
            } catch (_: IllegalArgumentException) {
                updateState(
                    reducer.failLocally(
                        state,
                        PlatformActivationOutcome.LocalSubmissionFailureReason.REQUEST_REJECTED,
                    ),
                )
                false
            } catch (_: IllegalStateException) {
                updateState(
                    reducer.failLocally(
                        state,
                        PlatformActivationOutcome.LocalSubmissionFailureReason.SUBMISSION_CONSUMED,
                    ),
                )
                false
            }
        }
    }

    /**
     * Handles callbacks delivered to [EuiccCallbackReceiver].
     * Returns true when a resolvable callback is ready for user-mediated resolution.
     */
    fun onSystemCallback(
        operationId: String,
        resultCode: Int,
        callbackIntent: Intent,
        nowMillis: Long = clockMillis(),
    ): Boolean {
        val kind = when (resultCode) {
            EuiccManager.EMBEDDED_SUBSCRIPTION_RESULT_OK ->
                ActivationCallbackReducer.CallbackKind.OK
            EuiccManager.EMBEDDED_SUBSCRIPTION_RESULT_RESOLVABLE_ERROR ->
                ActivationCallbackReducer.CallbackKind.RESOLVABLE_ERROR
            else -> ActivationCallbackReducer.CallbackKind.ERROR
        }

        synchronized(lock) {
            val transition = reducer.onCallback(state, operationId, kind, nowMillis)
            if (transition.shouldAllowResolution) {
                resolutionCoordinator.storePending(operationId, callbackIntent)
            } else if (!transition.state.hasActiveOperation) {
                resolutionCoordinator.clear()
            }
            updateState(transition.state)
            return transition.shouldAllowResolution
        }
    }

    override fun launchResolution(activity: Activity): Boolean {
        synchronized(lock) {
            val operationId = state.operationId ?: return false
            val callbackIntent = resolutionCoordinator.consumeForOperation(operationId)
            if (callbackIntent == null) {
                updateState(reducer.failResolutionLaunch(state))
                return false
            }

            val transition = reducer.beginResolution(state, operationId)
            if (!transition.accepted) {
                return false
            }
            updateState(transition.state)

            val manager = context.getSystemService(EuiccManager::class.java)
            if (manager == null) {
                updateState(reducer.failResolutionLaunch(state))
                return false
            }

            return try {
                manager.startResolutionActivity(
                    activity,
                    RESOLUTION_REQUEST_CODE,
                    callbackIntent,
                    callbackPendingIntent(operationId),
                )
                true
            } catch (_: IllegalArgumentException) {
                updateState(reducer.failResolutionLaunch(state))
                false
            } catch (_: IntentSender.SendIntentException) {
                updateState(reducer.failResolutionLaunch(state))
                false
            } catch (_: SecurityException) {
                updateState(reducer.failResolutionLaunch(state))
                false
            }
        }
    }

    override fun onResolutionActivityResult(resultCode: Int) {
        synchronized(lock) {
            updateState(reducer.onResolutionActivityReturned(state, resultCode))
        }
    }

    override fun checkTimeout(nowMillis: Long) {
        synchronized(lock) {
            val next = reducer.expireTimedOut(state, nowMillis)
            if (next !== state) {
                resolutionCoordinator.clear()
                updateState(next)
            }
        }
    }

    override fun recordManagementUiReturn() {
        synchronized(lock) {
            updateState(reducer.recordManagementReturn(state))
        }
    }

    override fun resetForRetry() {
        synchronized(lock) {
            if (!state.hasActiveOperation) {
                resolutionCoordinator.clear()
                updateState(ActivationCallbackReducer.ActivationState())
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun dispatchDownloadSubscription(
        manager: EuiccManager,
        encodedBody: String,
        callbackIntent: PendingIntent,
    ) {
        // Unaffiliated Play Store apps cannot be granted signature|privileged
        // WRITE_EMBEDDED_SUBSCRIPTIONS. Android handles this call via carrier privileges
        // or EMBEDDED_SUBSCRIPTION_RESULT_RESOLVABLE_ERROR user consent; SecurityException
        // is explicitly caught by the caller. switchAfterDownload is ALWAYS false to protect
        // the active physical USIM.
        manager.downloadSubscription(
            DownloadableSubscription.forActivationCode(encodedBody),
            false,
            callbackIntent,
        )
    }

    private fun callbackPendingIntent(operationId: String): PendingIntent {
        val intent = Intent(context, EuiccCallbackReceiver::class.java)
            .setAction(EuiccCallbackReceiver.ACTION_DOWNLOAD_CALLBACK)
            .setData(Uri.parse("mobileappusim://euicc-callback/$operationId"))
            .putExtra(EuiccCallbackReceiver.EXTRA_OPERATION_ID, operationId)
        return PendingIntent.getBroadcast(
            context,
            operationId.hashCode(),
            intent,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
    }

    private fun updateState(next: ActivationCallbackReducer.ActivationState) {
        state = next
        _outcome.value = next.outcome
        _deadlineAtMillis.value = next.deadlineAtMillis
        persistState(next)
    }

    private fun persistState(current: ActivationCallbackReducer.ActivationState) {
        val token = outcomeToToken(current.outcome)
        prefs.edit()
            .putString(KEY_STAGE, current.stage.name)
            .putString(KEY_OUTCOME_TOKEN, token)
            .putBoolean(KEY_RESOLUTION_USED, current.resolutionUsed)
            .apply {
                if (current.operationId != null) {
                    putString(KEY_OPERATION_ID, current.operationId)
                } else {
                    remove(KEY_OPERATION_ID)
                }
                if (current.startedAtMillis != null) {
                    putLong(KEY_STARTED_AT, current.startedAtMillis)
                } else {
                    remove(KEY_STARTED_AT)
                }
                if (current.deadlineAtMillis != null) {
                    putLong(KEY_DEADLINE_AT, current.deadlineAtMillis)
                } else {
                    remove(KEY_DEADLINE_AT)
                }
            }
            .apply()
    }

    private fun restoreState(): ActivationCallbackReducer.ActivationState {
        val stageName = prefs.getString(KEY_STAGE, null) ?: return ActivationCallbackReducer.ActivationState()
        val stage = runCatching { ActivationCallbackReducer.Stage.valueOf(stageName) }
            .getOrDefault(ActivationCallbackReducer.Stage.IDLE)
        val operationId = prefs.getString(KEY_OPERATION_ID, null)
        val started = if (prefs.contains(KEY_STARTED_AT)) prefs.getLong(KEY_STARTED_AT, 0L) else null
        val deadline = if (prefs.contains(KEY_DEADLINE_AT)) prefs.getLong(KEY_DEADLINE_AT, 0L) else null
        val resolutionUsed = prefs.getBoolean(KEY_RESOLUTION_USED, false)
        val token = prefs.getString(KEY_OUTCOME_TOKEN, null)
        val restoredOutcome = tokenToOutcome(token, operationId, started, deadline, resolutionUsed)
        return ActivationCallbackReducer.ActivationState(
            operationId = operationId,
            stage = if (operationId == null && stage != ActivationCallbackReducer.Stage.TERMINAL) {
                ActivationCallbackReducer.Stage.IDLE
            } else {
                stage
            },
            outcome = restoredOutcome,
            startedAtMillis = started,
            deadlineAtMillis = deadline,
            resolutionUsed = resolutionUsed,
        )
    }

    private fun outcomeToToken(outcome: PlatformActivationOutcome): String = when (outcome) {
        PlatformActivationOutcome.Idle -> "IDLE"
        PlatformActivationOutcome.AppSubmissionStarted -> "APP_SUBMITTING"
        is PlatformActivationOutcome.AppSubmissionFailedLocally -> "LOCAL_FAIL:${outcome.reason.name}"
        is PlatformActivationOutcome.AppSubmissionDispatched -> "DISPATCHED"
        PlatformActivationOutcome.InitialCallbackOk -> "INIT_OK"
        is PlatformActivationOutcome.InitialCallbackResolvableError -> "INIT_RESOLVABLE"
        PlatformActivationOutcome.InitialCallbackError -> "INIT_ERROR"
        PlatformActivationOutcome.ResolutionLaunchFailedLocally -> "RES_LAUNCH_FAIL"
        is PlatformActivationOutcome.ResolutionUiLaunched -> "RES_LAUNCHED"
        is PlatformActivationOutcome.ResolutionUiReturned -> "RES_RETURNED:${outcome.resultCode}"
        PlatformActivationOutcome.ResolutionCallbackOk -> "RES_OK"
        PlatformActivationOutcome.ResolutionCallbackResolvableError -> "RES_RESOLVABLE"
        PlatformActivationOutcome.ResolutionCallbackError -> "RES_ERROR"
        PlatformActivationOutcome.PlatformOutcomeUnknown -> "UNKNOWN"
        PlatformActivationOutcome.ManagementUiReturned -> "MGMT_RETURNED"
    }

    private fun tokenToOutcome(
        token: String?,
        operationId: String?,
        started: Long?,
        deadline: Long?,
        resolutionUsed: Boolean,
    ): PlatformActivationOutcome {
        if (token == null) return PlatformActivationOutcome.Idle
        return when {
            token == "IDLE" -> PlatformActivationOutcome.Idle
            token == "APP_SUBMITTING" -> PlatformActivationOutcome.AppSubmissionStarted
            token.startsWith("LOCAL_FAIL:") -> {
                val reason = runCatching {
                    PlatformActivationOutcome.LocalSubmissionFailureReason.valueOf(
                        token.removePrefix("LOCAL_FAIL:"),
                    )
                }.getOrDefault(PlatformActivationOutcome.LocalSubmissionFailureReason.REQUEST_REJECTED)
                PlatformActivationOutcome.AppSubmissionFailedLocally(reason)
            }
            token == "DISPATCHED" && operationId != null && started != null && deadline != null ->
                PlatformActivationOutcome.AppSubmissionDispatched(operationId, started, deadline)
            token == "INIT_OK" -> PlatformActivationOutcome.InitialCallbackOk
            token == "INIT_RESOLVABLE" && operationId != null ->
                PlatformActivationOutcome.InitialCallbackResolvableError(
                    operationId = operationId,
                    // In-memory callback Intent does not survive process death; avoid false affordance.
                    canLaunchResolution = !resolutionUsed && resolutionCoordinator.hasPendingFor(operationId),
                )
            token == "INIT_ERROR" -> PlatformActivationOutcome.InitialCallbackError
            token == "RES_LAUNCH_FAIL" -> PlatformActivationOutcome.ResolutionLaunchFailedLocally
            token == "RES_LAUNCHED" && operationId != null ->
                PlatformActivationOutcome.ResolutionUiLaunched(operationId)
            token.startsWith("RES_RETURNED:") -> {
                val code = token.removePrefix("RES_RETURNED:").toIntOrNull() ?: Activity.RESULT_CANCELED
                PlatformActivationOutcome.ResolutionUiReturned(code)
            }
            token == "RES_OK" -> PlatformActivationOutcome.ResolutionCallbackOk
            token == "RES_RESOLVABLE" -> PlatformActivationOutcome.ResolutionCallbackResolvableError
            token == "RES_ERROR" -> PlatformActivationOutcome.ResolutionCallbackError
            token == "UNKNOWN" -> PlatformActivationOutcome.PlatformOutcomeUnknown
            token == "MGMT_RETURNED" -> PlatformActivationOutcome.ManagementUiReturned
            else -> PlatformActivationOutcome.Idle
        }
    }

    companion object {
        const val RESOLUTION_REQUEST_CODE: Int = 2001
        private const val PREFS_NAME = "activation_transport_state"
        private const val KEY_OPERATION_ID = "operation_id"
        private const val KEY_STAGE = "stage"
        private const val KEY_OUTCOME_TOKEN = "outcome_token"
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_DEADLINE_AT = "deadline_at"
        private const val KEY_RESOLUTION_USED = "resolution_used"
    }
}
