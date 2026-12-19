package com.amiya.localify.importer

/**
 * Builds an M3U playlist file from library songs.
 *
 * Kept free of Android types so the format can be unit-tested: the caller only supplies
 * what a song knows about itself, and gets back the exact text to write.
 *
 * Why M3U and not a database dump: it is the one format every other player reads, and it
 * survives the app being uninstalled. It stores the order and the file references, not the
 * audio, so the export stays small even for a 250-song playlist.
 */
object PlaylistExport {

    /** What the exporter needs from a song. A projection of the domain model. */
    data class Entry(
        val title: String,
        val artist: String,
        val durationMs: Long,
        /** Stored playback URI; a content URI or a filesystem path. */
        val localUri: String
    )

    /** Extension and MIME type used by the SAF create-document dialog. */
    const val EXTENSION = "m3u"
    const val MIME_TYPE = "audio/x-mpegurl"

    /**
     * Render [entries] as an extended M3U.
     *
     * Blank lines and lines starting with `#` are comments in M3U, so a title or path
     * containing a newline would corrupt the file. Newlines are therefore flattened to a
     * space rather than written through.
     */
    fun buildM3u(entries: List<Entry>): String = buildString {
        append("#EXTM3U\n")
        for (entry in entries) {
            append("#EXTINF:")
            // Seconds, integer, as every M3U reader expects.
            append((entry.durationMs / 1000L).coerceAtLeast(0L))
            append(',')
            append(singleLine(entry.artist))
            // "artist - title" is the convention; a missing artist must not leave a
            // dangling " - " in the middle of the line.
            if (entry.artist.isNotBlank() && entry.title.isNotBlank()) append(" - ")
            append(singleLine(entry.title))
            append('\n')
            append(singleLine(locationOf(entry.localUri)))
            append('\n')
        }
    }

    /**
     * A path a desktop player can use, or the URI unchanged when no path can be derived.
     *
     * Songs imported from a folder are stored as percent-encoded SAF document URIs
     * (`content://…/document/primary%3AMusic%2Fx.mp3`), and MediaStore songs as media
     * URIs. Both describe a file under shared storage, so the path can be reconstructed;
     * anything else is written verbatim rather than guessed at.
     */
    fun locationOf(localUri: String): String {
        val trimmed = localUri.trim()
        if (trimmed.isEmpty()) return ""
        if (!trimmed.startsWith("content://", ignoreCase = true)) return trimmed
        val decoded = percentDecode(trimmed)
        // SAF document URIs: …/document/primary%3AMusic%2Fsong.mp3 → /storage/emulated/0/Music/song.mp3
        val documentMarker = "/document/"
        val documentIndex = decoded.indexOf(documentMarker)
        if (documentIndex >= 0) {
            val documentId = decoded.substring(documentIndex + documentMarker.length)
            return documentIdToPath(documentId)
        }
        // MediaStore: no path in the URI, only an id. Left as a URI on purpose.
        return trimmed
    }

    /**
     * `primary:Music/x.mp3` → `/storage/emulated/0/Music/x.mp3`.
     *
     * Other volumes (`1B0E-3A4F:Music/x.mp3`) map to `/storage/<volume>/…`, which is where
     * Android mounts removable storage. Returns the id unchanged when it has no volume
     * prefix, since guessing a root would be worse than writing what we know.
     */
    private fun documentIdToPath(documentId: String): String {
        val separator = documentId.indexOf(':')
        if (separator <= 0) return documentId
        val volume = documentId.substring(0, separator)
        val relative = documentId.substring(separator + 1)
        val root = if (volume.equals("primary", ignoreCase = true)) {
            "/storage/emulated/0"
        } else {
            "/storage/$volume"
        }
        return "$root/$relative"
    }

    private fun singleLine(value: String): String =
        value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').trim()

    /**
     * Minimal percent-decoding.
     *
     * Only the escapes that appear in SAF document URIs are needed; using
     * `android.net.Uri.decode` here would drag an Android dependency into a class that is
     * deliberately testable on the JVM. Invalid escapes are left alone rather than throwing.
     */
    private fun percentDecode(value: String): String {
        if (!value.contains('%')) return value
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '%' && i + 2 < value.length) {
                val hex = value.substring(i + 1, i + 3)
                val code = hex.toIntOrNull(16)
                if (code != null) {
                    out.append(code.toChar())
                    i += 3
                    continue
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }
}
