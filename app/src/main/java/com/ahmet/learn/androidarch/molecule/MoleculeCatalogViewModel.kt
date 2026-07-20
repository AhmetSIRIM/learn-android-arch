package com.ahmet.learn.androidarch.molecule

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmet.learn.androidarch.shared.domain.CatalogRepository
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * A thin host: the ViewModel contributes only what the presenter cannot
 * know, a lifecycle-correct scope to compose in and the SavedStateHandle
 * bridge for process death. Everything behavioral lives in the presenter;
 * this is the Molecule/Circuit division of labor, where the framework
 * object shrinks to plumbing. Events go through an UNLIMITED channel so
 * trySend never drops (milestone 3's lesson, applied at the front door).
 */
class MoleculeCatalogViewModel(
    private val savedStateHandle: SavedStateHandle,
    searchCatalog: SearchCatalogUseCase,
    repository: CatalogRepository,
) : ViewModel() {

    private val events = Channel<CatalogPresenterEvent>(Channel.UNLIMITED)

    val uiState: StateFlow<CatalogPresenterState> = viewModelScope.launchComposePresenter {
        CatalogPresenter(
            events = events.receiveAsFlow(),
            searchCatalog = searchCatalog,
            repository = repository,
            initialQuery = savedStateHandle[QUERY_SAVED_STATE_KEY] ?: "",
            onQueryChangedForSaving = { savedStateHandle[QUERY_SAVED_STATE_KEY] = it },
        )
    }

    fun onEvent(event: CatalogPresenterEvent) {
        events.trySend(event)
    }

    companion object {
        internal const val QUERY_SAVED_STATE_KEY = "molecule.catalog.query"
    }
}
