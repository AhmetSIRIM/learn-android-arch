package com.ahmet.learn.androidarch.shared.data

import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.CatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogUnavailableException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration

/**
 * Fake: a working in-memory implementation, not canned answers. It is both
 * the app's only shipped data source and the test double, so the same code
 * path is exercised in production and in tests.
 *
 * Matches a real implementation in:
 * - the [CatalogRepository] contract, including blank-query-matches-all
 * - failures surfacing as [CatalogUnavailableException] after latency, the
 *   way a real backend times out or 500s only after the round trip
 * - favorites as hot observable state
 *
 * Diverges from a real implementation in:
 * - [searchDelay] is fixed and deterministic; real latency varies per call
 * - [failuresRemaining] is a countdown knob; real failures are not scheduled
 * - favorites live in process memory only, so they reset on process death
 *   (the query, by contrast, must survive; that asymmetry is deliberate and
 *   exercised by checklist item 8)
 * - matching is substring-on-name only; no ranking, tokenizing, or fuzziness
 */
class FakeCatalogRepository(
    private val catalog: List<CatalogItem> = InstrumentCatalog.items,
) : CatalogRepository {

    /** Simulated round-trip latency, applied before success AND failure. */
    var searchDelay: Duration = Duration.ZERO

    /** Each search consumes one failure while above zero, then recovery. */
    var failuresRemaining: Int = 0

    /**
     * A query that always fails (case-insensitive, trimmed). Unlike
     * [failuresRemaining], this knob makes the error path reachable BY THE
     * USER in the shipped app: type the poison word, watch retry and
     * backoff play out. Null disables it.
     */
    var poisonQuery: String? = null

    /**
     * Observation knob for debounce tests: rapid typing must collapse into
     * one search, and counting calls here is the only JVM-visible proof.
     * Counts failed calls too, so retry tests can assert attempt counts.
     */
    var searchCallCount: Int = 0
        private set

    private val favoriteIds = MutableStateFlow(emptySet<CatalogItemId>())

    override suspend fun getCatalogItem(id: CatalogItemId): CatalogItem? =
        catalog.firstOrNull { it.id == id }

    override suspend fun searchCatalog(query: String): List<CatalogItem> {
        searchCallCount++
        delay(searchDelay)
        if (failuresRemaining > 0) {
            failuresRemaining--
            throw CatalogUnavailableException("Simulated catalog failure")
        }
        val trimmed = query.trim()
        if (trimmed.equals(poisonQuery, ignoreCase = true)) {
            throw CatalogUnavailableException("Simulated catalog failure")
        }
        if (trimmed.isEmpty()) return catalog
        return catalog.filter { it.name.contains(trimmed, ignoreCase = true) }
    }

    override fun observeFavoriteIds(): Flow<Set<CatalogItemId>> = favoriteIds.asStateFlow()

    override suspend fun toggleFavorite(id: CatalogItemId) {
        favoriteIds.update { current ->
            if (id in current) current - id else current + id
        }
    }
}
