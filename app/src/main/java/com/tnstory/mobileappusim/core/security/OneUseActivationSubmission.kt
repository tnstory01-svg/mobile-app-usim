package com.tnstory.mobileappusim.core.security

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single-use wrapper carrying a validated encoded SGP.22 activation-code body
 * across the boundary into [android.telephony.euicc.EuiccManager.downloadSubscription].
 *
 * Raw values are never exposed via properties or [toString], and the reference is cleared
 * after consumption or explicit discard. This class does not claim JVM heap zeroization.
 */
class OneUseActivationSubmission internal constructor(
    encodedBody: String,
) {
    private val consumed = AtomicBoolean(false)
    @Volatile
    private var bodyRef: String? = encodedBody

    val isConsumed: Boolean
        get() = consumed.get()

    /**
     * Executes [block] exactly once with the validated encoded body and clears the reference
     * even if [block] throws an exception.
     */
    fun <T> consume(block: (String) -> T): T {
        check(consumed.compareAndSet(false, true)) {
            "OneUseActivationSubmission has already been consumed"
        }
        val body = bodyRef ?: throw IllegalStateException("Activation submission body unavailable")
        bodyRef = null
        return try {
            block(body)
        } finally {
            bodyRef = null
        }
    }

    /** Clears the retained reference without invoking submission. */
    fun discard() {
        consumed.set(true)
        bodyRef = null
    }

    override fun toString(): String = "OneUseActivationSubmission([REDACTED])"
}
