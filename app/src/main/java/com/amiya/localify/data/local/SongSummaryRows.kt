package com.amiya.localify.data.local

/**
 * Projection rows for the artist/album index queries.
 *
 * These are not entities: they exist only as the return type of a GROUP BY query,
 * with field names matching the SQL aliases.
 */
data class ArtistSummaryRow(
    val name: String,
    val songCount: Int,
    val albumCount: Int,
    val artworkUri: String?
)

data class AlbumSummaryRow(
    val name: String,
    val artist: String,
    val songCount: Int,
    val artworkUri: String?
)
