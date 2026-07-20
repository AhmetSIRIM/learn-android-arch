package com.ahmet.learn.androidarch.mvi

/**
 * The entire state machine as one PURE function: no clock, no coroutines,
 * no I/O, which is what makes the intent log replayable (fold the log over
 * this function and you rebuild any historical state). Effect-only intents
 * (RetryClicked) pass state through untouched; their consequences come back
 * later as FromSystem intents. Guards on DetailLoaded exist because effects
 * finish out of order in real life; a reducer that trusts arrival order is
 * a reducer with race conditions.
 */
fun reduce(state: CatalogMviState, intent: CatalogIntent): CatalogMviState = when (intent) {
    is CatalogIntent.FromUser.QueryChanged ->
        state.copy(query = intent.query)

    is CatalogIntent.FromUser.FavoriteToggled ->
        state.copy(favoriteSavedMessage = "Favorite saved")

    CatalogIntent.FromUser.FavoriteSavedMessageShown ->
        state.copy(favoriteSavedMessage = null)

    CatalogIntent.FromUser.RetryClicked ->
        state

    is CatalogIntent.FromUser.ItemOpened ->
        state.copy(screen = CatalogScreenState.Detail(intent.itemId, DetailLookup.Loading))

    CatalogIntent.FromUser.BackFromDetail ->
        state.copy(screen = CatalogScreenState.List)

    CatalogIntent.FromSystem.SearchStarted ->
        state.copy(phase = CatalogPhase.Loading)

    is CatalogIntent.FromSystem.SearchSucceeded ->
        state.copy(
            phase = if (intent.entries.isEmpty()) {
                CatalogPhase.Empty
            } else {
                CatalogPhase.Content(intent.entries)
            },
        )

    is CatalogIntent.FromSystem.SearchFailed ->
        state.copy(phase = CatalogPhase.Error(intent.message))

    is CatalogIntent.FromSystem.FavoritesChanged ->
        state.copy(favoriteIds = intent.favoriteIds)

    is CatalogIntent.FromSystem.DetailLoaded -> {
        val screen = state.screen
        when {
            screen !is CatalogScreenState.Detail -> state
            intent.item == null -> state.copy(screen = screen.copy(lookup = DetailLookup.Missing))
            intent.item.id != screen.itemId -> state
            else -> state.copy(screen = screen.copy(lookup = DetailLookup.Found(intent.item)))
        }
    }
}
