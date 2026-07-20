package com.ahmet.learn.androidarch.mvi

import com.ahmet.learn.androidarch.shared.domain.CatalogEntry
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId

/**
 * ONE immutable value for the whole feature, navigation included: which
 * screen is showing is ordinary state (Variant A delegates the same
 * question to Navigation 3; the comparison chapter weighs that asymmetry).
 * Deliberately NOT shaped like Variant A's UiState; each variant models
 * state in its own idiom so the diff between them stays honest.
 */
data class CatalogMviState(
    val query: String = "",
    val phase: CatalogPhase = CatalogPhase.Loading,
    val favoriteIds: Set<CatalogItemId> = emptySet(),
    val screen: CatalogScreenState = CatalogScreenState.List,
    val favoriteSavedMessage: String? = null,
)

sealed interface CatalogPhase {

    data object Loading : CatalogPhase

    data class Content(val entries: List<CatalogEntry>) : CatalogPhase

    data object Empty : CatalogPhase

    data class Error(val message: String) : CatalogPhase
}

sealed interface CatalogScreenState {

    data object List : CatalogScreenState

    data class Detail(
        val itemId: CatalogItemId,
        val lookup: DetailLookup,
    ) : CatalogScreenState
}

sealed interface DetailLookup {

    data object Loading : DetailLookup

    data class Found(val item: com.ahmet.learn.androidarch.shared.domain.CatalogItem) : DetailLookup

    data object Missing : DetailLookup
}
