package com.tnstory.mobileappusim

import com.tnstory.mobileappusim.core.security.SensitiveResourceScope
import com.tnstory.mobileappusim.feature.importgift.QrDecodeCoordinator
import com.tnstory.mobileappusim.feature.importgift.QrDecodeResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MlKitGenerationLifecycleTest {

    @Test
    fun singleFlightRejectsSecondConcurrentTaskAndReleasesDuplicateInput() = runTest {
        val scope = SensitiveResourceScope()
        val coordinator = QrDecodeCoordinator(scope, backgroundScope, timeoutMillis = 5_000L)
        var firstReleased = 0
        var secondReleased = 0
        var finishFirst: ((QrDecodeResult) -> Unit)? = null
        val results = mutableListOf<QrDecodeResult>()

        val started1 = coordinator.startDecode(
            input = "img1",
            releaseInput = { firstReleased += 1 },
            launchDetector = { _, onComplete -> finishFirst = onComplete },
            onResult = { results.add(it) },
        )
        assertTrue(started1)

        val started2 = coordinator.startDecode(
            input = "img2",
            releaseInput = { secondReleased += 1 },
            launchDetector = { _, _ -> throw AssertionError("Must not launch second detector") },
            onResult = { results.add(it) },
        )
        assertFalse(started2)
        assertEquals(1, secondReleased)
        assertEquals(listOf(QrDecodeResult.Busy), results)
        // First task's input must still not be released early.
        assertEquals(0, firstReleased)

        // Late completion of invalidated first task still releases input once, suppresses result.
        finishFirst?.invoke(QrDecodeResult.DecodedRaw("LPA:1\$a.b\$M1"))
        assertEquals(1, firstReleased)
        assertEquals(listOf(QrDecodeResult.Busy), results)
    }

    @Test
    fun logicalTimeoutDoesNotReleaseBitmapEarlyAndSuppressesLateResult() = runTest {
        val scope = SensitiveResourceScope()
        val coordinator = QrDecodeCoordinator(scope, backgroundScope, timeoutMillis = 5_000L)
        var releaseCount = 0
        var completeDetector: ((QrDecodeResult) -> Unit)? = null
        val results = mutableListOf<QrDecodeResult>()

        coordinator.startDecode(
            input = "bitmap",
            releaseInput = { releaseCount += 1 },
            launchDetector = { _, onComplete -> completeDetector = onComplete },
            onResult = { results.add(it) },
        )

        advanceTimeBy(5_000L)
        runCurrent()

        assertEquals(listOf(QrDecodeResult.TimedOut), results)
        // Critical: ML Kit owns bitmap until completion listener fires.
        assertEquals(0, releaseCount)
        assertTrue(scope.hasInFlightTask)

        // Late result after timeout is suppressed; bitmap is released exactly once.
        completeDetector?.invoke(QrDecodeResult.DecodedRaw("LPA:1\$a.b\$LATE"))
        assertEquals(1, releaseCount)
        assertFalse(scope.hasInFlightTask)
        assertEquals(listOf(QrDecodeResult.TimedOut), results)
    }

    @Test
    fun closeIsDeferredUntilInFlightTaskCompletesAndReleasesInput() = runTest {
        val scope = SensitiveResourceScope()
        val coordinator = QrDecodeCoordinator(scope, backgroundScope, timeoutMillis = 5_000L)
        val events = mutableListOf<String>()
        var completeDetector: ((QrDecodeResult) -> Unit)? = null

        coordinator.startDecode(
            input = "bitmap",
            releaseInput = { events.add("release_input") },
            launchDetector = { _, onComplete -> completeDetector = onComplete },
            onResult = { events.add("deliver_result") },
        )

        coordinator.requestClose { events.add("close_detector") }
        assertEquals(emptyList<String>(), events)

        completeDetector?.invoke(QrDecodeResult.DecodedRaw("LPA:1\$a.b\$AFTER-CLOSE"))
        assertEquals(listOf("release_input", "close_detector"), events)
    }
}
