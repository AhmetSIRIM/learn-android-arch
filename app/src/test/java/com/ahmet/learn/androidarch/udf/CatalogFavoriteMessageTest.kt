package com.ahmet.learn.androidarch.udf

import androidx.lifecycle.SavedStateHandle
import com.ahmet.learn.androidarch.shared.data.FakeCatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import com.ahmet.learn.androidarch.testing.MainDispatcherExtension
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

/**
 * The state-reduction counterpart to the Channel antipattern this commit
 * removes. The first test is the same scenario that previously DROPPED the
 * event (no collector attached at emission time); with the message held in
 * state it now reaches the late collector, because state is a value that
 * waits, not a signal that fires.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class CatalogFavoriteMessageTest {

    private val guitar = CatalogItem(
        id = CatalogItemId("guitar"),
        name = "Guitar",
        family = "Strings",
        description = "Six strings, fretted neck; plucked or strummed.",
    )

    private val repository = FakeCatalogRepository(catalog = listOf(guitar))

    private fun buildViewModel() = CatalogViewModel(
        savedStateHandle = SavedStateHandle(),
        searchCatalog = SearchCatalogUseCase(repository),
        repository = repository,
    )

    @Test
    fun `a message produced while no UI is collecting reaches a late collector`() = runTest {
        val viewModel = buildViewModel()
        // Same hostile window as the antipattern test: nobody collecting.
        viewModel.onFavoriteToggle(guitar.id)
        advanceTimeBy(1)

        val states = mutableListOf<CatalogUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { states.add(it) }
        }
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        states.last().favoriteSavedMessage shouldBe "Favorite saved"
    }

    @Test
    fun `marking the message shown clears it from state`() = runTest {
        val viewModel = buildViewModel()
        val states = mutableListOf<CatalogUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { states.add(it) }
        }
        // Past the debounce first: uiState's combine emits nothing until
        // the results source produces its first value.
        viewModel.onFavoriteToggle(guitar.id)
        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        states.last().favoriteSavedMessage shouldBe "Favorite saved"

        viewModel.onFavoriteSavedMessageShown()
        advanceTimeBy(1)

        states.last().favoriteSavedMessage.shouldBeNull()
    }

    private companion object {
        const val DEBOUNCE_AND_A_TICK = 301L
    }
}
