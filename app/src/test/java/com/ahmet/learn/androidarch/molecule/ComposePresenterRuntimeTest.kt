package com.ahmet.learn.androidarch.molecule

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/**
 * Pins the contract of the hand-rolled Molecule core: a @Composable
 * function with no UI, driven by the real Compose runtime (Recomposer,
 * frame clock, snapshot system), observable as a StateFlow on a plain JVM
 * test dispatcher. If these tests pass, everything Compose's runtime gives
 * UI code (remember, LaunchedEffect, snapshot-write-triggers-recompose)
 * provably works for presenters with no Android and no screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ComposePresenterRuntimeTest {

    @Test
    fun `the initial composition is available synchronously`() = runTest {
        val presenter = backgroundScope.launchComposePresenter { "hello" }

        presenter.value shouldBe "hello"
    }

    @Test
    fun `a snapshot state write triggers recomposition and a new value`() = runTest {
        val counter = mutableIntStateOf(0)
        val presenter = backgroundScope.launchComposePresenter { "count: ${counter.intValue}" }
        presenter.value shouldBe "count: 0"

        counter.intValue = 1
        advanceTimeBy(1)

        presenter.value shouldBe "count: 1"
    }

    @Test
    fun `LaunchedEffect runs inside the presenter and can drive state over time`() = runTest {
        val presenter = backgroundScope.launchComposePresenter {
            var label by remember { mutableStateOf("waiting") }
            LaunchedEffect(Unit) {
                delay(100)
                label = "done"
            }
            label
        }
        presenter.value shouldBe "waiting"

        advanceTimeBy(101)

        presenter.value shouldBe "done"
    }

    @Test
    fun `cancelling the host scope stops recomposition`() = runTest {
        val counter = mutableIntStateOf(0)
        val presenter = backgroundScope.launchComposePresenter { "count: ${counter.intValue}" }
        presenter.value shouldBe "count: 0"

        backgroundScope.coroutineContext.cancelChildren()
        advanceTimeBy(1)
        counter.intValue = 1
        advanceTimeBy(1)

        presenter.value shouldBe "count: 0"
    }
}
