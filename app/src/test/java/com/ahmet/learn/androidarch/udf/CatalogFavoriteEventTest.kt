package com.ahmet.learn.androidarch.udf

import com.ahmet.learn.androidarch.shared.data.FakeCatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import com.ahmet.learn.androidarch.testing.MainDispatcherExtension
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

/**
 * The empirical half of the events-versus-state chapter: one test that
 * DEMONSTRATES the documented antipattern losing an event, one control test
 * showing the happy path that makes the antipattern look safe in demos and
 * code review.
 *
 * The gap between those two tests is the entire argument for state-based
 * one-off "events": the happy path hides a delivery contract that only
 * holds while a collector happens to be attached.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class CatalogFavoriteEventTest {

    private val guitar = CatalogItem(
        id = CatalogItemId("guitar"),
        name = "Guitar",
        family = "Strings",
        description = "Six strings, fretted neck; plucked or strummed.",
    )

    private val repository = FakeCatalogRepository(catalog = listOf(guitar))

    private fun buildViewModel() = CatalogViewModel(
        savedStateHandle = androidx.lifecycle.SavedStateHandle(),
        searchCatalog = SearchCatalogUseCase(repository),
        repository = repository,
    )

    @Test
    fun `an event fired while no collector is active is dropped forever`() = runTest {
        val viewModel = buildViewModel()
        // No collector attached: exactly the window during a configuration
        // change, after the old UI stopped collecting and before the new
        // one subscribes.
        viewModel.onFavoriteToggle(guitar.id)
        advanceTimeBy(1)

        val received = mutableListOf<CatalogEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { received.add(it) }
        }
        advanceTimeBy(1)

        // The late collector never sees the event; the user never sees the
        // snackbar. Nothing crashed, nothing logged: silent loss.
        received.shouldBeEmpty()
    }

    @Test
    fun `with an active collector the event arrives`() = runTest {
        val viewModel = buildViewModel()
        val received = mutableListOf<CatalogEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { received.add(it) }
        }

        viewModel.onFavoriteToggle(guitar.id)
        advanceTimeBy(1)

        received shouldBe listOf(CatalogEvent.FavoriteSaved)
    }
}
