package com.tnstory.mobileappusim.core.platform

import android.content.Intent

/**
 * Keeps the framework callback Intent returned with EMBEDDED_SUBSCRIPTION_RESULT_RESOLVABLE_ERROR
 * strictly in volatile memory for a single user-mediated resolution launch.
 * Never logs, persists, or exports the Intent.
 */
class ResolutionCoordinator {
    private val lock = Any()
    @Volatile
    private var pendingOperationId: String? = null
    @Volatile
    private var pendingCallbackIntent: Intent? = null

    fun storePending(operationId: String, callbackIntent: Intent) {
        synchronized(lock) {
            pendingOperationId = operationId
            pendingCallbackIntent = callbackIntent
        }
    }

    fun hasPendingFor(operationId: String): Boolean = synchronized(lock) {
        pendingOperationId == operationId && pendingCallbackIntent != null
    }

    fun consumeForOperation(operationId: String): Intent? = synchronized(lock) {
        if (pendingOperationId != operationId) {
            return null
        }
        val intent = pendingCallbackIntent
        pendingOperationId = null
        pendingCallbackIntent = null
        intent
    }

    fun clear() {
        synchronized(lock) {
            pendingOperationId = null
            pendingCallbackIntent = null
        }
    }
}
