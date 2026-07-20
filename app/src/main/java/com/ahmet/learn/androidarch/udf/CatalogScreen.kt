package com.ahmet.learn.androidarch.udf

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
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmet.learn.androidarch.shared.domain.CatalogEntry
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId

/**
 * Stateless by design: everything on screen is a projection of
 * [CatalogUiState], every user gesture leaves through a lambda. The screen
 * can be previewed and reasoned about without a ViewModel, which is the
 * whole point of hoisting state.
 */
@Composable
fun CatalogScreen(
    uiState: CatalogUiState,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onFavoriteToggle: (CatalogItemId) -> Unit,
    onRetry: () -> Unit,
    onItemSelected: (CatalogItemId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberCatalogListState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (listState.isScrollToTopVisible) {
                FloatingActionButton(onClick = listState::scrollToTop) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Scroll to top")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                placeholder = { Text("Search instruments") },
                singleLine = true,
            )
            when (val results = uiState.results) {
                CatalogResults.Loading -> CenteredBox { CircularProgressIndicator() }

                CatalogResults.Empty -> CenteredBox {
                    Text(
                        text = "No instruments match \"${uiState.query}\"",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                is CatalogResults.Error -> CenteredBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = results.message,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.padding(top = 12.dp),
                        ) {
                            Text("Retry")
                        }
                    }
                }

                is CatalogResults.Content -> LazyColumn(
                    state = listState.lazyListState,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(results.entries, key = { it.item.id.value }) { entry ->
                        CatalogEntryRow(
                            entry = entry,
                            onFavoriteToggle = { onFavoriteToggle(entry.item.id) },
                            onSelected = { onItemSelected(entry.item.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogEntryRow(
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
