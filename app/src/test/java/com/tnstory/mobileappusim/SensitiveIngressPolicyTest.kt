package com.tnstory.mobileappusim

import com.tnstory.mobileappusim.core.security.SensitiveIngressPolicy
import com.tnstory.mobileappusim.core.security.SensitiveValueRedactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class SensitiveIngressPolicyTest {
    @Test
    fun boundedReadAcceptsExactLimitAndRejectsLimitPlusOne() {
        val exact = ByteArray(1024) { 7 }
        val okResult = SensitiveIngressPolicy.readBoundedBytes(ByteArrayInputStream(exact), maxBytes = 1024)
        assertTrue(okResult is SensitiveIngressPolicy.BoundedReadResult.Success)
        assertEquals(1024, (okResult as SensitiveIngressPolicy.BoundedReadResult.Success).bytes.size)

        val tooLarge = ByteArray(1025) { 7 }
        val rejected = SensitiveIngressPolicy.readBoundedBytes(ByteArrayInputStream(tooLarge), maxBytes = 1024)
        assertEquals(SensitiveIngressPolicy.BoundedReadResult.TooLarge, rejected)
    }

    @Test
    fun imageDimensionBoundsEnforce4096AndTotalPixels() {
        assertEquals(
            SensitiveIngressPolicy.ImageDimensionCheck.Valid,
            SensitiveIngressPolicy.validateImageDimensions(4096, 4096),
        )
        assertEquals(
            SensitiveIngressPolicy.ImageDimensionCheck.TooLarge,
            SensitiveIngressPolicy.validateImageDimensions(4097, 100),
        )
        assertEquals(
            SensitiveIngressPolicy.ImageDimensionCheck.TooLarge,
            SensitiveIngressPolicy.validateImageDimensions(4096, 4097),
        )
        assertEquals(
            SensitiveIngressPolicy.ImageDimensionCheck.InvalidDimensions,
            SensitiveIngressPolicy.validateImageDimensions(0, 100),
        )
    }

    @Test
    fun redactorScrubsEnvelopeBodyQueryAndContentUri() {
        val raw = "Failed LPA:1\$smdp.example\$M1 with https://a.b?activationCode=1%24a.b%24M and content://media/picker/123"
        val redacted = SensitiveValueRedactor.redact(raw)
        assertFalse(redacted.contains("smdp.example"))
        assertFalse(redacted.contains("1%24a.b%24M"))
        assertFalse(redacted.contains("content://media"))
        assertTrue(redacted.contains("[REDACTED]"))
    }
}
