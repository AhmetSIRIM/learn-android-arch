package com.ahmet.learn.androidarch.home

/**
 * The catalog of chapters. An enum, not a sealed hierarchy or registry
 * pattern: the set of variants is closed by design and each one is a
 * teaching artifact, so the cheapest closed enumeration wins. Titles live
 * here rather than strings.xml because they are chapter names in a teaching
 * repo, not user-facing copy to localize.
 */
enum class ArchitectureVariant(
    val title: String,
    val tagline: String,
) {
    OfficialUdf(
        title = "Variant A: Official UDF",
        tagline = "ViewModel + StateFlow + SavedStateHandle + Navigation 3",
    ),
    HandRolledMvi(
        title = "Variant B: Hand-rolled MVI",
        tagline = "Sealed intents, a pure reducer, a replayable intent log",
    ),
    PresenterAsComposable(
        title = "Variant C: Presenter as composable",
        tagline = "A Molecule-style presenter on top of the Compose runtime",
    ),
}
