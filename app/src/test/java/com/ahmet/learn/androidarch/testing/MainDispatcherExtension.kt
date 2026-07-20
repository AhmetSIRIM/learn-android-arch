package com.ahmet.learn.androidarch.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext

/**
 * Replaces Dispatchers.Main with a [StandardTestDispatcher] around each test.
 *
 * ViewModels launch into viewModelScope, which is hard-wired to
 * Dispatchers.Main.immediate; on the JVM there is no Android main looper, so
 * without this swap every ViewModel test dies with
 * "Module with the Main dispatcher had failed to initialize".
 *
 * runTest detects that Main is a TestDispatcher and reuses its scheduler,
 * so virtual time advanced inside a test also advances viewModelScope work;
 * that single shared clock is what makes debounce and backoff assertable
 * without real sleeping.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherExtension : BeforeEachCallback, AfterEachCallback {

    override fun beforeEach(context: ExtensionContext) {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    override fun afterEach(context: ExtensionContext) {
        Dispatchers.resetMain()
    }
}
