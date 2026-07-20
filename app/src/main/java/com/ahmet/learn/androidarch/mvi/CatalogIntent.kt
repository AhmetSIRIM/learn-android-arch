package com.ahmet.learn.androidarch.mvi

import com.ahmet.learn.androidarch.shared.domain.CatalogEntry
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId

/**
 * Everything that can happen, as one sealed hierarchy. The split into
 * FromUser and FromSystem is the load-bearing MVI decision: async outcomes
 * (search results, favorites updates) are not exceptions to the
 * intent-reduce loop, they ARE intents, which is what makes the reducer
 * pure and the whole state history a foldable log. The UI may only
 * dispatch FromUser; FromSystem is produced by the store's own effects.
 */
sealed interface CatalogIntent {

    sealed interface FromUser : CatalogIntent {

        data class QueryChanged(val query: String) : FromUser

        data class FavoriteToggled(val itemId: CatalogItemId) : FromUser

        data object RetryClicked : FromUser

        data class ItemOpened(val itemId: CatalogItemId) : FromUser

        data object BackFromDetail : FromUser

        data object FavoriteSavedMessageShown : FromUser
    }

    sealed interface FromSystem : CatalogIntent {

        data object SearchStarted : FromSystem

        data class SearchSucceeded(val entries: List<CatalogEntry>) : FromSystem

        data class SearchFailed(val message: String) : FromSystem

        data class FavoritesChanged(val favoriteIds: Set<CatalogItemId>) : FromSystem

        /** Null item means the id resolved to nothing (removed, bad link). */
        data class DetailLoaded(val item: CatalogItem?) : FromSystem
    }
}
