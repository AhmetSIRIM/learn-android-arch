package com.ahmet.learn.androidarch.shared.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/**
 * Covers the one business rule this project keeps in the domain layer:
 * favorites merge into search results (favorites first, then the rest, both
 * groups alphabetical), and the merged list stays live as favorites change
 * without re-running the search.
 *
 * Uses a Stub (canned search results, an externally mutable favorites flow)
 * rather than the FakeCatalogRepository so these tests exercise only the use
 * case's own logic, never the fake's filtering.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchCatalogUseCaseTest {

    private val cello = instrument("cello", "Cello")
    private val drums = instrument("drums", "Drums")
    private val guitar = instrument("guitar", "Guitar")

    @Test
    fun `orders favorites first, both groups alphabetical`() = runTest {
        val repository = StubCatalogRepository(
            searchResults = listOf(guitar, cello, drums),
            initialFavoriteIds = setOf(guitar.id),
        )
        val useCase = SearchCatalogUseCase(repository)

        val entries = useCase("").first()

        entries.map { it.item } shouldBe listOf(guitar, cello, drums)
        entries.map { it.isFavorite } shouldBe listOf(true, false, false)
    }

    @Test
    fun `favorite change re-emits new ordering without a second search`() = runTest {
        val repository = StubCatalogRepository(
            searchResults = listOf(cello, drums, guitar),
            initialFavoriteIds = emptySet(),
        )
        val useCase = SearchCatalogUseCase(repository)
        val emissions = mutableListOf<List<CatalogEntry>>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            useCase("").collect { emissions.add(it) }
        }

        repository.favoriteIds.value = setOf(guitar.id)
        collector.cancel()

        emissions.size shouldBe 2
        emissions.last().map { it.item } shouldBe listOf(guitar, cello, drums)
        repository.searchCallCount shouldBe 1
    }

    @Test
    fun `search failure propagates to the collector`() = runTest {
        val repository = StubCatalogRepository(
            searchResults = emptyList(),
            searchFailure = CatalogUnavailableException("catalog is down"),
        )
        val useCase = SearchCatalogUseCase(repository)

        shouldThrow<CatalogUnavailableException> {
            useCase("guitar").first()
        }
    }

    @Test
    fun `query is trimmed before reaching the repository`() = runTest {
        val repository = StubCatalogRepository(searchResults = emptyList())
        val useCase = SearchCatalogUseCase(repository)

        useCase("  guitar  ").first()

        repository.lastQuery shouldBe "guitar"
    }

    private fun instrument(id: String, name: String) = CatalogItem(
        id = CatalogItemId(id),
        name = name,
        family = "Test family",
        description = "Test description",
    )
}

/**
 * Stub: canned search results and a favorites flow the test mutates
 * directly. [toggleFavorite] is unsupported on purpose; the use case never
 * calls it, and implementing it here would quietly grow this stub into a
 * second, untested fake.
 */
private class StubCatalogRepository(
    private val searchResults: List<CatalogItem>,
    initialFavoriteIds: Set<CatalogItemId> = emptySet(),
    private val searchFailure: CatalogUnavailableException? = null,
) : CatalogRepository {

    val favoriteIds = MutableStateFlow(initialFavoriteIds)

    var searchCallCount = 0
        private set

    var lastQuery: String? = null
        private set

    override suspend fun searchCatalog(query: String): List<CatalogItem> {
        searchCallCount++
        lastQuery = query
        searchFailure?.let { throw it }
        return searchResults
    }

    override suspend fun getCatalogItem(id: CatalogItemId): CatalogItem? {
        error("not stubbed: the search use case never looks up single items")
    }

    override fun observeFavoriteIds(): Flow<Set<CatalogItemId>> = favoriteIds

    override suspend fun toggleFavorite(id: CatalogItemId) {
        error("not stubbed: the use case must never toggle favorites itself")
    }
}
