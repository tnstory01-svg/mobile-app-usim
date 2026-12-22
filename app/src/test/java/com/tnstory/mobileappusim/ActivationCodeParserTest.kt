package com.tnstory.mobileappusim

import com.tnstory.mobileappusim.feature.importgift.ActivationCodeParser
import com.tnstory.mobileappusim.feature.importgift.ActivationParseResult
import com.tnstory.mobileappusim.feature.importgift.ImportRejectionReason
import com.tnstory.mobileappusim.feature.importgift.ImportSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationCodeParserTest {
    private val parser = ActivationCodeParser()

    @Test
    fun qrEnvelopeStripsLpaPrefixAndPreservesPositions() {
        val raw = "LPA:1\$SMDP.GSMA.COM\$04386-AGYFT-A74Y8-3F815\$1.3.6.1.4.1.31746\$1"
        val result = parser.parse(raw, ImportSource.QR_ENVELOPE) as ActivationParseResult.Accepted
        assertTrue(result.confirmationRequiredFlag)
        assertTrue(result.hasOid)
        assertEquals(0, result.extensionCount)
        val body = result.submission.consume { it }
        assertEquals("1\$SMDP.GSMA.COM\$04386-AGYFT-A74Y8-3F815\$1.3.6.1.4.1.31746\$1", body)
    }

    @Test
    fun qrEnvelopeStripsSingleBomAndOuterAsciiWhitespaceOnly() {
        val doubleBom = "\uFEFF\uFEFFLPA:1\$smdp.example.com\$MATCH-001"
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse(doubleBom, ImportSource.QR_ENVELOPE),
        )
        val trailingEmptyFlag = "\uFEFF \t\r\nLPA:1\$smdp.example.com\$MATCH-001\$\$\r\n"
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse(trailingEmptyFlag, ImportSource.QR_ENVELOPE),
        )

        val valid = "\uFEFF \t\r\nLPA:1\$smdp.example.com\$MATCH-001\$\$1\r\n"
        val accepted = parser.parse(valid, ImportSource.QR_ENVELOPE) as ActivationParseResult.Accepted
        assertTrue(accepted.confirmationRequiredFlag)
        assertFalse(accepted.hasOid)
        assertEquals("1\$smdp.example.com\$MATCH-001\$\$1", accepted.submission.consume { it })
    }

    @Test
    fun qrEnvelopeAcceptsEmptyMatchingIdAndForwardExtensions() {
        val emptyMatch = parser.parse("LPA:1\$smdp.example.com\$", ImportSource.QR_ENVELOPE)
            as ActivationParseResult.Accepted
        assertEquals("1\$smdp.example.com\$", emptyMatch.submission.consume { it })

        val ext = parser.parse(
            "LPA:1\$smdp.example.com\$MATCH-001\$1.3.6.1.4.1.31746\$1\$future",
            ImportSource.QR_ENVELOPE,
        ) as ActivationParseResult.Accepted
        assertEquals(1, ext.extensionCount)
        assertEquals(
            "1\$smdp.example.com\$MATCH-001\$1.3.6.1.4.1.31746\$1\$future",
            ext.submission.consume { it },
        )
    }

    @Test
    fun qrEnvelopeRejectsMissingEnvelopeUnsupportedVersionAndMalformedFields() {
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse("1\$smdp.example.com\$MATCH-001", ImportSource.QR_ENVELOPE),
        )
        assertRejected(
            ImportRejectionReason.UNSUPPORTED_VERSION,
            parser.parse("LPA:2\$smdp.example.com\$MATCH-001", ImportSource.QR_ENVELOPE),
        )
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse("LPA:1\$smdp.example.com\$lowercase", ImportSource.QR_ENVELOPE),
        )
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse("LPA:1\$smdp.example.com\$MATCH-001\$1.02.3", ImportSource.QR_ENVELOPE),
        )
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse("LPA:1\$smdp.example.com\$MATCH-001\$\$0", ImportSource.QR_ENVELOPE),
        )
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse("LPA:1\$smdp.example.com\$MATCH-001\$\$CODE", ImportSource.QR_ENVELOPE),
        )
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse("LPA:1\$smdp\$MATCH-001", ImportSource.QR_ENVELOPE),
        )
    }

    @Test
    fun forwardExtensionsRespectCountAndLengthBounds() {
        val fourExt = "LPA:1\$smdp.example.com\$M1\$\$1\$a\$b\$c\$d"
        val accepted = parser.parse(fourExt, ImportSource.QR_ENVELOPE) as ActivationParseResult.Accepted
        assertEquals(4, accepted.extensionCount)

        val fiveExt = "LPA:1\$smdp.example.com\$M1\$\$1\$a\$b\$c\$d\$e"
        assertRejected(
            ImportRejectionReason.UNSUPPORTED_FORWARD_EXTENSION,
            parser.parse(fiveExt, ImportSource.QR_ENVELOPE),
        )

        val ext65 = "x".repeat(65)
        assertRejected(
            ImportRejectionReason.UNSUPPORTED_FORWARD_EXTENSION,
            parser.parse("LPA:1\$smdp.example.com\$M1\$\$1\$$ext65", ImportSource.QR_ENVELOPE),
        )
    }

    @Test
    fun bodyLength255AcceptedAnd256Rejected() {
        val prefix = "1\$smdp.example.com\$"
        val body255 = prefix + "A".repeat(255 - prefix.length)
        assertEquals(255, body255.length)
        val ok = parser.parse(body255, ImportSource.MANUAL_BODY) as ActivationParseResult.Accepted
        assertEquals(body255, ok.submission.consume { it })

        val body256 = prefix + "A".repeat(256 - prefix.length)
        assertEquals(256, body256.length)
        assertRejected(
            ImportRejectionReason.PAYLOAD_TOO_LARGE,
            parser.parse(body256, ImportSource.MANUAL_BODY),
        )
    }

    @Test
    fun manualBodyRejectsEnvelopeUrlsAndInnerWhitespace() {
        val ok = parser.parse(
            "1\$SMDP.GSMA.COM\$04386-AGYFT-A74Y8-3F815\$1.3.6.1.4.1.31746",
            ImportSource.MANUAL_BODY,
        ) as ActivationParseResult.Accepted
        assertFalse(ok.confirmationRequiredFlag)

        assertRejected(
            ImportRejectionReason.ENVELOPE_NOT_ALLOWED,
            parser.parse("LPA:1\$smdp.example.com\$MATCH-001", ImportSource.MANUAL_BODY),
        )
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse("https://gift.example/e?activationCode=1%24a.b%24M", ImportSource.MANUAL_BODY),
        )
        assertRejected(
            ImportRejectionReason.LOCAL_FORMAT,
            parser.parse("1\$smdp.example.com\$MATCH 001", ImportSource.MANUAL_BODY),
        )
    }

    @Test
    fun httpsLinkAcceptsSingleEncodedParameterAndRejectsUnsafeForms() {
        val valid1 = parser.parse(
            "https://gift.example/e?activationCode=1%24smdp.example.com%24MATCH-001",
            ImportSource.HTTPS_LINK,
        ) as ActivationParseResult.Accepted
        assertEquals("1\$smdp.example.com\$MATCH-001", valid1.submission.consume { it })

        val valid2 = parser.parse(
            "https://gift.example/e?lpa=1%24smdp.example.com%24MATCH-001%24%241",
            ImportSource.HTTPS_LINK,
        ) as ActivationParseResult.Accepted
        assertTrue(valid2.confirmationRequiredFlag)

        val validWithPort = parser.parse(
            "https://gift.example:443/e?lpa=1%24smdp.example.com%24MATCH-002",
            ImportSource.HTTPS_LINK,
        ) as ActivationParseResult.Accepted
        assertEquals("1\$smdp.example.com\$MATCH-002", validWithPort.submission.consume { it })

        // Envelope in query rejected
        assertRejected(
            ImportRejectionReason.ENVELOPE_NOT_ALLOWED,
            parser.parse(
                "https://gift.example/e?lpa=LPA%3A1%24smdp.example.com%24MATCH-001",
                ImportSource.HTTPS_LINK,
            ),
        )
        // Duplicate/extra keys, fragment, user-info, bad percent, malformed UTF-8 rejected
        assertRejected(
            ImportRejectionReason.INVALID_HTTPS_LINK,
            parser.parse(
                "https://gift.example/e?activationCode=1%24a.b%24M&foo=bar",
                ImportSource.HTTPS_LINK,
            ),
        )
        assertRejected(
            ImportRejectionReason.INVALID_HTTPS_LINK,
            parser.parse(
                "https://gift.example/e?activationCode=1%24a.b%24M#frag",
                ImportSource.HTTPS_LINK,
            ),
        )
        assertRejected(
            ImportRejectionReason.INVALID_HTTPS_LINK,
            parser.parse(
                "https://user:pass@gift.example/e?activationCode=1%24a.b%24M",
                ImportSource.HTTPS_LINK,
            ),
        )
        assertRejected(
            ImportRejectionReason.INVALID_HTTPS_LINK,
            parser.parse(
                "https://gift.example/e?activationCode=1%2G",
                ImportSource.HTTPS_LINK,
            ),
        )
        assertRejected(
            ImportRejectionReason.INVALID_HTTPS_LINK,
            parser.parse(
                "https://gift.example/e?activationCode=1%24%FF%FE",
                ImportSource.HTTPS_LINK,
            ),
        )
    }

    @Test
    fun scannerSupportsBothQrEnvelopeAndHttpsLink() {
        val qr = parser.parse("LPA:1\$smdp.example.com\$SCAN-1", ImportSource.SCANNER)
            as ActivationParseResult.Accepted
        assertEquals("1\$smdp.example.com\$SCAN-1", qr.submission.consume { it })

        val link = parser.parse(
            "https://gift.example/e?lpa=1%24smdp.example.com%24SCAN-2",
            ImportSource.SCANNER,
        ) as ActivationParseResult.Accepted
        assertEquals("1\$smdp.example.com\$SCAN-2", link.submission.consume { it })
    }

    @Test
    fun rejectedResultContainsNoRawSecret() {
        val secretSentinel = "LPA:1\$secret-host.example\$SECRET-MATCH-999\$bad"
        val result = parser.parse(secretSentinel, ImportSource.QR_ENVELOPE)
        assertTrue(result is ActivationParseResult.Rejected)
        assertFalse(result.toString().contains("SECRET-MATCH-999"))
        assertFalse(result.toString().contains("secret-host.example"))
    }

    private fun assertRejected(expected: ImportRejectionReason, actual: ActivationParseResult) {
        assertTrue("Expected Rejected($expected) but got $actual", actual is ActivationParseResult.Rejected)
        assertEquals(expected, (actual as ActivationParseResult.Rejected).reason)
    }
}
