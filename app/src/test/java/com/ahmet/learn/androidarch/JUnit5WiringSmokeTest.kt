package com.ahmet.learn.androidarch

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Proves the test toolchain end to end: the de.mannodermaus.android-junit5
 * plugin routes local unit tests through the JUnit Platform, the Jupiter
 * engine executes them, and Kotest's infix assertion DSL resolves.
 *
 * Deliberately trivial. If this test does not RUN, the wiring is broken in a
 * way that would otherwise surface as "0 tests executed" and silently green
 * builds; that failure mode is exactly why a wiring smoke test earns its
 * place while a "1 + 1 == 2" test normally would not.
 */
class JUnit5WiringSmokeTest {

    @Test
    fun `jupiter engine executes tests written against kotest assertions`() {
        listOf("junit-platform", "jupiter", "kotest").size shouldBe 3
    }
}
