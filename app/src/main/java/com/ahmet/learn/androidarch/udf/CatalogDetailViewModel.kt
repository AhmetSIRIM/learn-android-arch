package com.ahmet.learn.androidarch.udf

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmet.learn.androidarch.shared.domain.CatalogEntry
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.CatalogRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CatalogDetailUiState {

    data object Loading : CatalogDetailUiState

    data class Content(val entry: CatalogEntry) : CatalogDetailUiState

    data object NotFound : CatalogDetailUiState
}

/**
 * Re-fetches the item by id instead of taking it as a parameter: navigation
 * arguments carry IDENTITY, the source of truth carries DATA. The favorite
 * flag joins the live favorites flow, so a toggle made on the list screen
 * is visible here without any refresh choreography.
 */
class CatalogDetailViewModel(
    private val itemId: CatalogItemId,
    private val repository: CatalogRepository,
) : ViewModel() {

    val uiState: StateFlow<CatalogDetailUiState> =
        combine(
            flow { emit(repository.getCatalogItem(itemId)) },
            repository.observeFavoriteIds(),
        ) { item, favoriteIds ->
            if (item == null) {
                CatalogDetailUiState.NotFound
            } else {
                CatalogDetailUiState.Content(
                    entry = CatalogEntry(item = item, isFavorite = item.id in favoriteIds),
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = CatalogDetailUiState.Loading,
        )

    fun onFavoriteToggle() {
        viewModelScope.launch { repository.toggleFavorite(itemId) }
    }
}
