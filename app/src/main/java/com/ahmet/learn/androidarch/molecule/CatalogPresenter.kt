package com.ahmet.learn.androidarch.molecule

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.CatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogUnavailableException
import com.ahmet.learn.androidarch.shared.domain.ExponentialBackoff
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlin.time.Duration.Companion.milliseconds

/**
 * The presenter IS a composable function: ordinary Compose idioms
 * (remember, LaunchedEffect, snapshotFlow, collectAsState) doing the job
 * that Variant A did with flow operators and Variant B with a reducer
 * loop. Three things to notice:
 *
 * - State lives in snapshot state, so "reduce" is plain assignment and the
 *   runtime tracks who must recompute. There is no pipeline to wire and no
 *   intent funnel; the trade is that mutations are scattered assignments
 *   again, exactly what MVI centralized.
 * - snapshotFlow bridges FROM snapshot state INTO flow-land where time
 *   operators (debounce) live; collectAsState bridges the other way. The
 *   two directions meeting in one function is the whole interop story.
 * - The conditional detail block is the runtime flexing: remember(id) and
 *   LaunchedEffect(id) exist only while an item is open, keyed by the id;
 *   closing the detail literally removes that state from the composition,
 *   a lifecycle Variants A and B had to encode by hand.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@Composable
fun CatalogPresenter(
    events: Flow<CatalogPresenterEvent>,
    searchCatalog: SearchCatalogUseCase,
    repository: CatalogRepository,
    initialQuery: String = "",
    onQueryChangedForSaving: (String) -> Unit = {},
    backoff: ExponentialBackoff = DefaultCatalogBackoff,
): CatalogPresenterState {
    var query by remember { mutableStateOf(initialQuery) }
    var retryCount by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf<CatalogResultsPhase>(CatalogResultsPhase.Loading) }
    var openedItemId by remember { mutableStateOf<CatalogItemId?>(null) }
    var favoriteSavedMessage by remember { mutableStateOf<String?>(null) }

    val favoriteIds by repository.observeFavoriteIds().collectAsState(initial = emptySet())

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is CatalogPresenterEvent.QueryChanged -> {
                    query = event.query
                    onQueryChangedForSaving(event.query)
                }

                is CatalogPresenterEvent.FavoriteToggled -> {
                    repository.toggleFavorite(event.itemId)
                    favoriteSavedMessage = "Favorite saved"
                }

                CatalogPresenterEvent.RetryClicked -> retryCount++

                is CatalogPresenterEvent.ItemOpened -> openedItemId = event.itemId

                CatalogPresenterEvent.BackFromDetail -> openedItemId = null

                CatalogPresenterEvent.FavoriteSavedMessageShown -> favoriteSavedMessage = null
            }
        }
    }

    LaunchedEffect(Unit) {
        combine(
            snapshotFlow { query }.debounce(CatalogSearchDebounce),
            snapshotFlow { retryCount },
        ) { debouncedQuery, _ -> debouncedQuery }
            .flatMapLatest { debouncedQuery ->
                searchCatalog(debouncedQuery)
                    .map<_, CatalogResultsPhase> { entries ->
                        if (entries.isEmpty()) {
                            CatalogResultsPhase.Empty
                        } else {
                            CatalogResultsPhase.Content(entries)
                        }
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
                        emit(CatalogResultsPhase.Error(cause.message ?: "Catalog unavailable"))
                    }
                    .onStart { emit(CatalogResultsPhase.Loading) }
            }
            .collect { phase = it }
    }

    val detail = openedItemId?.let { itemId ->
        var lookup by remember(itemId) {
            mutableStateOf<DetailPresentation.Lookup>(DetailPresentation.Lookup.Loading)
        }
        LaunchedEffect(itemId) {
            lookup = repository.getCatalogItem(itemId)
                ?.let { DetailPresentation.Lookup.Found(it) }
                ?: DetailPresentation.Lookup.Missing
        }
        DetailPresentation(itemId = itemId, lookup = lookup)
    }

    return CatalogPresenterState(
        query = query,
        phase = phase,
        favoriteIds = favoriteIds,
        detail = detail,
        favoriteSavedMessage = favoriteSavedMessage,
    )
}

internal val CatalogSearchDebounce = 300.milliseconds

internal val DefaultCatalogBackoff = ExponentialBackoff(
    baseDelay = 500.milliseconds,
    factor = 2.0,
    maxRetries = 2,
)
