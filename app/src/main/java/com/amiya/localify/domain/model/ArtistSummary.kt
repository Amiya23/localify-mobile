package com.amiya.localify.domain.model

/**
 * One row in the artist index. The library has no artist table: artists are
 * derived by grouping the songs table on the artist name.
 */
data class ArtistSummary(
    val name: String,
    val songCount: Int,
    val albumCount: Int,
    val artworkUri: String?
)
