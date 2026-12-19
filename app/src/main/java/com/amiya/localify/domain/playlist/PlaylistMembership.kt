package com.amiya.localify.domain.playlist

/**
 * Pure membership decision logic for adding songs to a playlist.
 *
 * Android/Room-free so it can be unit-tested on the JVM. [PlaylistRepositoryImpl.addSongs]
 * applies the same rules when persisting: new members are appended after the current
 * maximum position, duplicates are skipped, and existing membership is not duplicated.
 */
data class AddSongsPlan(
    /** Candidate ids to insert, in candidate order, excluding duplicates and existing members. */
    val toAdd: List<Long>,
    /** How many candidates were already members of the playlist (skipped, not re-added). */
    val alreadyInPlaylist: Int,
    /** How many candidates were duplicates within the selection itself (collapsed to one add). */
    val duplicates: Int
) {
    val addedCount: Int get() = toAdd.size
    /** Total distinct candidate consideration (added + skipped-as-existing + collapsed-dupes). */
    val totalConsidered: Int get() = addedCount + alreadyInPlaylist
}

object PlaylistMembership {
    /**
     * Resolve which candidate song ids should be added to a playlist.
     *
     * Rules:
     * - Preserves candidate first-occurrence order.
     * - Candidates already present in [existingIds] are reported via [AddSongsPlan.alreadyInPlaylist]
     *   and are NOT placed in [AddSongsPlan.toAdd] (so they will not be re-added).
     * - Duplicate ids within [candidateIds] are collapsed; only the first is kept for adding.
     *
     * The repository appends each id in [toAdd] after the current max position, preserving
     * existing playlist order and yielding deterministic positions.
     */
    fun planAdditions(existingIds: Set<Long>, candidateIds: List<Long>): AddSongsPlan {
        val existing = existingIds
        val seen = mutableSetOf<Long>()
        val toAdd = mutableListOf<Long>()
        var alreadyInPlaylist = 0
        var duplicates = 0
        for (id in candidateIds) {
            if (existing.contains(id)) {
                alreadyInPlaylist++
                continue
            }
            if (!seen.add(id)) {
                duplicates++
                continue
            }
            toAdd.add(id)
        }
        return AddSongsPlan(
            toAdd = toAdd,
            alreadyInPlaylist = alreadyInPlaylist,
            duplicates = duplicates
        )
    }
}
