package com.ahmet.learn.androidarch.mvi

import androidx.lifecycle.SavedStateHandle
import com.ahmet.learn.androidarch.shared.data.FakeCatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import com.ahmet.learn.androidarch.testing.MainDispatcherExtension
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

/**
 * Variant B against the same shared checklist as Variant A, one test per
 * item plus the replay test that is this variant's whole reason to exist.
 *
 * Note what the store's shape buys the tests: state is a plain hot
 * StateFlow, so assertions read state.value directly, no collector
 * choreography. The cost shows up elsewhere; the pipelines run eagerly from
 * init whether or not any UI is attached.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class CatalogMviViewModelTest {

    private val banjo = instrument("banjo", "Banjo")
    private val guitar = instrument("guitar", "Guitar")
    private val ukulele = instrument("ukulele", "Ukulele")

    private val repository = FakeCatalogRepository(catalog = listOf(ukulele, guitar, banjo))

    private fun buildViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ) = CatalogMviViewModel(
        savedStateHandle = savedStateHandle,
        searchCatalog = SearchCatalogUseCase(repository),
        repository = repository,
    )

    @Test
    fun `1 initial load shows the full catalog`() = runTest {
        val viewModel = buildViewModel()

        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val content = viewModel.state.value.phase.shouldBeInstanceOf<CatalogPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(banjo, guitar, ukulele)
    }

    @Test
    fun `2 successful search shows matching items`() = runTest {
        val viewModel = buildViewModel()

        viewModel.dispatch(CatalogIntent.FromUser.QueryChanged("gui"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val content = viewModel.state.value.phase.shouldBeInstanceOf<CatalogPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(guitar)
    }

    @Test
    fun `3 a query with zero matches produces Empty`() = runTest {
        val viewModel = buildViewModel()

        viewModel.dispatch(CatalogIntent.FromUser.QueryChanged("theremin"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        viewModel.state.value.phase shouldBe CatalogPhase.Empty
    }

    @Test
    fun `4 a failing search produces Error after retries are exhausted`() = runTest {
        repository.failuresRemaining = ATTEMPTS_PER_CYCLE
        val viewModel = buildViewModel()

        advanceTimeBy(DEBOUNCE_AND_A_TICK + TOTAL_BACKOFF_MILLIS)

        viewModel.state.value.phase.shouldBeInstanceOf<CatalogPhase.Error>()
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE
    }

    @Test
    fun `5 retry after error succeeds, with backoff spacing the attempts`() = runTest {
        repository.failuresRemaining = ATTEMPTS_PER_CYCLE
        val viewModel = buildViewModel()

        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        repository.searchCallCount shouldBe 1

        advanceTimeBy(500 + 999)
        repository.searchCallCount shouldBe 2
        viewModel.state.value.phase shouldBe CatalogPhase.Loading

        advanceTimeBy(2)
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE
        viewModel.state.value.phase.shouldBeInstanceOf<CatalogPhase.Error>()

        viewModel.dispatch(CatalogIntent.FromUser.RetryClicked)
        advanceTimeBy(1)

        val content = viewModel.state.value.phase.shouldBeInstanceOf<CatalogPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(banjo, guitar, ukulele)
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE + 1
    }

    @Test
    fun `6 rapid typing debounces into a single search`() = runTest {
        val viewModel = buildViewModel()
        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        repository.searchCallCount shouldBe 1

        viewModel.dispatch(CatalogIntent.FromUser.QueryChanged("g"))
        advanceTimeBy(100)
        viewModel.dispatch(CatalogIntent.FromUser.QueryChanged("gu"))
        advanceTimeBy(100)
        viewModel.dispatch(CatalogIntent.FromUser.QueryChanged("gui"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        repository.searchCallCount shouldBe 2
    }

    @Test
    fun `7 favorite toggle merges into results without a new search`() = runTest {
        val viewModel = buildViewModel()
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        viewModel.dispatch(CatalogIntent.FromUser.FavoriteToggled(ukulele.id))
        advanceTimeBy(1)

        val content = viewModel.state.value.phase.shouldBeInstanceOf<CatalogPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(ukulele, banjo, guitar)
        content.entries.first().isFavorite shouldBe true
        viewModel.state.value.favoriteSavedMessage shouldBe "Favorite saved"
        repository.searchCallCount shouldBe 1
    }

    @Test
    fun `8 the query is restored after recreation`() = runTest {
        val firstHandle = SavedStateHandle()
        val firstViewModel = buildViewModel(firstHandle)
        firstViewModel.dispatch(CatalogIntent.FromUser.QueryChanged("gui"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val restoredHandle = SavedStateHandle(
            mapOf(
                CatalogMviViewModel.QUERY_SAVED_STATE_KEY to
                    firstHandle.get<String>(CatalogMviViewModel.QUERY_SAVED_STATE_KEY),
            ),
        )
        val recreatedViewModel = buildViewModel(restoredHandle)
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        recreatedViewModel.state.value.query shouldBe "gui"
        val content = recreatedViewModel.state.value.phase.shouldBeInstanceOf<CatalogPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(guitar)
    }

    @Test
    fun `folding the intent log over reduce rebuilds the current state`() = runTest {
        val viewModel = buildViewModel()
        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        viewModel.dispatch(CatalogIntent.FromUser.QueryChanged("gui"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        viewModel.dispatch(CatalogIntent.FromUser.FavoriteToggled(guitar.id))
        advanceTimeBy(1)
        viewModel.dispatch(CatalogIntent.FromUser.ItemOpened(guitar.id))
        advanceTimeBy(1)

        val replayed = viewModel.intentLog.value.fold(CatalogMviState()) { state, intent ->
            reduce(state, intent)
        }

        replayed shouldBe viewModel.state.value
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
