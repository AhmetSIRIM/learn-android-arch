package com.ahmet.learn.androidarch.shared.domain

@JvmInline
value class CatalogItemId(val value: String)

data class CatalogItem(
    val id: CatalogItemId,
    val name: String,
    val family: String,
    val description: String,
)

/**
 * A catalog item paired with its favorite flag, the unit every variant
 * renders. Kept separate from [CatalogItem] because favoriteness is not a
 * property of the item; it is the join of two independent sources (the
 * search results and the favorites set), and modeling it as a wrapper keeps
 * the item itself immutable and source-agnostic.
 */
data class CatalogEntry(
    val item: CatalogItem,
    val isFavorite: Boolean,
)
