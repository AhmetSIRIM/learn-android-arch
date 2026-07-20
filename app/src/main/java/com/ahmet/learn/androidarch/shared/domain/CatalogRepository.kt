package com.ahmet.learn.androidarch.shared.domain

import kotlinx.coroutines.flow.Flow

/**
 * Thrown when the catalog source cannot serve a search. Domain-owned so the
 * presentation layer never matches on transport exceptions (IOException and
 * friends), which would leak the data layer's choice of technology upward.
 */
class CatalogUnavailableException(message: String) : Exception(message)

/**
 * Deliberately asymmetric: search is a one-shot suspend call (a query has a
 * single answer at a point in time) while favorites are a [Flow] (they keep
 * changing while a screen is visible). Collapsing both into flows would hide
 * the fact that only one of them is genuinely observable state.
 */
interface CatalogRepository {

    /**
     * Returns items matching [query]; a blank query matches the whole
     * catalog. Throws [CatalogUnavailableException] when the source fails.
     */
    suspend fun searchCatalog(query: String): List<CatalogItem>

    /**
     * Null when the id is unknown. Exists so detail screens re-fetch from
     * the source of truth instead of carrying whole items through
     * navigation arguments, which would fork the data into two copies that
     * can disagree.
     */
    suspend fun getCatalogItem(id: CatalogItemId): CatalogItem?

    fun observeFavoriteIds(): Flow<Set<CatalogItemId>>

    suspend fun toggleFavorite(id: CatalogItemId)
}
