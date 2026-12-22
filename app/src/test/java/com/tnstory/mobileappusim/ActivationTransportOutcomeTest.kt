package com.tnstory.mobileappusim

import com.tnstory.mobileappusim.core.model.EvidenceLevel
import com.tnstory.mobileappusim.core.model.EvidenceSource
import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import com.tnstory.mobileappusim.core.platform.ActivationCallbackReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationTransportOutcomeTest {
    private val reducer = ActivationCallbackReducer()

    @Test
    fun dispatchIsAppLocalAndUnverifiedUntilPlatformCallbackArrives() {
        val started = reducer.beginSubmission(ActivationCallbackReducer.ActivationState(), "op-1", 1000L)!!
        assertEquals(EvidenceLevel.UNVERIFIED, started.outcome.evidenceLevel)

        val dispatched = reducer.markDispatched(started, "op-1", 1010L)
        assertTrue(dispatched.outcome is PlatformActivationOutcome.AppSubmissionDispatched)
        assertEquals(EvidenceLevel.UNVERIFIED, dispatched.outcome.evidenceLevel)
        assertEquals(EvidenceSource.LOCAL_COMPONENT, dispatched.outcome.evidenceSource)
        assertTrue(dispatched.hasActiveOperation)

        // Duplicate submission rejected while active
        assertNull(reducer.beginSubmission(dispatched, "op-2", 1020L))
    }

    @Test
    fun staleOperationCallbackIsIgnoredAndResolvableRunsAtMostOnce() {
        val dispatched = reducer.markDispatched(
            reducer.beginSubmission(ActivationCallbackReducer.ActivationState(), "op-1", 0L)!!,
            "op-1",
            1L,
        )

        val stale = reducer.onCallback(dispatched, "old-op", ActivationCallbackReducer.CallbackKind.OK, 2L)
        assertFalse(stale.accepted)
        assertTrue(stale.state.hasActiveOperation)

        val resolvable = reducer.onCallback(
            dispatched,
            "op-1",
            ActivationCallbackReducer.CallbackKind.RESOLVABLE_ERROR,
            3L,
        )
        assertTrue(resolvable.accepted)
        assertTrue(resolvable.shouldAllowResolution)
        assertEquals(EvidenceLevel.CONFIRMED_PLATFORM, resolvable.state.outcome.evidenceLevel)

        val launched = reducer.beginResolution(resolvable.state, "op-1")
        assertTrue(launched.accepted)
        assertTrue(launched.state.resolutionUsed)

        // Resolution return is non-terminal and unverified
        val returned = reducer.onResolutionActivityReturned(launched.state, -1)
        assertTrue(returned.hasActiveOperation)
        assertTrue(returned.outcome is PlatformActivationOutcome.ResolutionUiReturned)
        assertEquals(EvidenceLevel.UNVERIFIED, returned.outcome.evidenceLevel)
        assertEquals(EvidenceSource.FRAMEWORK_ACTIVITY_RETURN, returned.outcome.evidenceSource)

        // Terminal resolvable callback must NOT allow a second resolution launch
        val terminal = reducer.onCallback(
            returned,
            "op-1",
            ActivationCallbackReducer.CallbackKind.RESOLVABLE_ERROR,
            10L,
        )
        assertTrue(terminal.accepted)
        assertFalse(terminal.shouldAllowResolution)
        assertFalse(terminal.state.hasActiveOperation)
        assertEquals(PlatformActivationOutcome.ResolutionCallbackResolvableError, terminal.state.outcome)
    }

    @Test
    fun timeoutTransitionsToUnknownAndIgnoresLateCallback() {
        val dispatched = reducer.markDispatched(
            reducer.beginSubmission(ActivationCallbackReducer.ActivationState(), "op-t", 100L)!!,
            "op-t",
            100L,
        )
        val deadline = 100L + ActivationCallbackReducer.TIMEOUT_MILLIS

        val late = reducer.onCallback(
            dispatched,
            "op-t",
            ActivationCallbackReducer.CallbackKind.OK,
            deadline,
        )
        assertFalse(late.accepted)
        assertFalse(late.state.hasActiveOperation)
        assertEquals(PlatformActivationOutcome.PlatformOutcomeUnknown, late.state.outcome)
        assertEquals(EvidenceLevel.UNVERIFIED, late.state.outcome.evidenceLevel)
    }

    @Test
    fun managementUiReturnIsUnverifiedAndDoesNotClobberActiveOperation() {
        val idleReturn = reducer.recordManagementReturn(ActivationCallbackReducer.ActivationState())
        assertEquals(PlatformActivationOutcome.ManagementUiReturned, idleReturn.outcome)
        assertEquals(EvidenceLevel.UNVERIFIED, idleReturn.outcome.evidenceLevel)

        val dispatched = reducer.markDispatched(
            reducer.beginSubmission(ActivationCallbackReducer.ActivationState(), "op-m", 0L)!!,
            "op-m",
            1L,
        )
        val whileActive = reducer.recordManagementReturn(dispatched)
        assertTrue(whileActive.hasActiveOperation)
        assertTrue(whileActive.outcome is PlatformActivationOutcome.AppSubmissionDispatched)
    }
}
