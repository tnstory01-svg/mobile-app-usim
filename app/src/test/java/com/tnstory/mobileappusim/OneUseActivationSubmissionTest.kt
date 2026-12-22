package com.tnstory.mobileappusim

import com.tnstory.mobileappusim.feature.importgift.ActivationCodeParser
import com.tnstory.mobileappusim.feature.importgift.ActivationParseResult
import com.tnstory.mobileappusim.feature.importgift.ImportSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OneUseActivationSubmissionTest {
    private val parser = ActivationCodeParser()

    @Test
    fun consumesExactlyOnceAndRedactsToString() {
        val accepted = parser.parse("1\$smdp.example.com\$SECRET-ID", ImportSource.MANUAL_BODY)
            as ActivationParseResult.Accepted
        val submission = accepted.submission

        assertFalse(submission.toString().contains("SECRET-ID"))
        assertFalse(submission.isConsumed)

        val consumedValue = submission.consume { it }
        assertEquals("1\$smdp.example.com\$SECRET-ID", consumedValue)
        assertTrue(submission.isConsumed)

        try {
            submission.consume { it }
            throw AssertionError("Second consumption must fail")
        } catch (_: IllegalStateException) {
        }
    }

    @Test
    fun clearsReferenceEvenWhenBlockThrows() {
        val accepted = parser.parse("1\$smdp.example.com\$THROW-ID", ImportSource.MANUAL_BODY)
            as ActivationParseResult.Accepted
        val submission = accepted.submission

        try {
            submission.consume<Unit> { throw RuntimeException("boom") }
            throw AssertionError("Expected RuntimeException")
        } catch (_: RuntimeException) {
        }

        assertTrue(submission.isConsumed)
        assertFalse(submission.toString().contains("THROW-ID"))
    }
}
