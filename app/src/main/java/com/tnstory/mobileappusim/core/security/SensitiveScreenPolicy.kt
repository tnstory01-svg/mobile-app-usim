package com.tnstory.mobileappusim.core.security

import android.view.Window
import android.view.WindowManager

/** Applies or clears FLAG_SECURE on screens where sensitive activation inputs may appear. */
object SensitiveScreenPolicy {
    fun applyToWindow(window: Window, isSensitiveScreen: Boolean) {
        if (isSensitiveScreen) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE,
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
