package com.ahmet.learn.androidarch.udf

import androidx.lifecycle.SavedStateHandle
import com.ahmet.learn.androidarch.shared.data.FakeCatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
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
 * Variant A against the shared checklist from docs/design-note.md, one test
 * per item, numbered to match. The comparison PR counts these, so the
 * mapping stays 1:1 on purpose.
 *
 * Style note: these are sociable unit tests (classical school). The
 * ViewModel is exercised together with the real use case and the fake
 * repository, because the behavior under test (debounce collapsing calls,
 * backoff spacing retries, favorites merging) lives in the COLLABORATION,
 * not in any single class.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class CatalogViewModelTest {

    private val banjo = instrument("banjo", "Banjo")
    private val guitar = instrument("guitar", "Guitar")
    private val ukulele = instrument("ukulele", "Ukulele")

    private val repository = FakeCatalogRepository(catalog = listOf(ukulele, guitar, banjo))

    private fun buildViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ) = CatalogViewModel(
        savedStateHandle = savedStateHandle,
        searchCatalog = SearchCatalogUseCase(repository),
        repository = repository,
    )

    @Test
    fun `1 initial load shows the full catalog`() = runTest {
        val viewModel = buildViewModel()
        val states = collectUiStates(viewModel)

        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        states.first().results shouldBe CatalogResults.Loading
        val content = states.last().results.shouldBeInstanceOf<CatalogResults.Content>()
        content.entries.map { it.item } shouldBe listOf(banjo, guitar, ukulele)
    }

    @Test
    fun `2 successful search shows matching items`() = runTest {
        val viewModel = buildViewModel()
        val states = collectUiStates(viewModel)

        viewModel.onQueryChange("gui")
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val content = states.last().results.shouldBeInstanceOf<CatalogResults.Content>()
        content.entries.map { it.item } shouldBe listOf(guitar)
    }

    @Test
    fun `3 a query with zero matches produces Empty`() = runTest {
        val viewModel = buildViewModel()
        val states = collectUiStates(viewModel)

        viewModel.onQueryChange("theremin")
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        states.last().results shouldBe CatalogResults.Empty
    }

    @Test
    fun `4 a failing search produces Error after retries are exhausted`() = runTest {
        repository.failuresRemaining = ATTEMPTS_PER_CYCLE
        val viewModel = buildViewModel()
        val states = collectUiStates(viewModel)

        advanceTimeBy(DEBOUNCE_AND_A_TICK + TOTAL_BACKOFF_MILLIS)

        states.last().results.shouldBeInstanceOf<CatalogResults.Error>()
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE
    }

    @Test
    fun `5 retry after error succeeds, with backoff spacing the attempts`() = runTest {
        repository.failuresRemaining = ATTEMPTS_PER_CYCLE
        val viewModel = buildViewModel()
        val states = collectUiStates(viewModel)

        // t = 300: attempt 1 fails. Backoff waits 500, then 1000.
        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        repository.searchCallCount shouldBe 1

        // Just before the second backoff delay elapses only 2 attempts ran,
        // and the screen still shows Loading: backoff really is waiting.
        advanceTimeBy(500 + 999)
        repository.searchCallCount shouldBe 2
        states.last().results shouldBe CatalogResults.Loading

        advanceTimeBy(2)
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE
        states.last().results.shouldBeInstanceOf<CatalogResults.Error>()

        // Failures are exhausted, so the manual retry's first attempt wins.
        viewModel.onRetry()
        advanceTimeBy(1)

        val content = states.last().results.shouldBeInstanceOf<CatalogResults.Content>()
        content.entries.map { it.item } shouldBe listOf(banjo, guitar, ukulele)
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE + 1
    }

    @Test
    fun `6 rapid typing debounces into a single search`() = runTest {
        val viewModel = buildViewModel()
        collectUiStates(viewModel)
        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        repository.searchCallCount shouldBe 1

        viewModel.onQueryChange("g")
        advanceTimeBy(100)
        viewModel.onQueryChange("gu")
        advanceTimeBy(100)
        viewModel.onQueryChange("gui")
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        repository.searchCallCount shouldBe 2
    }

    @Test
    fun `7 favorite toggle merges into results without a new search`() = runTest {
        val viewModel = buildViewModel()
        val states = collectUiStates(viewModel)
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        viewModel.onFavoriteToggle(ukulele.id)
        advanceTimeBy(1)

        val content = states.last().results.shouldBeInstanceOf<CatalogResults.Content>()
        content.entries.map { it.item } shouldBe listOf(ukulele, banjo, guitar)
        content.entries.first().isFavorite shouldBe true
        repository.searchCallCount shouldBe 1
    }

    @Test
    fun `8 the query is restored after recreation`() = runTest {
        // Process death simulated at the seam that matters: a fresh
        // ViewModel receiving a SavedStateHandle that already carries the
        // query, exactly what the framework reconstructs from the saved
        // bundle. The Bundle round trip itself is framework-owned and not
        // reproducible on the JVM.
        val firstHandle = SavedStateHandle()
        val firstViewModel = buildViewModel(firstHandle)
        collectUiStates(firstViewModel)
        firstViewModel.onQueryChange("gui")
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val restoredHandle = SavedStateHandle(
            mapOf(CatalogViewModel.QUERY_SAVED_STATE_KEY to firstHandle.get<String>(CatalogViewModel.QUERY_SAVED_STATE_KEY)),
        )
        val recreatedViewModel = buildViewModel(restoredHandle)
        val states = collectUiStates(recreatedViewModel)
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        states.last().query shouldBe "gui"
        val content = states.last().results.shouldBeInstanceOf<CatalogResults.Content>()
        content.entries.map { it.item } shouldBe listOf(guitar)
    }

    private fun TestScope.collectUiStates(viewModel: CatalogViewModel): List<CatalogUiState> {
        val states = mutableListOf<CatalogUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { states.add(it) }
        }
        return states
    }

    private fun instrument(id: String, name: String) = CatalogItem(
        id = CatalogItemId(id),
        name = name,
        family = "Test family",
        description = "Test description",
    )

    private companion object {
        const val DEBOUNCE_AND_A_TICK = 301L
        const val ATTEMPTS_PER_CYCLE = 3
        const val TOTAL_BACKOFF_MILLIS = 500L + 1_000L
    }
}
