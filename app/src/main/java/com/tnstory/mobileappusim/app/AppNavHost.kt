package com.tnstory.mobileappusim.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tnstory.mobileappusim.core.model.JourneyStage
import com.tnstory.mobileappusim.data.preferences.NonSensitiveProgress
import com.tnstory.mobileappusim.feature.activation.ActivationScreen
import com.tnstory.mobileappusim.feature.compatibility.CompatibilityScreen
import com.tnstory.mobileappusim.feature.confirmation.ConfirmationScreen
import com.tnstory.mobileappusim.feature.help.HelpScreen
import com.tnstory.mobileappusim.feature.home.HomeScreen
import com.tnstory.mobileappusim.feature.importgift.GiftImportScreen
import com.tnstory.mobileappusim.feature.importgift.GiftImportViewModel
import com.tnstory.mobileappusim.feature.importgift.ImportErrorBanner
import com.tnstory.mobileappusim.feature.recovery.RecoveryAction
import com.tnstory.mobileappusim.feature.recovery.RecoveryClassifier
import com.tnstory.mobileappusim.feature.recovery.RecoveryDecisionTable
import com.tnstory.mobileappusim.feature.recovery.RecoveryScreen
import com.tnstory.mobileappusim.feature.recovery.RecoveryTrigger
import kotlinx.coroutines.launch

@Composable
fun AppNavHost(
    compositionRoot: AppCompositionRoot,
    openActivationSignal: Int,
    onSensitiveScreenChanged: (Boolean) -> Unit,
    onLaunchResolution: () -> Unit,
    onOpenSimSettingsGuide: () -> Unit,
) {
    val navController = rememberNavController()
    val coroutineScope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val progress by compositionRoot.preferenceRepository.progress
        .collectAsStateWithLifecycle(initialValue = NonSensitiveProgress())
    val activationOutcome by compositionRoot.euiccActivationTransport.outcome
        .collectAsStateWithLifecycle()
    val deadlineAtMillis by compositionRoot.euiccActivationTransport.deadlineAtMillis
        .collectAsStateWithLifecycle()
    var capabilitySnapshot by remember {
        mutableStateOf(compositionRoot.capabilityChecker.check())
    }
    var openManualModeSignal by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    DisposableEffect(currentRoute) {
        onSensitiveScreenChanged(JourneyRoute.isSensitiveRoute(currentRoute))
        onDispose { }
    }

    LaunchedEffect(openActivationSignal) {
        if (openActivationSignal > 0) {
            navController.navigate(JourneyRoute.Activation.route) {
                launchSingleTop = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onSensitiveScreenChanged(false)
        }
    }

    val giftImportFactory = remember(compositionRoot) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return compositionRoot.createGiftImportViewModel() as T
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = JourneyRoute.Home.route,
    ) {
        composable(JourneyRoute.Home.route) {
            LaunchedEffect(Unit) {
                compositionRoot.preferenceRepository.saveStage(JourneyStage.HOME)
            }
            HomeScreen(
                savedProgress = progress,
                onStartSetup = {
                    capabilitySnapshot = compositionRoot.capabilityChecker.check()
                    navController.navigate(JourneyRoute.Compatibility.route)
                },
                onResumeStage = { stage ->
                    capabilitySnapshot = compositionRoot.capabilityChecker.check()
                    navController.navigate(JourneyRoute.routeForStage(stage)) {
                        launchSingleTop = true
                    }
                },
                onCheckCompatibility = {
                    capabilitySnapshot = compositionRoot.capabilityChecker.check()
                    navController.navigate(JourneyRoute.Compatibility.route)
                },
                onOpenHelp = { navController.navigate(JourneyRoute.Help.route) },
            )
        }

        composable(JourneyRoute.Compatibility.route) {
            LaunchedEffect(Unit) {
                capabilitySnapshot = compositionRoot.capabilityChecker.check()
                compositionRoot.preferenceRepository.saveStage(JourneyStage.COMPATIBILITY)
            }
            CompatibilityScreen(
                snapshot = capabilitySnapshot,
                physicalUsimBeforeChecked = progress.physicalUsimBeforeChecked,
                onPhysicalUsimCheckedChange = { checked ->
                    coroutineScope.launch {
                        compositionRoot.preferenceRepository.savePhysicalUsimBeforeChecked(checked)
                    }
                },
                onRefreshCapability = {
                    capabilitySnapshot = compositionRoot.capabilityChecker.check()
                },
                onProceedToImport = {
                    navController.navigate(JourneyRoute.ImportGift.route)
                },
                onOpenRecovery = {
                    val trigger = RecoveryClassifier.fromCapability(capabilitySnapshot)
                        ?: RecoveryTrigger.UNKNOWN
                    navController.navigate(JourneyRoute.Recovery.createRoute(trigger))
                },
                onOpenSimSettings = onOpenSimSettingsGuide,
                onNavigateBack = { navController.popBackStack() },
                onOpenHelp = { navController.navigate(JourneyRoute.Help.route) },
            )
        }

        composable(JourneyRoute.ImportGift.route) {
            val viewModel: GiftImportViewModel = viewModel(factory = giftImportFactory)
            LaunchedEffect(Unit) {
                compositionRoot.preferenceRepository.saveStage(JourneyStage.IMPORT_GIFT)
            }
            GiftImportScreen(
                viewModel = viewModel,
                codeScanner = compositionRoot.optionalCodeScanner,
                openManualModeSignal = openManualModeSignal,
                onNavigateToActivation = {
                    navController.navigate(JourneyRoute.Activation.route) {
                        launchSingleTop = true
                    }
                },
                onOpenRecoveryForBanner = { banner ->
                    val trigger = banner.toRecoveryTrigger()
                    navController.navigate(JourneyRoute.Recovery.createRoute(trigger))
                },
                onNavigateBack = { navController.popBackStack() },
                onOpenHelp = { navController.navigate(JourneyRoute.Help.route) },
            )
        }

        composable(JourneyRoute.Activation.route) {
            LaunchedEffect(Unit) {
                compositionRoot.preferenceRepository.saveStage(JourneyStage.ACTIVATION)
                compositionRoot.euiccActivationTransport.checkTimeout()
            }
            ActivationScreen(
                outcome = activationOutcome,
                deadlineAtMillis = deadlineAtMillis,
                onCheckTimeout = { now ->
                    compositionRoot.euiccActivationTransport.checkTimeout(now)
                },
                onLaunchResolution = onLaunchResolution,
                onOpenSimSettingsGuide = onOpenSimSettingsGuide,
                onGoToConfirmation = {
                    navController.navigate(JourneyRoute.Confirmation.route)
                },
                onOpenRecovery = {
                    val trigger = RecoveryClassifier.fromActivationOutcome(activationOutcome)
                    navController.navigate(JourneyRoute.Recovery.createRoute(trigger))
                },
                onRetryImport = {
                    compositionRoot.euiccActivationTransport.resetForRetry()
                    navController.navigate(JourneyRoute.ImportGift.route) {
                        popUpTo(JourneyRoute.Compatibility.route)
                        launchSingleTop = true
                    }
                },
                onNavigateBack = { navController.popBackStack() },
                onOpenHelp = { navController.navigate(JourneyRoute.Help.route) },
            )
        }

        composable(JourneyRoute.Confirmation.route) {
            LaunchedEffect(Unit) {
                compositionRoot.preferenceRepository.saveStage(JourneyStage.CONFIRMATION)
            }
            ConfirmationScreen(
                confirmation = progress.userConfirmation,
                onUpdateConfirmation = { updated ->
                    coroutineScope.launch {
                        compositionRoot.preferenceRepository.saveUserConfirmation(updated)
                    }
                },
                onOpenSimSettings = onOpenSimSettingsGuide,
                onOpenIssueRecovery = {
                    val trigger = RecoveryClassifier.fromUserConfirmation(progress.userConfirmation)
                        ?: RecoveryTrigger.UNKNOWN
                    navController.navigate(JourneyRoute.Recovery.createRoute(trigger))
                },
                onFinishToHome = {
                    coroutineScope.launch {
                        compositionRoot.preferenceRepository.saveStage(JourneyStage.HOME)
                    }
                    navController.navigate(JourneyRoute.Home.route) {
                        popUpTo(JourneyRoute.Home.route) { inclusive = true }
                    }
                },
                onNavigateBack = { navController.popBackStack() },
                onOpenHelp = { navController.navigate(JourneyRoute.Help.route) },
            )
        }

        composable(
            route = JourneyRoute.Recovery.route,
            arguments = listOf(
                navArgument(JourneyRoute.Recovery.ARG_TRIGGER) {
                    type = NavType.StringType
                    defaultValue = RecoveryTrigger.UNKNOWN.name
                },
            ),
        ) { entry ->
            val triggerKey = entry.arguments?.getString(JourneyRoute.Recovery.ARG_TRIGGER)
            val trigger = RecoveryClassifier.parseTriggerKey(triggerKey)
            val guidance = RecoveryDecisionTable.guidanceFor(trigger)
            LaunchedEffect(trigger) {
                compositionRoot.preferenceRepository.saveStage(JourneyStage.RECOVERY)
            }
            RecoveryScreen(
                guidance = guidance,
                capability = capabilitySnapshot,
                outcome = activationOutcome,
                onAction = { action ->
                    when (action) {
                        RecoveryAction.RETRY_IMPORT -> {
                            compositionRoot.euiccActivationTransport.resetForRetry()
                            navController.navigate(JourneyRoute.ImportGift.route) {
                                launchSingleTop = true
                            }
                        }
                        RecoveryAction.SWITCH_TO_MANUAL -> {
                            compositionRoot.euiccActivationTransport.resetForRetry()
                            openManualModeSignal += 1
                            navController.navigate(JourneyRoute.ImportGift.route) {
                                launchSingleTop = true
                            }
                        }
                        RecoveryAction.OPEN_SIM_SETTINGS_GUIDE -> onOpenSimSettingsGuide()
                        RecoveryAction.GO_TO_CONFIRMATION -> {
                            navController.navigate(JourneyRoute.Confirmation.route) {
                                launchSingleTop = true
                            }
                        }
                        RecoveryAction.GO_TO_HELP -> {
                            navController.navigate(JourneyRoute.Help.route) {
                                launchSingleTop = true
                            }
                        }
                        RecoveryAction.GO_TO_COMPATIBILITY -> {
                            capabilitySnapshot = compositionRoot.capabilityChecker.check()
                            navController.navigate(JourneyRoute.Compatibility.route) {
                                launchSingleTop = true
                            }
                        }
                    }
                },
                onNavigateBack = { navController.popBackStack() },
                onOpenHelp = { navController.navigate(JourneyRoute.Help.route) },
            )
        }

        composable(JourneyRoute.Help.route) {
            HelpScreen(
                onOpenSimSettings = onOpenSimSettingsGuide,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}

private fun ImportErrorBanner.toRecoveryTrigger(): RecoveryTrigger = when (this) {
    ImportErrorBanner.PARSER_LOCAL_FORMAT,
    ImportErrorBanner.PARSER_UNSUPPORTED_VERSION,
    ImportErrorBanner.PARSER_UNSUPPORTED_EXTENSION,
    ImportErrorBanner.PARSER_PAYLOAD_TOO_LARGE,
    ImportErrorBanner.PARSER_ENVELOPE_NOT_ALLOWED,
    ImportErrorBanner.PARSER_INVALID_HTTPS_LINK,
    ImportErrorBanner.DECODE_IMAGE_TOO_LARGE,
    ImportErrorBanner.DECODE_INVALID_IMAGE,
    -> RecoveryTrigger.PARSER_OR_RESOURCE_REJECTED
    ImportErrorBanner.DECODE_NO_QR,
    ImportErrorBanner.DECODE_TIMED_OUT,
    ImportErrorBanner.DECODE_BUSY,
    ImportErrorBanner.DECODE_ERROR,
    ImportErrorBanner.SCANNER_CANCELED,
    ImportErrorBanner.SCANNER_UNAVAILABLE,
    -> RecoveryTrigger.PICKER_OR_SCANNER_UNAVAILABLE_OR_TIMEOUT
    ImportErrorBanner.SUBMISSION_BUSY -> RecoveryTrigger.RESOLUTION_RETURN_OR_NO_CALLBACK
    ImportErrorBanner.NONE -> RecoveryTrigger.UNKNOWN
}
