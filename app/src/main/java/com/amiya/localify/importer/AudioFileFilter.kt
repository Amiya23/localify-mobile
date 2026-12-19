package com.amiya.localify.importer

/**
 * Decides whether an audio file is plausibly music.
 *
 * MediaStore's IS_MUSIC flag is not enough on its own: it is a path heuristic applied by the
 * system media scanner, and it does not reliably separate voice notes. On a real Android 16
 * device all 256 audio rows reported IS_MUSIC = 1, six of them WhatsApp voice notes living
 * under Android/media/...; those six then appeared in the library as
 * "<unknown> · WhatsApp Audio".
 *
 * Applied to bulk scans only (device scan and folder scan). Files the user picks explicitly
 * through "Add Music" are never filtered: picking a file is a statement of intent.
 */
object AudioFileFilter {

    /** Directory name fragments (lowercase) that hold recordings rather than music. */
    val EXCLUDED_PATH_TOKENS = listOf(
        "whatsapp voice notes",
        "whatsapp audio",
        "telegram audio",
        "voice recorder",
        "call recordings",
        "recordings",
        "ringtones",
        "alarms",
        "notifications"
    )

    /**
     * Clips shorter than this are far more likely to be a voice note, a UI sound or a
     * fragment than a track. Short interludes do exist; losing them is the accepted cost of
     * keeping recordings out of the library.
     */
    const val MIN_MUSIC_DURATION_MS = 30_000L

    /**
     * True when [pathOrUri] (a plain filesystem path or a percent-encoded content URI) sits
     * in one of [EXCLUDED_PATH_TOKENS].
     *
     * Only the escapes that matter for path matching are decoded, which keeps this free of
     * `android.net.Uri` so it stays unit-testable.
     */
    fun isExcludedPath(pathOrUri: String?): Boolean {
        if (pathOrUri.isNullOrBlank()) return false
        val normalized = pathOrUri
            .replace("%2F", "/", ignoreCase = true)
            .replace("%20", " ")
            .replace('\\', '/')
            .lowercase()
        return EXCLUDED_PATH_TOKENS.any { normalized.contains(it) }
    }

    /** 0 means "unknown" (not measured yet) and is not treated as short. */
    fun isTooShortForMusic(durationMs: Long): Boolean =
        durationMs in 1 until MIN_MUSIC_DURATION_MS
}
