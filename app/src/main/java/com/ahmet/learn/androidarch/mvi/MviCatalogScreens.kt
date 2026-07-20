package com.ahmet.learn.androidarch.mvi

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
 * Variant B's navigation story: no navigation library at all. Which screen
 * shows is a when over state.screen, back is dispatch(BackFromDetail), and
 * the transition is replayable like every other state change because it IS
 * ordinary state. The trade against Variant A's Navigation 3: no
 * predictive-back animations, no saveable back stack for free; process
 * death restores the query but reopens on the list. Both sides of that
 * trade are deliberate and measured in the comparison chapter.
 */
@Composable
fun HandRolledMviCatalog() {
    val viewModel: CatalogMviViewModel = viewModel {
        CatalogMviViewModel(
            savedStateHandle = createSavedStateHandle(),
            searchCatalog = AppGraph.searchCatalogUseCase,
            repository = AppGraph.catalogRepository,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler(enabled = state.screen is CatalogScreenState.Detail) {
        viewModel.dispatch(CatalogIntent.FromUser.BackFromDetail)
    }

    when (val screen = state.screen) {
        CatalogScreenState.List -> MviCatalogListScreen(
            state = state,
            dispatch = viewModel::dispatch,
        )

        is CatalogScreenState.Detail -> MviCatalogDetailScreen(
            screen = screen,
            isFavorite = screen.itemId in state.favoriteIds,
            dispatch = viewModel::dispatch,
        )
    }
}

@Composable
private fun MviCatalogListScreen(
    state: CatalogMviState,
    dispatch: (CatalogIntent.FromUser) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    state.favoriteSavedMessage?.let { message ->
        LaunchedEffect(message) {
            snackbarHostState.showSnackbar(message)
            dispatch(CatalogIntent.FromUser.FavoriteSavedMessageShown)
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
                onValueChange = { dispatch(CatalogIntent.FromUser.QueryChanged(it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                placeholder = { Text("Search instruments") },
                singleLine = true,
            )
            when (val phase = state.phase) {
                CatalogPhase.Loading -> CenteredBox { CircularProgressIndicator() }

                CatalogPhase.Empty -> CenteredBox {
                    Text(
                        text = "No instruments match \"${state.query}\"",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                is CatalogPhase.Error -> CenteredBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = phase.message,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Button(
                            onClick = { dispatch(CatalogIntent.FromUser.RetryClicked) },
                            modifier = Modifier.padding(top = 12.dp),
                        ) {
                            Text("Retry")
                        }
                    }
                }

                is CatalogPhase.Content -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(phase.entries, key = { it.item.id.value }) { entry ->
                        MviCatalogEntryRow(
                            entry = entry,
                            onFavoriteToggle = {
                                dispatch(CatalogIntent.FromUser.FavoriteToggled(entry.item.id))
                            },
                            onSelected = {
                                dispatch(CatalogIntent.FromUser.ItemOpened(entry.item.id))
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
private fun MviCatalogDetailScreen(
    screen: CatalogScreenState.Detail,
    isFavorite: Boolean,
    dispatch: (CatalogIntent.FromUser) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(text = (screen.lookup as? DetailLookup.Found)?.item?.name.orEmpty())
                },
                navigationIcon = {
                    IconButton(onClick = { dispatch(CatalogIntent.FromUser.BackFromDetail) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (screen.lookup is DetailLookup.Found) {
                        IconButton(
                            onClick = { dispatch(CatalogIntent.FromUser.FavoriteToggled(screen.itemId)) },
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
            when (val lookup = screen.lookup) {
                DetailLookup.Loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                DetailLookup.Missing -> Text(
                    text = "This instrument is no longer in the catalog.",
                    modifier = Modifier.align(Alignment.Center),
                    style = MaterialTheme.typography.bodyLarge,
                )

                is DetailLookup.Found -> Column {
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
private fun MviCatalogEntryRow(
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
