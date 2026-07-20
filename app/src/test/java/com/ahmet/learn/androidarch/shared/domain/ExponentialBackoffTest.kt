package com.ahmet.learn.androidarch.shared.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Pins the backoff schedule as pure arithmetic: no clocks, no coroutines,
 * no randomness. Variants own WHEN to retry; this policy owns only HOW LONG
 * to wait, which is why it can be tested without a dispatcher.
 */
class ExponentialBackoffTest {

    private val policy = ExponentialBackoff(
        baseDelay = 500.milliseconds,
        factor = 2.0,
        maxRetries = 3,
    )

    @Test
    fun `delay doubles with each retry`() {
        policy.delayBeforeRetry(1) shouldBe 500.milliseconds
        policy.delayBeforeRetry(2) shouldBe 1.seconds
        policy.delayBeforeRetry(3) shouldBe 2.seconds
    }

    @Test
    fun `returns null once retries are exhausted`() {
        policy.delayBeforeRetry(4).shouldBeNull()
    }

    @Test
    fun `rejects a retry number below one`() {
        shouldThrow<IllegalArgumentException> {
            policy.delayBeforeRetry(0)
        }
    }
}
