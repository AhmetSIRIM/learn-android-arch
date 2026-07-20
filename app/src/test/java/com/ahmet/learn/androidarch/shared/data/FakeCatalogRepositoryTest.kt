package com.ahmet.learn.androidarch.shared.data

import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.CatalogUnavailableException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

/**
 * The fake is the only data source the app ships, so its behavior IS the
 * backend contract: filtering, simulated latency, and failure injection all
 * need pinning or every downstream variant test inherits an untested
 * dependency. Delay tests run on virtual time (runTest), so a two-second
 * simulated latency costs no wall-clock time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FakeCatalogRepositoryTest {

    private val guitar = instrument("guitar", "Guitar")
    private val cello = instrument("cello", "Cello")

    @Test
    fun `blank query returns the full catalog`() = runTest {
        val repository = FakeCatalogRepository(catalog = listOf(guitar, cello))

        repository.searchCatalog("  ") shouldBe listOf(guitar, cello)
    }

    @Test
    fun `search matches on name, case-insensitively`() = runTest {
        val repository = FakeCatalogRepository(catalog = listOf(guitar, cello))

        repository.searchCatalog("GUI") shouldBe listOf(guitar)
    }

    @Test
    fun `search honors the configured delay`() = runTest {
        val repository = FakeCatalogRepository(catalog = listOf(guitar))
        repository.searchDelay = 2.seconds
        val before = testScheduler.currentTime

        repository.searchCatalog("")

        testScheduler.currentTime - before shouldBe 2_000L
    }

    @Test
    fun `injected failures throw until exhausted, then search recovers`() = runTest {
        val repository = FakeCatalogRepository(catalog = listOf(guitar))
        repository.failuresRemaining = 2

        shouldThrow<CatalogUnavailableException> { repository.searchCatalog("") }
        shouldThrow<CatalogUnavailableException> { repository.searchCatalog("") }

        repository.searchCatalog("") shouldBe listOf(guitar)
    }

    @Test
    fun `getCatalogItem returns the item for a known id, null otherwise`() = runTest {
        val repository = FakeCatalogRepository(catalog = listOf(guitar, cello))

        repository.getCatalogItem(guitar.id) shouldBe guitar
        repository.getCatalogItem(CatalogItemId("theremin")) shouldBe null
    }

    @Test
    fun `toggleFavorite adds the id, a second toggle removes it`() = runTest {
        val repository = FakeCatalogRepository(catalog = listOf(guitar))

        repository.toggleFavorite(guitar.id)
        repository.observeFavoriteIds().first() shouldBe setOf(guitar.id)

        repository.toggleFavorite(guitar.id)
        repository.observeFavoriteIds().first() shouldBe emptySet()
    }

    @Test
    fun `the poison query always fails, other queries succeed`() = runTest {
        val repository = FakeCatalogRepository(catalog = listOf(guitar))
        repository.poisonQuery = "fail"

        shouldThrow<CatalogUnavailableException> { repository.searchCatalog("fail") }
        shouldThrow<CatalogUnavailableException> { repository.searchCatalog("  FAIL ") }

        repository.searchCatalog("gui") shouldBe listOf(guitar)
    }

    @Test
    fun `counts every search call, including failed ones`() = runTest {
        val repository = FakeCatalogRepository(catalog = listOf(guitar))
        repository.failuresRemaining = 1

        shouldThrow<CatalogUnavailableException> { repository.searchCatalog("") }
        repository.searchCatalog("")

        repository.searchCallCount shouldBe 2
    }

    @Test
    fun `default catalog is non-empty with unique ids`() {
        InstrumentCatalog.items.shouldNotBeEmpty()

        val ids = InstrumentCatalog.items.map { it.id }
        ids.toSet().size shouldBe ids.size
    }

    private fun instrument(id: String, name: String) = CatalogItem(
        id = CatalogItemId(id),
        name = name,
        family = "Test family",
        description = "Test description",
    )
}
