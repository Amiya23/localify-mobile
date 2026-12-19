package com.amiya.localify.domain.playlist

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Focused JVM unit tests for the playlist membership decision logic (Phase 5C).
 *
 * These cover the pure rules the repository relies on:
 *  - adding one / multiple songs,
 *  - duplicate membership is prevented (existing songs not re-added),
 *  - intra-selection duplicates are collapsed,
 *  - candidate order (which becomes append order) is preserved,
 *  - empty playlist and empty library states,
 *  - the same candidate set is evaluated independently per playlist.
 *
 * Database-level invariants that the SQL/DAO guarantees (remove only deletes the
 * PlaylistSongEntity membership row, never the SongEntity; a song may belong to many
 * playlists) are covered by the existing DAO surface and integration tests, not here.
 */
class PlaylistMembershipTest {

    @Test
    fun planAdditions_singleNewSong_added() {
        val plan = PlaylistMembership.planAdditions(existingIds = emptySet(), candidateIds = listOf(42L))
        assertThat(plan.toAdd).containsExactly(42L)
        assertThat(plan.alreadyInPlaylist).isEqualTo(0)
        assertThat(plan.duplicates).isEqualTo(0)
        assertThat(plan.addedCount).isEqualTo(1)
    }

    @Test
    fun planAdditions_multipleNewSongs_preservesOrder() {
        val plan = PlaylistMembership.planAdditions(
            existingIds = emptySet(),
            candidateIds = listOf(10L, 20L, 30L)
        )
        assertThat(plan.toAdd).containsExactly(10L, 20L, 30L).inOrder()
        assertThat(plan.alreadyInPlaylist).isEqualTo(0)
    }

    @Test
    fun planAdditions_duplicateMembershipNotReAdded() {
        val existing = setOf(1L, 2L)
        val plan = PlaylistMembership.planAdditions(existingIds = existing, candidateIds = listOf(1L, 3L, 2L))
        // Already-present songs (1 and 2) are excluded from toAdd and counted.
        assertThat(plan.toAdd).containsExactly(3L)
        assertThat(plan.alreadyInPlaylist).isEqualTo(2)
    }

    @Test
    fun planAdditions_intraSelectionDuplicatesCollapsed() {
        val plan = PlaylistMembership.planAdditions(
            existingIds = emptySet(),
            candidateIds = listOf(5L, 5L, 6L, 5L)
        )
        assertThat(plan.toAdd).containsExactly(5L, 6L).inOrder()
        assertThat(plan.alreadyInPlaylist).isEqualTo(0)
        assertThat(plan.duplicates).isEqualTo(2)
    }

    @Test
    fun planAdditions_existingOrderNotMutated_existingRemainExcluded() {
        // Existing playlist songs must remain untouched; only new candidates are returned for adding.
        val existing = setOf(7L, 8L, 9L)
        val plan = PlaylistMembership.planAdditions(existingIds = existing, candidateIds = listOf(8L, 10L, 9L, 11L))
        assertThat(plan.toAdd).containsExactly(10L, 11L).inOrder()
        assertThat(plan.alreadyInPlaylist).isEqualTo(2)
    }

    @Test
    fun planAdditions_newSongsAppendAfterExisting_positionSemantics() {
        // The returned toAdd is the ordered append set; the repository appends these after
        // the current max position, so order here defines deterministic positions.
        val existing = setOf(1L)
        val plan = PlaylistMembership.planAdditions(
            existingIds = existing,
            candidateIds = listOf(1L, 2L, 3L, 2L)
        )
        assertThat(plan.toAdd).containsExactly(2L, 3L).inOrder()
        assertThat(plan.alreadyInPlaylist).isEqualTo(1)
        assertThat(plan.duplicates).isEqualTo(1)
    }

    @Test
    fun planAdditions_emptyPlaylist_allAdded() {
        val plan = PlaylistMembership.planAdditions(
            existingIds = emptySet(),
            candidateIds = listOf(1L, 2L)
        )
        assertThat(plan.toAdd).containsExactly(1L, 2L).inOrder()
        assertThat(plan.alreadyInPlaylist).isEqualTo(0)
    }

    @Test
    fun planAdditions_emptyLibrary_noAdds() {
        val plan = PlaylistMembership.planAdditions(existingIds = setOf(1L), candidateIds = emptyList())
        assertThat(plan.toAdd).isEmpty()
        assertThat(plan.addedCount).isEqualTo(0)
    }

    @Test
    fun planAdditions_sameSongBelongsToTwoPlaylists_independentlyEvaluated() {
        // Membership is per-playlist: a song already in playlist A must still be addable to B.
        val playlistAExisting = setOf(1L, 2L)
        val playlistBExisting = setOf(3L)
        val toAddA = PlaylistMembership.planAdditions(playlistAExisting, listOf(1L, 3L))
        val toAddB = PlaylistMembership.planAdditions(playlistBExisting, listOf(1L, 3L))
        // In A, song 1 is already present -> skipped; song 3 is new.
        assertThat(toAddA.toAdd).containsExactly(3L)
        assertThat(toAddA.alreadyInPlaylist).isEqualTo(1)
        // In B, song 3 is already present -> skipped; song 1 is new.
        assertThat(toAddB.toAdd).containsExactly(1L)
        assertThat(toAddB.alreadyInPlaylist).isEqualTo(1)
    }
}
