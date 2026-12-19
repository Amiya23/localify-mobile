package com.amiya.localify.domain.model

/**
 * MediaStore and tag extractors use several spellings for "the file had no tag".
 * Android itself emits the literal `<unknown>`; this app's own fallbacks use the
 * readable "Unknown Artist" / "Unknown Album". Both must be treated as absent,
 * otherwise a library full of untagged voice notes grows an `<unknown>` artist page.
 */
object MusicPlaceholders {

    private val unknownArtists = setOf("unknown artist", "<unknown>", "unknown")
    private val unknownAlbums = setOf("unknown album", "<unknown>", "unknown")

    fun isUnknownArtist(value: String?): Boolean =
        value.isNullOrBlank() || value.lowercase() in unknownArtists

    fun isUnknownAlbum(value: String?): Boolean =
        value.isNullOrBlank() || value.lowercase() in unknownAlbums
}
