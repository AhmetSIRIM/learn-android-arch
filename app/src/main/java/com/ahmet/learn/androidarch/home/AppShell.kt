package com.ahmet.learn.androidarch.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ahmet.learn.androidarch.molecule.MoleculeCatalog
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

@Composable
private fun VariantHost(variant: ArchitectureVariant) {
    when (variant) {
        ArchitectureVariant.OfficialUdf -> OfficialUdfCatalog()
        ArchitectureVariant.HandRolledMvi -> HandRolledMviCatalog()
        ArchitectureVariant.PresenterAsComposable -> MoleculeCatalog()
    }
}
