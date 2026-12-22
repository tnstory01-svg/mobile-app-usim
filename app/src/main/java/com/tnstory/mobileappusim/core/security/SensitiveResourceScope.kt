package com.tnstory.mobileappusim.core.security

/**
 * Thread-safe generation and single-in-flight lifecycle controller for non-cancellable
 * detectors such as bundled ML Kit BarcodeScanning.
 *
 * A 5-second timeout invalidates the generation token logically so late results are ignored,
 * while input resource release remains strictly owned by the task completion listener.
 */
class SensitiveResourceScope {
    private val lock = Any()
    private var currentGeneration: Long = 0L
    private var activeTaskGeneration: Long? = null
    private var inFlightCount: Int = 0
    private var closeRequested: Boolean = false
    private var pendingCloseAction: (() -> Unit)? = null

    val hasInFlightTask: Boolean
        get() = synchronized(lock) { inFlightCount > 0 }

    val generation: Long
        get() = synchronized(lock) { currentGeneration }

    /**
     * Attempts to reserve the single in-flight slot and returns a fresh generation token.
     * If another task is still in flight, the previous generation is invalidated and `null`
     * is returned so a second concurrent task is never launched.
     */
    fun tryBeginTask(): Long? = synchronized(lock) {
        if (closeRequested) {
            return null
        }
        if (inFlightCount > 0) {
            currentGeneration += 1L
            activeTaskGeneration = null
            return null
        }
        currentGeneration += 1L
        val token = currentGeneration
        activeTaskGeneration = token
        inFlightCount += 1
        return token
    }

    /**
     * Invalidates the active generation (logical timeout, explicit cancel, or background exit).
     * Does NOT decrement [inFlightCount] or release resources owned by the running task.
     */
    fun invalidateCurrentGeneration(): Long = synchronized(lock) {
        currentGeneration += 1L
        activeTaskGeneration = null
        currentGeneration
    }

    fun isGenerationActive(token: Long): Boolean = synchronized(lock) {
        !closeRequested && activeTaskGeneration == token && currentGeneration == token
    }

    /**
     * Called strictly from the underlying async task's completion listener.
     * Always releases input resources exactly once via [releaseInput], invokes [onActiveResult]
     * only if [token] is still active, and executes deferred detector shutdown once idle.
     */
    fun completeTask(
        token: Long,
        releaseInput: () -> Unit,
        onActiveResult: () -> Unit,
    ) {
        val shouldDeliver: Boolean
        val deferredClose: (() -> Unit)?
        synchronized(lock) {
            shouldDeliver = !closeRequested && activeTaskGeneration == token && currentGeneration == token
            if (activeTaskGeneration == token) {
                activeTaskGeneration = null
            }
            if (inFlightCount > 0) {
                inFlightCount -= 1
            }
            deferredClose = if (closeRequested && inFlightCount == 0) {
                val action = pendingCloseAction
                pendingCloseAction = null
                action
            } else {
                null
            }
        }
        try {
            releaseInput()
        } finally {
            if (shouldDeliver) {
                onActiveResult()
            }
            deferredClose?.invoke()
        }
    }

    /**
     * Closes the scope immediately when idle, or defers [closeDetector] until the currently
     * in-flight task finishes and releases its input.
     */
    fun requestClose(closeDetector: () -> Unit) {
        val runNow: Boolean
        synchronized(lock) {
            closeRequested = true
            currentGeneration += 1L
            activeTaskGeneration = null
            if (inFlightCount == 0) {
                pendingCloseAction = null
                runNow = true
            } else {
                pendingCloseAction = closeDetector
                runNow = false
            }
        }
        if (runNow) {
            closeDetector()
        }
    }

    companion object {
        const val LOGICAL_TIMEOUT_MILLIS: Long = 5_000L
    }
}
