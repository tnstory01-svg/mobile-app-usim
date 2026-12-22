package com.tnstory.mobileappusim

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.text.InputFilter
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.PopupMenu
import com.tnstory.mobileappusim.app.MainActivity
import com.tnstory.mobileappusim.app.MobileAppUsimApplication
import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import com.tnstory.mobileappusim.core.platform.ActivationTransport
import com.tnstory.mobileappusim.core.platform.AndroidEsimCapabilityChecker
import com.tnstory.mobileappusim.core.platform.EuiccActivationTransport
import com.tnstory.mobileappusim.core.platform.EuiccCallbackReceiver
import com.tnstory.mobileappusim.core.security.OneUseActivationSubmission
import com.tnstory.mobileappusim.core.security.RestrictExfiltrationActionModeCallback
import com.tnstory.mobileappusim.core.security.SensitiveEditText
import com.tnstory.mobileappusim.core.security.SensitiveEditTextPolicy
import com.tnstory.mobileappusim.core.security.SensitiveResourceScope
import com.tnstory.mobileappusim.feature.importgift.ActivationCodeParser
import com.tnstory.mobileappusim.feature.importgift.ActivationParseResult
import com.tnstory.mobileappusim.feature.importgift.BoundedImageLoader
import com.tnstory.mobileappusim.feature.importgift.GiftImportViewModel
import com.tnstory.mobileappusim.feature.importgift.ImportRejectionReason
import com.tnstory.mobileappusim.feature.importgift.ImportSource
import com.tnstory.mobileappusim.feature.importgift.LoadedImageResult
import com.tnstory.mobileappusim.feature.importgift.QrDecodeCoordinator
import com.tnstory.mobileappusim.feature.importgift.QrDecodeResult
import com.tnstory.mobileappusim.feature.importgift.QrImageDecoder
import com.tnstory.mobileappusim.feature.importgift.ScannerOutcome
import com.tnstory.mobileappusim.feature.recovery.RecoveryTrigger
import com.tnstory.mobileappusim.feature.recovery.SupportRouter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecuritySmokeTest {

    @Test
    fun manifestAndBackupXmlRulesEnforceLocalOnlyAndZeroProhibitedPermissions() {
        val context = RuntimeEnvironment.getApplication()
        val pm = context.packageManager
        val requested = pm.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        ).requestedPermissions?.toSet().orEmpty()

        val prohibited = setOf(
            "android.permission.INTERNET",
            "android.permission.CAMERA",
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_PHONE_STATE",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.READ_CONTACTS",
        )
        assertEquals(emptySet<String>(), requested.intersect(prohibited))

        val appInfo = pm.getApplicationInfo(context.packageName, 0)
        assertEquals(0, appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)

        val receiverInfo = pm.getReceiverInfo(
            ComponentName(context, EuiccCallbackReceiver::class.java),
            0,
        )
        assertFalse(receiverInfo.exported)

        assertAllExcludeTagsHaveDotPath(context, R.xml.data_extraction_rules)
        assertAllExcludeTagsHaveDotPath(context, R.xml.backup_rules)
    }

    @Test
    fun mainActivityEnablesTapjackingFilterAndIgnoresHostileExternalExtras() {
        val context = RuntimeEnvironment.getApplication()
        val hostileIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra("activation_code", "LPA:1\$evil.example\$HOSTILE-SENTINEL")
            putExtra("lpa", "1\$evil.example\$HOSTILE-SENTINEL")
        }

        val controller = Robolectric.buildActivity(MainActivity::class.java, hostileIntent).setup()
        val activity = controller.get()
        try {
            assertTrue(
                "Tapjacking filter must be enabled",
                activity.window.decorView.filterTouchesWhenObscured,
            )
            assertFalse(
                "Hostile extras must be stripped",
                activity.intent.extras?.toString().orEmpty().contains("HOSTILE-SENTINEL"),
            )

            val app = activity.application as MobileAppUsimApplication
            assertEquals(
                PlatformActivationOutcome.Idle,
                app.compositionRoot.euiccActivationTransport.outcome.value,
            )
            val prefsText = context.getSharedPreferences(
                "activation_transport_state",
                Context.MODE_PRIVATE,
            ).all.toString()
            assertFalse(prefsText.contains("HOSTILE-SENTINEL"))
            assertFalse(prefsText.contains("evil.example"))
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun sensitiveEditTextBlocksExfiltrationAndEnforcesLengthLimit() {
        val context = RuntimeEnvironment.getApplication()
        val editText = SensitiveEditText(context)
        SensitiveEditTextPolicy.configure(editText)

        assertFalse(editText.isSaveEnabled)
        assertFalse(editText.freezesText)
        assertEquals(
            View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS,
            editText.importantForAutofill,
        )
        assertTrue(
            (editText.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0,
        )
        val lengthFilter = editText.filters.filterIsInstance<InputFilter.LengthFilter>().firstOrNull()
        assertNotNull(lengthFilter)
        assertEquals(SensitiveEditTextPolicy.MAX_MANUAL_INPUT_LENGTH, lengthFilter!!.max)

        editText.id = View.generateViewId()
        editText.setText("1\$smdp.example.com\$SAVEDSTATE-SENTINEL")
        val savedState = android.util.SparseArray<android.os.Parcelable>()
        editText.saveHierarchyState(savedState)
        assertEquals("isSaveEnabled=false must prevent saving EditText state", 0, savedState.size())

        editText.setText("x".repeat(SensitiveEditTextPolicy.MAX_MANUAL_INPUT_LENGTH + 500))
        assertEquals(SensitiveEditTextPolicy.MAX_MANUAL_INPUT_LENGTH, editText.text.length)

        assertFalse(editText.onTextContextMenuItem(android.R.id.copy))
        assertFalse(editText.onTextContextMenuItem(android.R.id.cut))
        assertFalse(editText.onTextContextMenuItem(android.R.id.shareText))
        assertFalse(editText.onTextContextMenuItem(android.R.id.copyUrl))

        val menu = PopupMenu(context, editText).menu
        val thirdPartyProcessTextId = 99999
        menu.add(0, android.R.id.copy, 0, "Copy")
        menu.add(0, android.R.id.cut, 1, "Cut")
        menu.add(0, android.R.id.shareText, 2, "Share")
        menu.add(0, thirdPartyProcessTextId, 3, "Translate")
        menu.add(0, android.R.id.paste, 4, "Paste")

        val callback = RestrictExfiltrationActionModeCallback()
        assertTrue(callback.onCreateActionMode(null, menu))
        assertTrue(callback.onPrepareActionMode(null, menu))

        assertEquals(1, menu.size())
        assertEquals(android.R.id.paste, menu.getItem(0).itemId)
    }

    @Test
    fun parserBlocksOversizedInputAndMalformedHttpsAuthorities() {
        val parser = ActivationCodeParser()
        val huge = "LPA:1\$smdp.example.com\$" + "A".repeat(100_000)
        val hugeResult = parser.parse(huge, ImportSource.QR_ENVELOPE)
        assertEquals(
            ActivationParseResult.Rejected(ImportRejectionReason.PAYLOAD_TOO_LARGE),
            hugeResult,
        )

        val badUrls = listOf(
            "https://gift.example\\evil?lpa=1%24smdp.example.com%24M1",
            "https://notahost?lpa=1%24smdp.example.com%24M1",
            "https://gift.example:99999?lpa=1%24smdp.example.com%24M1",
            "https://gift.example:abc?lpa=1%24smdp.example.com%24M1",
            "https://gift.example:0?lpa=1%24smdp.example.com%24M1",
        )
        for (url in badUrls) {
            val result = parser.parse(url, ImportSource.HTTPS_LINK)
            assertEquals(
                "Expected INVALID_HTTPS_LINK for $url",
                ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK),
                result,
            )
            assertFalse(result.toString().contains("gift.example"))
            assertFalse(result.toString().contains("smdp.example.com"))
        }
    }

    @Test
    fun boundedImageLoaderRejectsNonContentUriSchemes() {
        val context = RuntimeEnvironment.getApplication()
        val loader = BoundedImageLoader(context.contentResolver)

        assertEquals(
            LoadedImageResult.Invalid,
            loader.load(Uri.parse("file:///etc/hosts")),
        )
        assertEquals(
            LoadedImageResult.Invalid,
            loader.load(Uri.parse("http://example.com/qr.png")),
        )
    }

    @Test
    fun asyncLoadPipelineEnforcesSingleFlightAndTimeoutDuringSlowIo() = runTest {
        // 1. Concurrent call during slow IO must be rejected with Busy and never start a second load.
        val busyScope = SensitiveResourceScope()
        val busyCoordinator = QrDecodeCoordinator(busyScope, backgroundScope, timeoutMillis = 5_000L)
        val firstDeferred = CompletableDeferred<QrDecodeCoordinator.AsyncLoadOutcome<String>>()
        var busyLoadCount = 0
        var busyDetectorLaunched = false
        var busyReleaseCount = 0
        val busyResults = mutableListOf<QrDecodeResult>()

        assertTrue(
            busyCoordinator.startAsyncLoadAndDecode(
                loadInput = {
                    busyLoadCount += 1
                    firstDeferred.await()
                },
                releaseInput = { busyReleaseCount += 1 },
                launchDetector = { _, _ -> busyDetectorLaunched = true },
                onResult = { busyResults.add(it) },
            ),
        )
        assertFalse(
            busyCoordinator.startAsyncLoadAndDecode(
                loadInput = {
                    busyLoadCount += 1
                    QrDecodeCoordinator.AsyncLoadOutcome.Loaded("second")
                },
                releaseInput = { busyReleaseCount += 1 },
                launchDetector = { _, _ -> busyDetectorLaunched = true },
                onResult = { busyResults.add(it) },
            ),
        )
        firstDeferred.complete(QrDecodeCoordinator.AsyncLoadOutcome.Loaded("first-bitmap"))
        runCurrent()

        assertEquals(1, busyLoadCount)
        assertFalse(busyDetectorLaunched)
        assertEquals(1, busyReleaseCount)
        assertFalse(busyScope.hasInFlightTask)
        assertEquals(listOf(QrDecodeResult.Busy), busyResults)

        // 2. Slow IO exceeding 5s emits TimedOut, skips detector, and releases input once on completion.
        val timeoutScope = SensitiveResourceScope()
        val timeoutCoordinator = QrDecodeCoordinator(timeoutScope, backgroundScope, timeoutMillis = 5_000L)
        val slowLoad = CompletableDeferred<QrDecodeCoordinator.AsyncLoadOutcome<String>>()
        var timeoutDetectorLaunched = false
        var timeoutReleaseCount = 0
        val timeoutResults = mutableListOf<QrDecodeResult>()

        assertTrue(
            timeoutCoordinator.startAsyncLoadAndDecode(
                loadInput = { slowLoad.await() },
                releaseInput = { timeoutReleaseCount += 1 },
                launchDetector = { _, _ -> timeoutDetectorLaunched = true },
                onResult = { timeoutResults.add(it) },
            ),
        )

        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(listOf(QrDecodeResult.TimedOut), timeoutResults)

        slowLoad.complete(QrDecodeCoordinator.AsyncLoadOutcome.Loaded("slow-bitmap"))
        runCurrent()

        assertFalse(timeoutDetectorLaunched)
        assertEquals(1, timeoutReleaseCount)
        assertFalse(timeoutScope.hasInFlightTask)
        assertEquals(listOf(QrDecodeResult.TimedOut), timeoutResults)
    }

    @Test
    fun scannerLateCallbackAfterScreenExitIsDiscardedWithoutSubmitting() {
        var submitCount = 0
        val fakeTransport = object : ActivationTransport {
            override val outcome: StateFlow<PlatformActivationOutcome> =
                MutableStateFlow(PlatformActivationOutcome.Idle)
            override val deadlineAtMillis: StateFlow<Long?> = MutableStateFlow(null)
            override fun submit(submission: OneUseActivationSubmission): Boolean {
                submitCount += 1
                return true
            }
            override fun launchResolution(activity: Activity): Boolean = false
            override fun onResolutionActivityResult(resultCode: Int) = Unit
            override fun checkTimeout(nowMillis: Long) = Unit
            override fun recordManagementUiReturn() = Unit
            override fun resetForRetry() = Unit
        }
        val viewModel = GiftImportViewModel(
            parser = ActivationCodeParser(),
            qrDecoder = NoOpQrDecoder,
            activationTransport = fakeTransport,
        )

        val token = viewModel.beginScannerSession()
        assertNotNull(token)
        viewModel.onScreenExited()
        viewModel.onScannerOutcome(
            token!!,
            ScannerOutcome.Scanned("LPA:1\$smdp.example.com\$LATE-SCAN"),
        )

        assertEquals(0, submitCount)
        assertFalse(viewModel.uiState.value.navigateToActivation)
    }

    @Test
    fun endToEndSentinelSecretNeverPersistsOrLeaksIntoUiStateOrSupportChecklist() {
        val context = RuntimeEnvironment.getApplication()
        val sentinelHost = "smdp-secret-smoke.example.com"
        val sentinelMatch = "SENTINEL-98765"
        val capabilityChecker = AndroidEsimCapabilityChecker(context)
        val transport = EuiccActivationTransport(context, capabilityChecker)
        val viewModel = GiftImportViewModel(
            parser = ActivationCodeParser(),
            qrDecoder = NoOpQrDecoder,
            activationTransport = transport,
        )

        // Exercise both rejected and accepted submission paths.
        viewModel.onManualBodySubmit("LPA:1\$$sentinelHost\$$sentinelMatch")
        assertFalse(viewModel.uiState.value.toString().contains(sentinelMatch))
        assertFalse(viewModel.uiState.value.toString().contains(sentinelHost))

        viewModel.onManualBodySubmit("1\$$sentinelHost\$$sentinelMatch")
        val checklist = SupportRouter.buildNonSecretChecklist(
            trigger = RecoveryTrigger.PARSER_OR_RESOURCE_REJECTED,
            capability = capabilityChecker.check(),
            outcome = transport.outcome.value,
        )
        val prefsDump = context.getSharedPreferences(
            "activation_transport_state",
            Context.MODE_PRIVATE,
        ).all.toString()

        val surfaces = listOf(
            viewModel.uiState.value.toString(),
            transport.outcome.value.toString(),
            checklist,
            prefsDump,
        )
        for (surface in surfaces) {
            assertFalse("Secret host leaked into: $surface", surface.contains(sentinelHost))
            assertFalse("Secret match ID leaked into: $surface", surface.contains(sentinelMatch))
        }
    }

    private fun assertAllExcludeTagsHaveDotPath(context: Context, xmlResId: Int) {
        val parser = context.resources.getXml(xmlResId)
        var excludeCount = 0
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "exclude") {
                excludeCount += 1
                val path = parser.getAttributeValue(null, "path")
                assertEquals(
                    "Expected path=\".\" on <exclude> in xml resource $xmlResId",
                    ".",
                    path,
                )
            }
            eventType = parser.next()
        }
        assertTrue("Expected at least one <exclude> rule in xml resource $xmlResId", excludeCount > 0)
    }

    private object NoOpQrDecoder : QrImageDecoder {
        override fun decodeFromUri(uri: Uri, onResult: (QrDecodeResult) -> Unit): Boolean = false
        override fun cancelActiveGeneration() = Unit
        override fun close() = Unit
    }
}
