package com.ahmet.learn.androidarch.molecule

import androidx.lifecycle.SavedStateHandle
import com.ahmet.learn.androidarch.shared.data.FakeCatalogRepository
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import com.ahmet.learn.androidarch.shared.domain.SearchCatalogUseCase
import com.ahmet.learn.androidarch.testing.MainDispatcherExtension
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import androidx.lifecycle.viewModelScope

/**
 * The host seam only: the presenter's behavior is covered by
 * CatalogPresenterTest; these tests pin what the ViewModel adds, namely
 * launching the composition into viewModelScope and threading the query
 * through SavedStateHandle for process death (checklist item 8 at the
 * variant's real seam).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class MoleculeCatalogViewModelTest {

    private val guitar = instrument("guitar", "Guitar")
    private val ukulele = instrument("ukulele", "Ukulele")

    private val repository = FakeCatalogRepository(catalog = listOf(ukulele, guitar))

    private val builtViewModels = mutableListOf<MoleculeCatalogViewModel>()

    private fun buildViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ) = MoleculeCatalogViewModel(
        savedStateHandle = savedStateHandle,
        searchCatalog = SearchCatalogUseCase(repository),
        repository = repository,
    ).also { builtViewModels += it }

    /**
     * Nothing calls onCleared in a unit test, so each presenter would leak
     * its viewModelScope AND its global snapshot write observer past the
     * test. The leaked observer then launches into a Main dispatcher that
     * the extension has already reset, throws, and kills whichever
     * coroutine of a LATER test happened to perform the snapshot write.
     * Cross-test poisoning through Snapshot's global observer list is the
     * sharpest edge of hosting a composition in a ViewModel; this cleanup
     * is the price.
     */
    @AfterEach
    fun clearViewModels() {
        builtViewModels.forEach { it.viewModelScope.cancel() }
    }

    @Test
    fun `the presenter runs inside viewModelScope and loads the catalog`() = runTest {
        val viewModel = buildViewModel()

        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val content = viewModel.uiState.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(guitar, ukulele)
    }

    @Test
    fun `the query is restored after recreation`() = runTest {
        val firstHandle = SavedStateHandle()
        val firstViewModel = buildViewModel(firstHandle)
        firstViewModel.onEvent(CatalogPresenterEvent.QueryChanged("gui"))
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        val restoredHandle = SavedStateHandle(
            mapOf(
                MoleculeCatalogViewModel.QUERY_SAVED_STATE_KEY to
                    firstHandle.get<String>(MoleculeCatalogViewModel.QUERY_SAVED_STATE_KEY),
            ),
        )
        val recreatedViewModel = buildViewModel(restoredHandle)
        advanceTimeBy(DEBOUNCE_AND_A_TICK)

        recreatedViewModel.uiState.value.query shouldBe "gui"
        val content = recreatedViewModel.uiState.value.phase.shouldBeInstanceOf<CatalogResultsPhase.Content>()
        content.entries.map { it.item } shouldBe listOf(guitar)
    }

    private fun instrument(id: String, name: String) = CatalogItem(
        id = CatalogItemId(id),
        name = name,
        family = "Test family",
        description = "Test description",
    )

    private companion object {
        const val DEBOUNCE_AND_A_TICK = 301L
    }
}
