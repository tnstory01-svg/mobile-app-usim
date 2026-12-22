package com.tnstory.mobileappusim

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tnstory.mobileappusim.app.JourneyRoute
import com.tnstory.mobileappusim.feature.importgift.ActivationCodeParser
import com.tnstory.mobileappusim.feature.importgift.ActivationParseResult
import com.tnstory.mobileappusim.feature.importgift.ImportSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SensitiveLeakTest {
    @Test
    fun importGiftRouteIsMarkedSensitiveAndParserDoesNotLeakSentinel() {
        assertTrue(JourneyRoute.isSensitiveRoute(JourneyRoute.ImportGift.route))
        val sentinel = "LPA:1\$smdp.example.com\$SENTINEL-LEAK-CHECK\$bad"
        val parsed = ActivationCodeParser().parse(sentinel, ImportSource.QR_ENVELOPE)
        assertTrue(parsed is ActivationParseResult.Rejected)
        assertFalse(parsed.toString().contains("SENTINEL-LEAK-CHECK"))
    }
}
