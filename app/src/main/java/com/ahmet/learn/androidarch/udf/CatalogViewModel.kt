package com.ahmet.learn.androidarch.udf

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.CatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogUnavailableException
import com.ahmet.learn.androidarch.shared.domain.ExponentialBackoff
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Variant A: the state holder exactly as the official architecture guide
 * prescribes. Immutable UiState out through one StateFlow, plain method
 * calls in, business-logic state here, UI-only state (scroll position) in a
 * plain state holder by the screen.
 *
 * The query lives in [SavedStateHandle], not in a plain StateFlow, because
 * it must survive process death, not just config change (checklist item 8).
 * Gotcha worth knowing: the handle's contents are captured into the saved
 * instance state Bundle during onStop (onSaveInstanceState). Anything
 * written AFTER the activity is stopped, for example from a background
 * callback while the app is in the background, is lost if the process is
 * then killed; SavedStateHandle is a snapshot at stop time, not a database.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CatalogViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val searchCatalog: SearchCatalogUseCase,
    private val repository: CatalogRepository,
    private val backoff: ExponentialBackoff = DefaultBackoff,
) : ViewModel() {

    private val query: StateFlow<String> =
        savedStateHandle.getStateFlow(QUERY_SAVED_STATE_KEY, "")

    /**
     * A counter, not a boolean: every retry press must be a NEW value or
     * conflation would swallow presses that arrive while a search is
     * already in flight.
     */
    private val retryTrigger = MutableStateFlow(0)

    /**
     * The former Channel event, reduced to state. Held here (not in
     * SavedStateHandle): a snackbar that dies with the process is
     * acceptable loss, a snackbar that dies with a rotation was the bug.
     */
    private val favoriteSavedMessage = MutableStateFlow<String?>(null)

    /**
     * Two combines with different jobs: the inner one restarts the search
     * pipeline only on debounced-query or retry changes; the outer one
     * stitches the LIVE query back in so the text field never lags a
     * keystroke behind while results stay debounced.
     */
    val uiState: StateFlow<CatalogUiState> =
        combine(query.debounce(SearchDebounce), retryTrigger) { debouncedQuery, _ -> debouncedQuery }
            .flatMapLatest { debouncedQuery -> resultsFor(debouncedQuery) }
            .let { results ->
                combine(results, query, favoriteSavedMessage) { resultsValue, liveQuery, message ->
                    CatalogUiState(
                        query = liveQuery,
                        results = resultsValue,
                        favoriteSavedMessage = message,
                    )
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
                initialValue = CatalogUiState(query = query.value, results = CatalogResults.Loading),
            )

    fun onQueryChange(newQuery: String) {
        savedStateHandle[QUERY_SAVED_STATE_KEY] = newQuery
    }

    fun onFavoriteToggle(id: CatalogItemId) {
        // Fire and forget into the repository; the merged result comes back
        // through the use case flow, so state has exactly one door in.
        viewModelScope.launch {
            repository.toggleFavorite(id)
            favoriteSavedMessage.value = "Favorite saved"
        }
    }

    /**
     * The UI's half of the contract: it reports the message as shown and
     * only then does the state let go of it. Without this acknowledgement
     * the snackbar would re-show on every recomposition; with it, delivery
     * is exactly once per toggle.
     */
    fun onFavoriteSavedMessageShown() {
        favoriteSavedMessage.value = null
    }

    fun onRetry() {
        retryTrigger.update { it + 1 }
    }

    /**
     * Retry policy: automatic exponential backoff while the search keeps
     * failing, then a terminal Error the user can retry manually. retryWhen
     * resubscribes the upstream flow, which re-executes the repository
     * call; onStart sits AFTER retryWhen on purpose so Loading is emitted
     * once per search cycle, not once per silent retry attempt.
     */
    private fun resultsFor(query: String): Flow<CatalogResults> =
        searchCatalog(query)
            .map<_, CatalogResults> { entries ->
                if (entries.isEmpty()) CatalogResults.Empty else CatalogResults.Content(entries)
            }
            .retryWhen { cause, attempt ->
                if (cause !is CatalogUnavailableException) return@retryWhen false
                val backoffDelay = backoff.delayBeforeRetry(retryNumber = attempt.toInt() + 1)
                    ?: return@retryWhen false
                delay(backoffDelay)
                true
            }
            .catch { cause ->
                if (cause !is CatalogUnavailableException) throw cause
                emit(CatalogResults.Error(message = cause.message ?: "Catalog unavailable"))
            }
            .onStart { emit(CatalogResults.Loading) }

    companion object {
        internal const val QUERY_SAVED_STATE_KEY = "catalog.query"
        internal val SearchDebounce = 300.milliseconds
        internal val DefaultBackoff = ExponentialBackoff(
            baseDelay = 500.milliseconds,
            factor = 2.0,
            maxRetries = 2,
        )
    }
}
