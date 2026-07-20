package com.ahmet.learn.androidarch.udf

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.ahmet.learn.androidarch.AppGraph
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import kotlinx.serialization.Serializable

/**
 * Navigation 3 keys: plain serializable values, not routes-as-strings.
 * @Serializable is not decoration; it is what lets rememberNavBackStack
 * write the stack into saved instance state, so navigation itself survives
 * process death. The detail key carries the item ID only: navigation
 * arguments transport identity, the repository owns the data.
 */
@Serializable
internal data object CatalogListKey : NavKey

@Serializable
internal data class CatalogDetailKey(val itemId: String) : NavKey

/**
 * The back stack is literally a list you own: push is add, pop is
 * removeLastOrNull. NavDisplay renders the top entry. The decorator list is
 * the subtle part; the ViewModelStore decorator gives every entry its own
 * ViewModel scope (with SavedStateHandle wiring), so a detail ViewModel
 * dies when its entry pops instead of leaking for the activity's lifetime.
 */
@Composable
fun OfficialUdfCatalog() {
    val backStack = rememberNavBackStack(CatalogListKey)

    NavDisplay(
        backStack = backStack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<CatalogListKey> {
                CatalogRoute(
                    onItemSelected = { itemId -> backStack.add(CatalogDetailKey(itemId.value)) },
                )
            }
            entry<CatalogDetailKey> { key ->
                CatalogDetailRoute(
                    itemId = CatalogItemId(key.itemId),
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        },
    )
}

/**
 * The route layer is the only place that knows both the ViewModel and the
 * screen; the screen stays previewable, the ViewModel stays UI-free.
 */
@Composable
private fun CatalogRoute(onItemSelected: (CatalogItemId) -> Unit) {
    val viewModel: CatalogViewModel = viewModel {
        CatalogViewModel(
            savedStateHandle = createSavedStateHandle(),
            searchCatalog = AppGraph.searchCatalogUseCase,
            repository = AppGraph.catalogRepository,
        )
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // State-based delivery: the message is read from state, shown, then
    // acknowledged back to the ViewModel. If composition dies between
    // toggle and show, the message is still in state when the next
    // composition subscribes; nothing to lose because nothing fired.
    uiState.favoriteSavedMessage?.let { message ->
        LaunchedEffect(message) {
            snackbarHostState.showSnackbar(message)
            viewModel.onFavoriteSavedMessageShown()
        }
    }

    CatalogScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onQueryChange = viewModel::onQueryChange,
        onFavoriteToggle = viewModel::onFavoriteToggle,
        onRetry = viewModel::onRetry,
        onItemSelected = onItemSelected,
    )
}

@Composable
private fun CatalogDetailRoute(
    itemId: CatalogItemId,
    onBack: () -> Unit,
) {
    val viewModel: CatalogDetailViewModel = viewModel {
        CatalogDetailViewModel(
            itemId = itemId,
            repository = AppGraph.catalogRepository,
        )
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CatalogDetailScreen(
        uiState = uiState,
        onFavoriteToggle = viewModel::onFavoriteToggle,
        onBack = onBack,
    )
}
