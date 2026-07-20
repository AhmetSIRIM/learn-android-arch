package com.ahmet.learn.androidarch.udf

/**
 * ANTIPATTERN, kept deliberately for this chapter: a one-off event type
 * emitted from the ViewModel. The official guidance is to reduce such
 * "events" into UiState instead; the next commit does exactly that, and the
 * tests show why.
 */
sealed interface CatalogEvent {

    data object FavoriteSaved : CatalogEvent
}
