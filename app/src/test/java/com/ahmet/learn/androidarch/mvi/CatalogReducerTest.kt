package com.ahmet.learn.androidarch.mvi

import com.ahmet.learn.androidarch.shared.domain.CatalogEntry
import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Pure transition table tests: no coroutines, no time, no doubles. This is
 * the payoff MVI charges its boilerplate for; every state transition in the
 * feature is checkable as plain function application. Compare with Variant
 * A, where the same assertions need a dispatcher swap and virtual time.
 */
class CatalogReducerTest {

    private val guitar = instrument("guitar", "Guitar")
    private val cello = instrument("cello", "Cello")

    private val initial = CatalogMviState()

    @Test
    fun `QueryChanged updates the query and nothing else`() {
        val next = reduce(initial, CatalogIntent.FromUser.QueryChanged("gui"))

        next.query shouldBe "gui"
        next.copy(query = initial.query) shouldBe initial
    }

    @Test
    fun `FavoriteToggled sets the saved message and touches nothing else`() {
        val next = reduce(initial, CatalogIntent.FromUser.FavoriteToggled(guitar.id))

        next.favoriteSavedMessage shouldBe "Favorite saved"
        next.copy(favoriteSavedMessage = null) shouldBe initial
    }

    @Test
    fun `FavoriteSavedMessageShown clears the message`() {
        val shown = initial.copy(favoriteSavedMessage = "Favorite saved")

        reduce(shown, CatalogIntent.FromUser.FavoriteSavedMessageShown)
            .favoriteSavedMessage.shouldBeNull()
    }

    @Test
    fun `search lifecycle drives the phase`() {
        val loading = reduce(initial, CatalogIntent.FromSystem.SearchStarted)
        loading.phase shouldBe CatalogPhase.Loading

        val entries = listOf(CatalogEntry(guitar, isFavorite = false))
        reduce(loading, CatalogIntent.FromSystem.SearchSucceeded(entries)).phase shouldBe
            CatalogPhase.Content(entries)

        reduce(loading, CatalogIntent.FromSystem.SearchSucceeded(emptyList())).phase shouldBe
            CatalogPhase.Empty

        reduce(loading, CatalogIntent.FromSystem.SearchFailed("down")).phase shouldBe
            CatalogPhase.Error("down")
    }

    @Test
    fun `RetryClicked leaves state untouched, the effect layer restarts the search`() {
        val error = initial.copy(phase = CatalogPhase.Error("down"))

        reduce(error, CatalogIntent.FromUser.RetryClicked) shouldBe error
    }

    @Test
    fun `FavoritesChanged replaces the favorite id set`() {
        val next = reduce(initial, CatalogIntent.FromSystem.FavoritesChanged(setOf(guitar.id)))

        next.favoriteIds shouldBe setOf(guitar.id)
    }

    @Test
    fun `ItemOpened pushes a loading detail, DetailLoaded resolves it, back pops`() {
        val opened = reduce(initial, CatalogIntent.FromUser.ItemOpened(guitar.id))
        opened.screen shouldBe CatalogScreenState.Detail(guitar.id, DetailLookup.Loading)

        val loaded = reduce(opened, CatalogIntent.FromSystem.DetailLoaded(guitar))
        loaded.screen shouldBe CatalogScreenState.Detail(guitar.id, DetailLookup.Found(guitar))

        val missing = reduce(opened, CatalogIntent.FromSystem.DetailLoaded(null))
        missing.screen shouldBe CatalogScreenState.Detail(guitar.id, DetailLookup.Missing)

        reduce(loaded, CatalogIntent.FromUser.BackFromDetail).screen shouldBe
            CatalogScreenState.List
    }

    @Test
    fun `a stale DetailLoaded is ignored once the user is back on the list`() {
        reduce(initial, CatalogIntent.FromSystem.DetailLoaded(guitar)) shouldBe initial
    }

    @Test
    fun `a DetailLoaded for another item is ignored`() {
        val opened = reduce(initial, CatalogIntent.FromUser.ItemOpened(guitar.id))

        reduce(opened, CatalogIntent.FromSystem.DetailLoaded(cello)) shouldBe opened
    }

    private fun instrument(id: String, name: String) = CatalogItem(
        id = CatalogItemId(id),
        name = name,
        family = "Test family",
        description = "Test description",
    )
}
