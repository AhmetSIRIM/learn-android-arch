package com.ahmet.learn.androidarch.udf

import com.ahmet.learn.androidarch.shared.data.FakeCatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.testing.MainDispatcherExtension
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

/**
 * The detail screen re-fetches by id (never trusts navigation arguments to
 * carry data) and its favorite flag is LIVE: a toggle made anywhere in the
 * app must show here without a refresh, because the flag joins the
 * favorites flow rather than being read once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class CatalogDetailViewModelTest {

    private val guitar = CatalogItem(
        id = CatalogItemId("guitar"),
        name = "Guitar",
        family = "Strings",
        description = "Six strings, fretted neck; plucked or strummed.",
    )

    private val repository = FakeCatalogRepository(catalog = listOf(guitar))

    @Test
    fun `shows the item with its favorite flag`() = runTest {
        val viewModel = CatalogDetailViewModel(guitar.id, repository)
        val states = collectUiStates(viewModel)

        advanceTimeBy(1)

        val content = states.last().shouldBeInstanceOf<CatalogDetailUiState.Content>()
        content.entry.item shouldBe guitar
        content.entry.isFavorite shouldBe false
    }

    @Test
    fun `an unknown id resolves to NotFound`() = runTest {
        val viewModel = CatalogDetailViewModel(CatalogItemId("theremin"), repository)
        val states = collectUiStates(viewModel)

        advanceTimeBy(1)

        states.last() shouldBe CatalogDetailUiState.NotFound
    }

    @Test
    fun `favorite toggle flips the flag live`() = runTest {
        val viewModel = CatalogDetailViewModel(guitar.id, repository)
        val states = collectUiStates(viewModel)
        advanceTimeBy(1)

        viewModel.onFavoriteToggle()
        advanceTimeBy(1)

        val content = states.last().shouldBeInstanceOf<CatalogDetailUiState.Content>()
        content.entry.isFavorite shouldBe true
    }

    private fun TestScope.collectUiStates(viewModel: CatalogDetailViewModel): List<CatalogDetailUiState> {
        val states = mutableListOf<CatalogDetailUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { states.add(it) }
        }
        return states
    }
}
