package com.tnstory.mobileappusim.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.tnstory.mobileappusim.core.platform.AndroidEsimCapabilityChecker
import com.tnstory.mobileappusim.core.platform.AndroidManagementUiGuide
import com.tnstory.mobileappusim.core.platform.EsimCapabilityChecker
import com.tnstory.mobileappusim.core.platform.EuiccActivationTransport
import com.tnstory.mobileappusim.core.platform.ManagementUiGuide
import com.tnstory.mobileappusim.core.platform.ResolutionCoordinator
import com.tnstory.mobileappusim.data.preferences.DataStorePreferenceRepository
import com.tnstory.mobileappusim.data.preferences.PreferenceRepository
import com.tnstory.mobileappusim.feature.importgift.ActivationCodeParser
import com.tnstory.mobileappusim.feature.importgift.BundledMlKitQrDecoder
import com.tnstory.mobileappusim.feature.importgift.CodeScannerClient
import com.tnstory.mobileappusim.feature.importgift.GiftImportViewModel
import com.tnstory.mobileappusim.feature.importgift.GmsOptionalCodeScanner

/** Explicit constructor-injection root. No Hilt/Dagger/Koin baseline. */
class AppCompositionRoot(
    private val applicationContext: Context,
    dataStore: DataStore<Preferences>,
) {
    val capabilityChecker: EsimCapabilityChecker = AndroidEsimCapabilityChecker(applicationContext)
    val resolutionCoordinator: ResolutionCoordinator = ResolutionCoordinator()
    val euiccActivationTransport: EuiccActivationTransport = EuiccActivationTransport(
        context = applicationContext,
        capabilityChecker = capabilityChecker,
        resolutionCoordinator = resolutionCoordinator,
    )
    val managementUiGuide: ManagementUiGuide = AndroidManagementUiGuide()
    val preferenceRepository: PreferenceRepository = DataStorePreferenceRepository(dataStore)
    val activationCodeParser: ActivationCodeParser = ActivationCodeParser()
    val optionalCodeScanner: CodeScannerClient = GmsOptionalCodeScanner(applicationContext)

    fun createGiftImportViewModel(): GiftImportViewModel = GiftImportViewModel(
        parser = activationCodeParser,
        qrDecoder = BundledMlKitQrDecoder(applicationContext.contentResolver),
        activationTransport = euiccActivationTransport,
    )
}
