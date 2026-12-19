package com.amiya.localify.domain.playlist

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * JVM tests for bulk add selection logic (Localify — Bulk Add Songs to Playlist).
 * Covers pure decision rules used by AddSongsViewModel -> PlaylistMembership.
 */
class BulkAddSongsSelectionTest {

    @Test fun selectMultipleSongs_preservesOrder() {
        val plan = PlaylistMembership.planAdditions(emptySet(), listOf(10L, 20L, 30L))
        assertThat(plan.toAdd).containsExactly(10L, 20L, 30L).inOrder()
        assertThat(plan.addedCount).isEqualTo(3)
    }

    @Test fun selectAll_selectableOnly_excludesExisting() {
        // Simulate "Select all" where selectable = allSongs - existing
        val allIds = listOf(1L, 2L, 3L, 4L, 5L)
        val existing = setOf(2L, 4L)
        val selectable = allIds.filter { it !in existing }
        val plan = PlaylistMembership.planAdditions(existing, selectable)
        assertThat(plan.toAdd).containsExactly(1L, 3L, 5L).inOrder()
        assertThat(plan.alreadyInPlaylist).isEqualTo(0) // already filtered before planning
    }

    @Test fun deselect_resultsInSmallerAddSet() {
        val full = PlaylistMembership.planAdditions(emptySet(), listOf(1L, 2L, 3L))
        assertThat(full.toAdd).hasSize(3)
        val afterDeselect = PlaylistMembership.planAdditions(emptySet(), listOf(1L, 3L))
        assertThat(afterDeselect.toAdd).containsExactly(1L, 3L).inOrder()
    }

    @Test fun emptySelection_isNoOp() {
        val plan = PlaylistMembership.planAdditions(existingIds = setOf(1L, 2L), candidateIds = emptyList())
        assertThat(plan.toAdd).isEmpty()
        assertThat(plan.addedCount).isEqualTo(0)
        assertThat(plan.alreadyInPlaylist).isEqualTo(0)
        assertThat(plan.duplicates).isEqualTo(0)
    }

    @Test fun duplicateAlreadyMember_excluded() {
        val plan = PlaylistMembership.planAdditions(setOf(1L, 2L), listOf(1L, 2L, 3L, 4L))
        assertThat(plan.toAdd).containsExactly(3L, 4L).inOrder()
        assertThat(plan.alreadyInPlaylist).isEqualTo(2)
    }

    @Test fun intraSelectionDuplicates_collapsed_orderPreserved() {
        val plan = PlaylistMembership.planAdditions(emptySet(), listOf(5L, 5L, 6L, 7L, 6L))
        assertThat(plan.toAdd).containsExactly(5L, 6L, 7L).inOrder()
        assertThat(plan.duplicates).isEqualTo(2)
    }

    @Test fun orderPreserved_afterBulkAdd() {
        val existing = setOf(100L)
        val candidate = listOf(100L, 3L, 1L, 2L, 3L)
        val plan = PlaylistMembership.planAdditions(existing, candidate)
        // 100 skipped (existing), second 3 duplicate collapsed
        assertThat(plan.toAdd).containsExactly(3L, 1L, 2L).inOrder()
        assertThat(plan.alreadyInPlaylist).isEqualTo(1)
        assertThat(plan.duplicates).isEqualTo(1)
    }

    @Test fun selectAll_withEmptyLibrary_noAdd() {
        val plan = PlaylistMembership.planAdditions(emptySet(), emptyList())
        assertThat(plan.toAdd).isEmpty()
    }

    @Test fun toggleSelectAll_semantics_singleLogicalAction() {
        // Toggling select-all then add is a single planAdditions call
        val allIds = listOf(1L, 2L, 3L)
        val existing = emptySet<Long>()
        val plan = PlaylistMembership.planAdditions(existing, allIds)
        assertThat(plan.toAdd).containsExactlyElementsIn(allIds).inOrder()
    }
}
