package com.ahmet.learn.androidarch.molecule

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ahmet.learn.androidarch.AppGraph
import com.ahmet.learn.androidarch.shared.domain.CatalogEntry

/**
 * Two compositions, one runtime: the PRESENTER composition runs headless
 * inside viewModelScope emitting values, and THIS one renders those values
 * as widgets. The UI is a plain projection, interchangeable with Variant
 * B's screens except for the event names; the architecture lives entirely
 * on the other side of the StateFlow.
 */
@Composable
fun MoleculeCatalog() {
    val viewModel: MoleculeCatalogViewModel = viewModel {
        MoleculeCatalogViewModel(
            savedStateHandle = createSavedStateHandle(),
            searchCatalog = AppGraph.searchCatalogUseCase,
            repository = AppGraph.catalogRepository,
        )
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = state.detail != null) {
        viewModel.onEvent(CatalogPresenterEvent.BackFromDetail)
    }

    when (val detail = state.detail) {
        null -> MoleculeCatalogListScreen(
            state = state,
            onEvent = viewModel::onEvent,
        )

        else -> MoleculeCatalogDetailScreen(
            detail = detail,
            isFavorite = detail.itemId in state.favoriteIds,
            onEvent = viewModel::onEvent,
        )
    }
}

@Composable
private fun MoleculeCatalogListScreen(
    state: CatalogPresenterState,
    onEvent: (CatalogPresenterEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    state.favoriteSavedMessage?.let { message ->
        LaunchedEffect(message) {
            snackbarHostState.showSnackbar(message)
            onEvent(CatalogPresenterEvent.FavoriteSavedMessageShown)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { onEvent(CatalogPresenterEvent.QueryChanged(it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                placeholder = { Text("Search instruments") },
                singleLine = true,
            )
            when (val phase = state.phase) {
                CatalogResultsPhase.Loading -> CenteredBox { CircularProgressIndicator() }

                CatalogResultsPhase.Empty -> CenteredBox {
                    Text(
                        text = "No instruments match \"${state.query}\"",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                is CatalogResultsPhase.Error -> CenteredBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = phase.message,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Button(
                            onClick = { onEvent(CatalogPresenterEvent.RetryClicked) },
                            modifier = Modifier.padding(top = 12.dp),
                        ) {
                            Text("Retry")
                        }
                    }
                }

                is CatalogResultsPhase.Content -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(phase.entries, key = { it.item.id.value }) { entry ->
                        MoleculeCatalogEntryRow(
                            entry = entry,
                            onFavoriteToggle = {
                                onEvent(CatalogPresenterEvent.FavoriteToggled(entry.item.id))
                            },
                            onSelected = {
                                onEvent(CatalogPresenterEvent.ItemOpened(entry.item.id))
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoleculeCatalogDetailScreen(
    detail: DetailPresentation,
    isFavorite: Boolean,
    onEvent: (CatalogPresenterEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(text = (detail.lookup as? DetailPresentation.Lookup.Found)?.item?.name.orEmpty())
                },
                navigationIcon = {
                    IconButton(onClick = { onEvent(CatalogPresenterEvent.BackFromDetail) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (detail.lookup is DetailPresentation.Lookup.Found) {
                        IconButton(
                            onClick = { onEvent(CatalogPresenterEvent.FavoriteToggled(detail.itemId)) },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = if (isFavorite) {
                                    "Remove from favorites"
                                } else {
                                    "Add to favorites"
                                },
                                tint = if (isFavorite) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
        ) {
            when (val lookup = detail.lookup) {
                DetailPresentation.Lookup.Loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                DetailPresentation.Lookup.Missing -> Text(
                    text = "This instrument is no longer in the catalog.",
                    modifier = Modifier.align(Alignment.Center),
                    style = MaterialTheme.typography.bodyLarge,
                )

                is DetailPresentation.Lookup.Found -> Column {
                    Text(
                        text = lookup.item.family,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = lookup.item.description,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MoleculeCatalogEntryRow(
    entry: CatalogEntry,
    onFavoriteToggle: () -> Unit,
    onSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onSelected)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.item.name,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = entry.item.family,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onFavoriteToggle) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = if (entry.isFavorite) "Remove from favorites" else "Add to favorites",
                tint = if (entry.isFavorite) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            )
        }
    }
}

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
