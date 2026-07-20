package com.ahmet.learn.androidarch.molecule

import com.ahmet.learn.androidarch.shared.data.FakeCatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/**
 * Variant C against the same shared checklist, one test per item. No Main
 * dispatcher swap here, unlike Variants A and B: the presenter has no
 * viewModelScope, it runs wherever launchComposePresenter was launched,
 * which in these tests is the test scheduler directly. Events travel
 * through a Channel because a SharedFlow with no replay would reintroduce
 * exactly the dropped-event problem milestone 3 buried.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogPresenterTest {

    private val banjo = instrument("banjo", "Banjo")
    private val guitar = instrument("guitar", "Guitar")
    private val ukulele = instrument("ukulele", "Ukulele")

    private val repository = FakeCatalogRepository(catalog = listOf(ukulele, guitar, banjo))
    private val events = Channel<CatalogPresenterEvent>(Channel.UNLIMITED)

    private fun TestScope.startPresenter(
        initialQuery: String = "",
        onQueryChangedForSaving: (String) -> Unit = {},
    ): StateFlow<CatalogPresenterState> = backgroundScope.launchComposePresenter {
        CatalogPresenter(
            events = events.receiveAsFlow(),
            searchCatalog = SearchCatalogUseCase(repository),
            repository = repository,
            initialQuery = initialQuery,
            onQueryChangedForSaving = onQueryChangedForSaving,
        )
    }

    @Test
    fun `1 initial load shows the full catalog`() = runTest {
        val presenter = startPresenter()
        presenter.value.phase shouldBe CatalogResultsPhase.Loading

        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val content = presenter.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(banjo, guitar, ukulele)
    }

    @Test
    fun `2 successful search shows matching items`() = runTest {
        val presenter = startPresenter()

        events.send(CatalogPresenterEvent.QueryChanged("gui"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val content = presenter.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(guitar)
    }

    @Test
    fun `3 a query with zero matches produces Empty`() = runTest {
        val presenter = startPresenter()

        events.send(CatalogPresenterEvent.QueryChanged("theremin"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        presenter.value.phase shouldBe CatalogResultsPhase.Empty
    }

    @Test
    fun `4 a failing search produces Error after retries are exhausted`() = runTest {
        repository.failuresRemaining = ATTEMPTS_PER_CYCLE
        val presenter = startPresenter()

        advanceTimeBy(DEBOUNCE_AND_A_TICK + TOTAL_BACKOFF_MILLIS)

        presenter.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Error>()
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE
    }

    @Test
    fun `5 retry after error succeeds, with backoff spacing the attempts`() = runTest {
        repository.failuresRemaining = ATTEMPTS_PER_CYCLE
        val presenter = startPresenter()

        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        repository.searchCallCount shouldBe 1

        advanceTimeBy(500 + 999)
        repository.searchCallCount shouldBe 2
        presenter.value.phase shouldBe CatalogResultsPhase.Loading

        advanceTimeBy(2)
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE
        presenter.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Error>()

        events.send(CatalogPresenterEvent.RetryClicked)
        advanceTimeBy(1)

        val content = presenter.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(banjo, guitar, ukulele)
        repository.searchCallCount shouldBe ATTEMPTS_PER_CYCLE + 1
    }

    @Test
    fun `6 rapid typing debounces into a single search`() = runTest {
        val presenter = startPresenter()
        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        repository.searchCallCount shouldBe 1

        events.send(CatalogPresenterEvent.QueryChanged("g"))
        advanceTimeBy(100)
        events.send(CatalogPresenterEvent.QueryChanged("gu"))
        advanceTimeBy(100)
        events.send(CatalogPresenterEvent.QueryChanged("gui"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        repository.searchCallCount shouldBe 2
        presenter.value.query shouldBe "gui"
    }

    @Test
    fun `7 favorite toggle merges into results without a new search`() = runTest {
        val presenter = startPresenter()
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        events.send(CatalogPresenterEvent.FavoriteToggled(ukulele.id))
        advanceTimeBy(1)

        val content = presenter.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(ukulele, banjo, guitar)
        content.entries.first().isFavorite shouldBe true
        presenter.value.favoriteSavedMessage shouldBe "Favorite saved"
        repository.searchCallCount shouldBe 1
    }

    @Test
    fun `8 the query is restored after recreation`() = runTest {
        var savedQuery = ""
        val firstPresenter = startPresenter(onQueryChangedForSaving = { savedQuery = it })
        events.send(CatalogPresenterEvent.QueryChanged("gui"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)
        firstPresenter.value.query shouldBe "gui"

        val recreatedPresenter = startPresenter(initialQuery = savedQuery)
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        recreatedPresenter.value.query shouldBe "gui"
        val content = recreatedPresenter.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(guitar)
    }

    @Test
    fun `opening an item resolves its detail, back closes it`() = runTest {
        val presenter = startPresenter()
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        events.send(CatalogPresenterEvent.ItemOpened(guitar.id))
        advanceTimeBy(1)
        presenter.value.detail shouldBe DetailPresentation(
            itemId = guitar.id,
            lookup = DetailPresentation.Lookup.Found(guitar),
        )

        events.send(CatalogPresenterEvent.BackFromDetail)
        advanceTimeBy(1)
        presenter.value.detail shouldBe null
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
