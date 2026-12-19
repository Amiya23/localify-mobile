package com.amiya.localify.importer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * JVM unit tests for [FolderScanDecisions] (Phase 6.1 — local music folder rescan).
 *
 * Covers the pure scan/import decision logic: empty folders, new files, existing
 * files skipped, mixed sets, duplicate URIs, non-audio filtering, and idempotent
 * rescans. No Android runtime — URI strings are opaque identifiers.
 */
class FolderScanDecisionsTest {

    private fun entry(uri: String, name: String?) = FolderScanDecisions.Entry(uri, name)

    @Test
    fun emptyFolder_yieldsEmptyPlan() {
        val plan = FolderScanDecisions.plan(emptyList(), existingUris = emptySet())
        assertThat(plan.toImport).isEmpty()
        assertThat(plan.skippedExisting).isEqualTo(0)
        assertThat(plan.skippedNonAudio).isEqualTo(0)
        assertThat(plan.collapsedDuplicates).isEqualTo(0)
        assertThat(plan.isEmpty).isTrue()
    }

    @Test
    fun newMp3_isImported() {
        val plan = FolderScanDecisions.plan(
            listOf(entry("content://tree/folder/doc/1", "song.mp3")),
            existingUris = emptySet()
        )
        assertThat(plan.toImport).containsExactly("content://tree/folder/doc/1")
        assertThat(plan.skippedExisting).isEqualTo(0)
    }

    @Test
    fun existingMp3_isSkipped() {
        val plan = FolderScanDecisions.plan(
            listOf(entry("content://tree/folder/doc/1", "song.mp3")),
            existingUris = setOf("content://tree/folder/doc/1")
        )
        assertThat(plan.toImport).isEmpty()
        assertThat(plan.skippedExisting).isEqualTo(1)
    }

    @Test
    fun mixedNewAndExisting_importsOnlyNew() {
        val entries = listOf(
            entry("content://tree/f/doc/a", "a.mp3"),
            entry("content://tree/f/doc/b", "b.mp3"),
            entry("content://tree/f/doc/c", "c.mp3")
        )
        val plan = FolderScanDecisions.plan(entries, existingUris = setOf("content://tree/f/doc/b"))
        assertThat(plan.toImport).containsExactly("content://tree/f/doc/a", "content://tree/f/doc/c").inOrder()
        assertThat(plan.skippedExisting).isEqualTo(1)
    }

    @Test
    fun duplicateUriInBatch_collapsedToFirstOccurrence() {
        // The same file discovered in two nested folders (or double-listed).
        val entries = listOf(
            entry("content://tree/f/doc/1", "song.mp3"),
            entry("content://tree/f/doc/1", "song.mp3")
        )
        val plan = FolderScanDecisions.plan(entries, existingUris = emptySet())
        assertThat(plan.toImport).containsExactly("content://tree/f/doc/1")
        assertThat(plan.collapsedDuplicates).isEqualTo(1)
    }

    @Test
    fun nonAudioFiles_areIgnored() {
        val entries = listOf(
            entry("content://tree/f/doc/1", "notes.txt"),
            entry("content://tree/f/doc/2", "cover.jpg"),
            entry("content://tree/f/doc/3", "readme"),
            entry("content://tree/f/doc/5", null)
        )
        val plan = FolderScanDecisions.plan(entries, existingUris = emptySet())
        assertThat(plan.toImport).isEmpty()
        assertThat(plan.skippedNonAudio).isEqualTo(entries.size)
    }

    @Test
    fun commonAudioFormats_areImported() {
        // Regression: the scanner used to accept MP3 only, silently ignoring every
        // FLAC/M4A/OGG/WAV file a user had in their folder.
        val entries = listOf(
            entry("content://tree/f/doc/1", "a.flac"),
            entry("content://tree/f/doc/2", "b.m4a"),
            entry("content://tree/f/doc/3", "c.ogg"),
            entry("content://tree/f/doc/4", "d.wav"),
            entry("content://tree/f/doc/5", "e.opus"),
            entry("content://tree/f/doc/6", "f.aac")
        )
        val plan = FolderScanDecisions.plan(entries, existingUris = emptySet())
        assertThat(plan.toImport).hasSize(6)
        assertThat(plan.skippedNonAudio).isEqualTo(0)
    }

    @Test
    fun mp3Extension_isCaseInsensitive() {
        val plan = FolderScanDecisions.plan(
            listOf(
                entry("content://tree/f/doc/1", "SONG.MP3"),
                entry("content://tree/f/doc/2", "song.Mp3")
            ),
            existingUris = emptySet()
        )
        assertThat(plan.toImport).hasSize(2)
    }

    @Test
    fun secondScan_isIdempotent_allSkipped() {
        val entries = listOf(
            entry("content://tree/f/doc/1", "one.mp3"),
            entry("content://tree/f/doc/2", "two.mp3")
        )
        val first = FolderScanDecisions.plan(entries, existingUris = emptySet())
        val existingAfterFirst = first.toImport.toSet()

        val second = FolderScanDecisions.plan(entries, existingUris = existingAfterFirst)

        assertThat(second.toImport).isEmpty()
        assertThat(second.skippedExisting).isEqualTo(2)
        assertThat(second.addedCount).isEqualTo(0)
    }

    @Test
    fun addedCount_reflectsImportList() {
        val plan = FolderScanDecisions.plan(
            listOf(entry("content://tree/f/doc/1", "a.mp3"), entry("content://tree/f/doc/2", "b.txt")),
            existingUris = emptySet()
        )
        assertThat(plan.addedCount).isEqualTo(1)
    }

    @Test
    fun discoveryOrder_isPreserved() {
        val entries = listOf(
            entry("content://tree/f/doc/3", "c.mp3"),
            entry("content://tree/f/doc/1", "a.mp3"),
            entry("content://tree/f/doc/2", "b.mp3")
        )
        val plan = FolderScanDecisions.plan(entries, existingUris = emptySet())
        assertThat(plan.toImport)
            .containsExactly("content://tree/f/doc/3", "content://tree/f/doc/1", "content://tree/f/doc/2")
            .inOrder()
    }
}
