package com.ahmet.learn.androidarch.mvi

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmet.learn.androidarch.shared.domain.CatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogUnavailableException
import com.ahmet.learn.androidarch.shared.domain.ExponentialBackoff
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * The hand-rolled store. Every mutation of state, without exception, is
 * `reduce(current, intent)` inside [onIntent]; the rest of this class only
 * decides WHICH intents happen WHEN. That single funnel is what the intent
 * log records, so the log is complete by construction, not by discipline.
 *
 * Structural contrast with Variant A: the pipelines here run eagerly from
 * init and state is a plain hot StateFlow, versus A's cold
 * stateIn(WhileSubscribed) chain that stops when the UI leaves. Eager is
 * simpler to reason about and to test (read state.value, no collector
 * choreography); demand-driven is cheaper when the screen is backgrounded.
 * Neither is free; the comparison chapter weighs them.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CatalogMviViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val searchCatalog: SearchCatalogUseCase,
    private val repository: CatalogRepository,
    private val backoff: ExponentialBackoff = DefaultBackoff,
) : ViewModel() {

    private val _state = MutableStateFlow(
        CatalogMviState(query = savedStateHandle[QUERY_SAVED_STATE_KEY] ?: ""),
    )
    val state: StateFlow<CatalogMviState> = _state.asStateFlow()

    /**
     * The replay contract: fold this log with reduce() from THIS session's
     * initial state and you get state.value back exactly. A time-travel
     * debugger is a for-loop away; that is the property the tests pin.
     */
    private val _intentLog = MutableStateFlow<List<CatalogIntent>>(emptyList())
    val intentLog: StateFlow<List<CatalogIntent>> = _intentLog.asStateFlow()

    private val retryTrigger = MutableStateFlow(0)

    init {
        combine(
            savedStateHandle.getStateFlow(QUERY_SAVED_STATE_KEY, "").debounce(SearchDebounce),
            retryTrigger,
        ) { debouncedQuery, _ -> debouncedQuery }
            .flatMapLatest { debouncedQuery -> searchIntents(debouncedQuery) }
            .onEach(::onIntent)
            .launchIn(viewModelScope)

        repository.observeFavoriteIds()
            .map { favoriteIds -> CatalogIntent.FromSystem.FavoritesChanged(favoriteIds) }
            .onEach(::onIntent)
            .launchIn(viewModelScope)
    }

    /** The UI's only door, restricted to FromUser at the type level. */
    fun dispatch(intent: CatalogIntent.FromUser) {
        onIntent(intent)
        runEffect(intent)
    }

    private fun onIntent(intent: CatalogIntent) {
        _intentLog.update { it + intent }
        _state.update { current -> reduce(current, intent) }
    }

    /**
     * Effects live OUTSIDE the reducer: they read the world, launch work,
     * and eventually feed FromSystem intents back through [onIntent]. The
     * reducer never sees a suspend function; that is the boundary that
     * keeps it a pure transition table.
     */
    private fun runEffect(intent: CatalogIntent.FromUser) {
        when (intent) {
            is CatalogIntent.FromUser.QueryChanged ->
                savedStateHandle[QUERY_SAVED_STATE_KEY] = intent.query

            is CatalogIntent.FromUser.FavoriteToggled ->
                viewModelScope.launch { repository.toggleFavorite(intent.itemId) }

            CatalogIntent.FromUser.RetryClicked ->
                retryTrigger.update { it + 1 }

            is CatalogIntent.FromUser.ItemOpened ->
                viewModelScope.launch {
                    onIntent(
                        CatalogIntent.FromSystem.DetailLoaded(
                            item = repository.getCatalogItem(intent.itemId),
                        ),
                    )
                }

            CatalogIntent.FromUser.BackFromDetail,
            CatalogIntent.FromUser.FavoriteSavedMessageShown,
            -> Unit
        }
    }

    private fun searchIntents(query: String): Flow<CatalogIntent.FromSystem> =
        searchCatalog(query)
            .map<_, CatalogIntent.FromSystem> { entries ->
                CatalogIntent.FromSystem.SearchSucceeded(entries)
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
                emit(CatalogIntent.FromSystem.SearchFailed(cause.message ?: "Catalog unavailable"))
            }
            .onStart { emit(CatalogIntent.FromSystem.SearchStarted) }

    companion object {
        internal const val QUERY_SAVED_STATE_KEY = "mvi.catalog.query"
        internal val SearchDebounce = 300.milliseconds
        internal val DefaultBackoff = ExponentialBackoff(
            baseDelay = 500.milliseconds,
            factor = 2.0,
            maxRetries = 2,
        )
    }
}
