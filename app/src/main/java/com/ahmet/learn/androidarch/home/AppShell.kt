package com.ahmet.learn.androidarch.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmet.learn.androidarch.mvi.HandRolledMviCatalog
import com.ahmet.learn.androidarch.udf.OfficialUdfCatalog

/**
 * The shell navigates with plain state: which variant is open is a single
 * rememberSaveable value, and back means setting it to null. No navigation
 * library at this level, deliberately; Variant A brings Navigation 3 INSIDE
 * its own package, so the comparison chapter can contrast library-backed and
 * state-driven navigation instead of hiding the choice in shared scaffolding.
 */
@Composable
fun AppShell() {
    var selectedVariant by rememberSaveable { mutableStateOf<ArchitectureVariant?>(null) }

    val variant = selectedVariant
    if (variant == null) {
        HomeScreen(onVariantSelected = { selectedVariant = it })
    } else {
        BackHandler { selectedVariant = null }
        VariantHost(variant)
    }
}

/**
 * Each variant milestone replaces its placeholder branch with the variant's
 * real entry point; until then the branch states which chapter will fill it.
 */
@Composable
private fun VariantHost(variant: ArchitectureVariant) {
    when (variant) {
        ArchitectureVariant.OfficialUdf -> OfficialUdfCatalog()
        ArchitectureVariant.HandRolledMvi -> HandRolledMviCatalog()
        ArchitectureVariant.PresenterAsComposable -> VariantPlaceholder(variant)
    }
}

@Composable
private fun VariantPlaceholder(variant: ArchitectureVariant) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = variant.title,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = "Arrives in its own pull request.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
