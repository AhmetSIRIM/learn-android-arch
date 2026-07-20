package com.ahmet.learn.androidarch.shared.domain

import kotlin.math.pow
import kotlin.time.Duration

/**
 * The backoff SCHEDULE as a pure value: delay for retry N, null when
 * exhausted. Deciding when to retry (and actually delaying) stays in each
 * presentation variant; splitting policy from trigger keeps this testable
 * as arithmetic and lets the comparison chapter show how each architecture
 * expresses the same retry loop. No jitter on purpose: deterministic delays
 * keep the variants' virtual-time tests exact; production backoff adds
 * jitter to avoid thundering herds.
 */
data class ExponentialBackoff(
    val baseDelay: Duration,
    val factor: Double,
    val maxRetries: Int,
) {
    init {
        require(baseDelay.isPositive()) { "baseDelay must be positive" }
        require(factor >= 1.0) { "factor below 1 would shrink, not back off" }
        require(maxRetries >= 0) { "maxRetries must not be negative" }
    }

    fun delayBeforeRetry(retryNumber: Int): Duration? {
        require(retryNumber >= 1) { "retries are counted from 1" }
        if (retryNumber > maxRetries) return null
        return baseDelay * factor.pow(retryNumber - 1)
    }
}
