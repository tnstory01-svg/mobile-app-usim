package com.tnstory.mobileappusim.app

import com.tnstory.mobileappusim.core.model.JourneyStage
import com.tnstory.mobileappusim.feature.recovery.RecoveryTrigger

/** Safe, non-secret navigation routes. Activation codes/URIs/hashes never enter navigation args. */
sealed class JourneyRoute(val route: String, val isSensitive: Boolean = false) {
    data object Home : JourneyRoute("home")
    data object Compatibility : JourneyRoute("compatibility")
    data object ImportGift : JourneyRoute("import_gift", isSensitive = true)
    data object Activation : JourneyRoute("activation")
    data object Confirmation : JourneyRoute("confirmation")
    data object Help : JourneyRoute("help")

    data object Recovery : JourneyRoute("recovery/{trigger}") {
        const val ARG_TRIGGER = "trigger"
        fun createRoute(trigger: RecoveryTrigger): String = "recovery/${trigger.name}"
    }

    companion object {
        fun routeForStage(stage: JourneyStage): String = when (stage) {
            JourneyStage.HOME -> Home.route
            JourneyStage.COMPATIBILITY -> Compatibility.route
            JourneyStage.IMPORT_GIFT -> ImportGift.route
            JourneyStage.ACTIVATION -> Activation.route
            JourneyStage.CONFIRMATION -> Confirmation.route
            JourneyStage.RECOVERY -> Recovery.createRoute(RecoveryTrigger.UNKNOWN)
            JourneyStage.HELP -> Help.route
        }

        fun isSensitiveRoute(route: String?): Boolean = route == ImportGift.route
    }
}
