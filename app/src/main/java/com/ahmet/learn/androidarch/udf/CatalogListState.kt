package com.ahmet.learn.androidarch.udf

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The other half of the state holder taxonomy: UI-only state in a PLAIN
 * class, not the ViewModel. Whether a scroll-to-top button shows is pure
 * presentation (derived from scroll position, gone forever on process death
 * with nothing lost), so promoting it into the ViewModel would only couple
 * business state to a LazyListState it has no reason to know.
 *
 * derivedStateOf matters here: firstVisibleItemIndex changes on every
 * scrolled pixel's frame, but this value only flips at the 0/1 boundary, so
 * subscribers recompose twice per direction change instead of per frame.
 */
@Stable
class CatalogListState(
    val lazyListState: LazyListState,
    private val coroutineScope: CoroutineScope,
) {
    val isScrollToTopVisible: Boolean by derivedStateOf {
        lazyListState.firstVisibleItemIndex > 0
    }

    fun scrollToTop() {
        coroutineScope.launch { lazyListState.animateScrollToItem(index = 0) }
    }
}

@Composable
fun rememberCatalogListState(): CatalogListState {
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    return remember(lazyListState, coroutineScope) {
        CatalogListState(lazyListState, coroutineScope)
    }
}
