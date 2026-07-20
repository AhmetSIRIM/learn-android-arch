package com.ahmet.learn.androidarch.udf

import com.ahmet.learn.androidarch.shared.domain.CatalogEntry

/**
 * One immutable value renders the whole screen. The query sits NEXT TO the
 * results rather than inside the sealed hierarchy because it outlives every
 * result phase: clearing the text field must not be possible only in
 * Content, and modeling that inside each sealed case would duplicate the
 * field four times.
 */
data class CatalogUiState(
    val query: String,
    val results: CatalogResults,
    /**
     * The one-off "event" reduced to state, per the official events
     * guidance: a value that waits until the UI confirms it was shown
     * (onFavoriteSavedMessageShown), instead of a signal that fires and is
     * lost if nobody is listening. Delivery becomes a property of the
     * state, testable on the JVM.
     */
    val favoriteSavedMessage: String? = null,
)

sealed interface CatalogResults {

    data object Loading : CatalogResults

    data class Content(val entries: List<CatalogEntry>) : CatalogResults

    data object Empty : CatalogResults

    data class Error(val message: String) : CatalogResults
}
