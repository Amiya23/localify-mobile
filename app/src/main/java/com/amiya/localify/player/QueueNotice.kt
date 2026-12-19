package com.amiya.localify.player

/**
 * One-shot confirmation of a queue action, shown as a snackbar by whichever screen is
 * visible.
 *
 * Only the kind and the song title travel: the UI owns the wording, so the text stays in
 * `strings.xml` and translated, instead of being built here.
 */
data class QueueNotice(
    val kind: Kind,
    /** Title of the song the action was about, already truncated by the UI. */
    val songTitle: String
) {
    enum class Kind {
        /** Inserted directly after the current track. */
        PLAYING_NEXT,

        /** Appended to the end of the queue. */
        ADDED_TO_QUEUE,

        /** Nothing was playing, so the song started playing instead. */
        PLAYING_NOW
    }
}
