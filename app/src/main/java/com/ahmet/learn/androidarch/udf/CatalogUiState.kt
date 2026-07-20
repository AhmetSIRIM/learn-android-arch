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
)

sealed interface CatalogResults {

    data object Loading : CatalogResults

    data class Content(val entries: List<CatalogEntry>) : CatalogResults

    data object Empty : CatalogResults

    data class Error(val message: String) : CatalogResults
}
