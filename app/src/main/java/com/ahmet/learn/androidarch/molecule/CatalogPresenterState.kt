package com.ahmet.learn.androidarch.molecule

import com.ahmet.learn.androidarch.shared.domain.CatalogEntry
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId

/**
 * Variant C's output value, returned from a composable function instead of
 * assembled in a reducer or a flow pipeline. Shaped close to Variant B's
 * state (navigation included) so the comparison isolates the MECHANISM
 * (Compose runtime versus hand-rolled loop), not the state design.
 */
data class CatalogPresenterState(
    val query: String = "",
    val phase: CatalogResultsPhase = CatalogResultsPhase.Loading,
    val favoriteIds: Set<CatalogItemId> = emptySet(),
    val detail: DetailPresentation? = null,
    val favoriteSavedMessage: String? = null,
)

sealed interface CatalogResultsPhase {

    data object Loading : CatalogResultsPhase

    data class Content(val entries: List<CatalogEntry>) : CatalogResultsPhase

    data object Empty : CatalogResultsPhase

    data class Error(val message: String) : CatalogResultsPhase
}

data class DetailPresentation(
    val itemId: CatalogItemId,
    val lookup: Lookup,
) {
    sealed interface Lookup {

        data object Loading : Lookup

        data class Found(val item: CatalogItem) : Lookup

        data object Missing : Lookup
    }
}

sealed interface CatalogPresenterEvent {

    data class QueryChanged(val query: String) : CatalogPresenterEvent

    data class FavoriteToggled(val itemId: CatalogItemId) : CatalogPresenterEvent

    data object RetryClicked : CatalogPresenterEvent

    data class ItemOpened(val itemId: CatalogItemId) : CatalogPresenterEvent

    data object BackFromDetail : CatalogPresenterEvent

    data object FavoriteSavedMessageShown : CatalogPresenterEvent
}
