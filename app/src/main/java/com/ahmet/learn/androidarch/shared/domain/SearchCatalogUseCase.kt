package com.ahmet.learn.androidarch.shared.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * The one place the business rule lives: favorites merge into search results
 * ordered favorites-first, then alphabetical within each group. Every
 * variant collects this flow, so the rule cannot drift between variants.
 *
 * Searches ONCE per query, then keeps re-ordering the same results as
 * favorites change (emitAll over the favorites flow). The alternative,
 * combining a search flow with the favorites flow, would re-run the search
 * on every favorite toggle; correct but wasteful, and it would blur which of
 * the two sources is actually observable. Errors are not caught here: retry
 * is a presentation decision, so the exception must reach the collector.
 */
class SearchCatalogUseCase(
    private val repository: CatalogRepository,
) {
    operator fun invoke(query: String): Flow<List<CatalogEntry>> = flow {
        val matches = repository.searchCatalog(query.trim())
        emitAll(
            repository.observeFavoriteIds().map { favoriteIds ->
                orderForDisplay(matches, favoriteIds)
            },
        )
    }

    private fun orderForDisplay(
        matches: List<CatalogItem>,
        favoriteIds: Set<CatalogItemId>,
    ): List<CatalogEntry> =
        matches
            .map { item -> CatalogEntry(item = item, isFavorite = item.id in favoriteIds) }
            .sortedWith(
                compareByDescending<CatalogEntry> { it.isFavorite }
                    .thenBy { it.item.name.lowercase() },
            )
}
