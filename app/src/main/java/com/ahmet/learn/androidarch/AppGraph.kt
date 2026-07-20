package com.ahmet.learn.androidarch

import com.ahmet.learn.androidarch.shared.data.FakeCatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogRepository
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import kotlin.time.Duration.Companion.milliseconds

/**
 * Hand-wired composition root: the two lines a DI framework would generate.
 * Kept as one object so the wiring is readable in ten seconds; a real app
 * earns Hilt when this file stops fitting in one screen.
 *
 * ONE repository instance serves all three variants on purpose: favorites
 * toggled inside Variant A are visible in Variants B and C, which makes
 * switching variants a live demonstration that the architecture changed
 * while the data did not.
 */
object AppGraph {

    val catalogRepository: CatalogRepository = FakeCatalogRepository().apply {
        // Latency makes Loading visible to humans; the poison query makes
        // the error-and-retry choreography reachable by typing one word.
        searchDelay = 800.milliseconds
        poisonQuery = "fail"
    }

    val searchCatalogUseCase: SearchCatalogUseCase = SearchCatalogUseCase(catalogRepository)
}
