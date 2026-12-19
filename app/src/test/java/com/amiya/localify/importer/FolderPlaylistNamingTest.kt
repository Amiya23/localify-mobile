package com.amiya.localify.importer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * JVM tests for folder-derived playlist naming and decisions.
 *
 * These cover the three rules the user chose:
 *  1. one playlist per folder,
 *  2. a manually deleted playlist is never recreated,
 *  3. the playlist holds every audio file in the folder.
 *
 * Rule 3 is asserted on FolderScanDecisions.Plan.audioUris below.
 */
class FolderPlaylistNamingTest {

    // --- Rule 1: one playlist per folder, named after the folder ---

    @Test
    fun name_usesLastPathSegment() {
        assertThat(FolderPlaylistNaming.playlistNameFor("primary:Music/Chill Mix"))
            .isEqualTo("Chill Mix")
    }

    @Test
    fun name_stripsVolumePrefixOnly() {
        // A colon inside a folder name must survive; only the volume separator is removed.
        assertThat(FolderPlaylistNaming.playlistNameFor("primary:Music/Live: 2019"))
            .isEqualTo("Live: 2019")
    }

    @Test
    fun name_handlesDeeplyNestedFolder() {
        assertThat(FolderPlaylistNaming.playlistNameFor("home:Documents/Albums/2019/Summer"))
            .isEqualTo("Summer")
    }

    @Test
    fun name_toleratesTrailingSlash() {
        assertThat(FolderPlaylistNaming.playlistNameFor("primary:Music/Chill Mix/"))
            .isEqualTo("Chill Mix")
    }

    @Test
    fun name_fallsBackWhenDocumentIdIsVolumeRoot() {
        assertThat(FolderPlaylistNaming.playlistNameFor("primary:"))
            .isEqualTo(FolderPlaylistNaming.FALLBACK_NAME)
    }

    @Test
    fun name_fallsBackWhenDocumentIdIsNullOrBlank() {
        assertThat(FolderPlaylistNaming.playlistNameFor(null))
            .isEqualTo(FolderPlaylistNaming.FALLBACK_NAME)
        assertThat(FolderPlaylistNaming.playlistNameFor("   "))
            .isEqualTo(FolderPlaylistNaming.FALLBACK_NAME)
    }

    @Test
    fun name_worksWithoutVolumePrefix() {
        // Defensive: some providers return a bare path.
        assertThat(FolderPlaylistNaming.playlistNameFor("Music/Podcasts"))
            .isEqualTo("Podcasts")
    }

    // --- Rule 2: respect manual deletion ---

    @Test
    fun decide_createsWhenNothingExists() {
        val action = FolderPlaylistNaming.decide(
            folderUri = "content://tree/folder",
            documentId = "primary:Music/Chill",
            existingPlaylistIdForFolder = null,
            dismissedFolders = emptySet()
        )
        assertThat(action).isInstanceOf(FolderPlaylistNaming.Action.Create::class.java)
        assertThat((action as FolderPlaylistNaming.Action.Create).name).isEqualTo("Chill")
    }

    @Test
    fun decide_appendsToExistingPlaylistInsteadOfCreatingSecond() {
        // Rule 1: a rescan must never produce a duplicate playlist for the same folder.
        val action = FolderPlaylistNaming.decide(
            folderUri = "content://tree/folder",
            documentId = "primary:Music/Chill",
            existingPlaylistIdForFolder = 42L,
            dismissedFolders = emptySet()
        )
        assertThat(action).isEqualTo(FolderPlaylistNaming.Action.Append(42L))
    }

    @Test
    fun decide_skipsWhenUserDeletedThePlaylist() {
        // Rule 2: the user removed it on purpose; do not resurrect it on rescan.
        val action = FolderPlaylistNaming.decide(
            folderUri = "content://tree/folder",
            documentId = "primary:Music/Chill",
            existingPlaylistIdForFolder = null,
            dismissedFolders = setOf("content://tree/folder")
        )
        assertThat(action).isEqualTo(FolderPlaylistNaming.Action.SkipDismissed)
    }

    @Test
    fun decide_existingPlaylistWinsOverStaleTombstone() {
        // If the playlist somehow exists again, keep filling it rather than creating a second.
        val action = FolderPlaylistNaming.decide(
            folderUri = "content://tree/folder",
            documentId = "primary:Music/Chill",
            existingPlaylistIdForFolder = 7L,
            dismissedFolders = setOf("content://tree/folder")
        )
        assertThat(action).isEqualTo(FolderPlaylistNaming.Action.Append(7L))
    }

    @Test
    fun decide_tombstoneIsPerFolderNotGlobal() {
        val action = FolderPlaylistNaming.decide(
            folderUri = "content://tree/other",
            documentId = "primary:Music/Other",
            existingPlaylistIdForFolder = null,
            dismissedFolders = setOf("content://tree/folder")
        )
        assertThat(action).isInstanceOf(FolderPlaylistNaming.Action.Create::class.java)
    }

    // --- Rule 3: the playlist holds every audio file in the folder ---

    @Test
    fun plan_audioUrisIncludesAlreadyImportedSongs() {
        // 2 already in the library, 1 new. The playlist must end up with all 3, so audioUris
        // must carry the existing ones too — not just this run's import list.
        val entries = listOf(
            FolderScanDecisions.Entry("content://tree/f/doc/1", "a.mp3"),
            FolderScanDecisions.Entry("content://tree/f/doc/2", "b.mp3"),
            FolderScanDecisions.Entry("content://tree/f/doc/3", "c.mp3")
        )
        val plan = FolderScanDecisions.plan(
            entries,
            existingUris = setOf("content://tree/f/doc/1", "content://tree/f/doc/2")
        )

        assertThat(plan.toImport).containsExactly("content://tree/f/doc/3")
        assertThat(plan.audioUris).containsExactly(
            "content://tree/f/doc/1",
            "content://tree/f/doc/2",
            "content://tree/f/doc/3"
        ).inOrder()
    }

    @Test
    fun plan_audioUrisExcludesNonAudioFiles() {
        val entries = listOf(
            FolderScanDecisions.Entry("content://tree/f/doc/1", "a.mp3"),
            FolderScanDecisions.Entry("content://tree/f/doc/2", "cover.jpg"),
            FolderScanDecisions.Entry("content://tree/f/doc/3", "lyrics.lrc"),
            FolderScanDecisions.Entry("content://tree/f/doc/4", "notes.txt")
        )
        val plan = FolderScanDecisions.plan(entries, existingUris = emptySet())

        assertThat(plan.audioUris).containsExactly("content://tree/f/doc/1")
        assertThat(plan.skippedNonAudio).isEqualTo(3)
    }

    @Test
    fun plan_audioUrisIsDeduplicated() {
        val entries = listOf(
            FolderScanDecisions.Entry("content://tree/f/doc/1", "a.mp3"),
            FolderScanDecisions.Entry("content://tree/f/doc/1", "a.mp3")
        )
        val plan = FolderScanDecisions.plan(entries, existingUris = emptySet())

        assertThat(plan.audioUris).containsExactly("content://tree/f/doc/1")
        assertThat(plan.collapsedDuplicates).isEqualTo(1)
    }

    @Test
    fun plan_rescanOfFullyImportedFolderStillReportsAllAudio() {
        // The critical rescan case: nothing new to import, but the playlist still needs every
        // song in the folder. An empty toImport must not mean an empty audioUris.
        val entries = listOf(
            FolderScanDecisions.Entry("content://tree/f/doc/1", "a.mp3"),
            FolderScanDecisions.Entry("content://tree/f/doc/2", "b.flac")
        )
        val plan = FolderScanDecisions.plan(
            entries,
            existingUris = setOf("content://tree/f/doc/1", "content://tree/f/doc/2")
        )

        assertThat(plan.toImport).isEmpty()
        assertThat(plan.isEmpty).isTrue()
        assertThat(plan.audioUris).hasSize(2)
    }

    // --- Rule 3, second half: the playlist must be filled on the FIRST scan ---

    @Test
    fun resolve_dropsUrisThatAreNotInTheLibrary() {
        // A file can be discovered but absent from the library if its import failed.
        val ids = FolderScanDecisions.resolveSongIds(
            audioUris = listOf("uri/ok", "uri/failed"),
            idByUri = mapOf("uri/ok" to 7L)
        )

        assertThat(ids).containsExactly(7L)
    }

    @Test
    fun resolve_preservesFolderOrderAndCollapsesDuplicates() {
        val ids = FolderScanDecisions.resolveSongIds(
            audioUris = listOf("uri/b", "uri/a", "uri/b"),
            idByUri = mapOf("uri/a" to 1L, "uri/b" to 2L)
        )

        assertThat(ids).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun resolve_yieldsNothingWhenIdMapIsStaleFromBeforeTheImport() {
        // Regression guard for the empty-playlist-on-first-import bug: the id map is taken
        // BEFORE importing, so none of the folder's URIs are in it yet. Resolution must come
        // back empty — which is precisely why the caller has to re-read the library after the
        // import instead of reusing the pre-import snapshot.
        val entries = listOf(FolderScanDecisions.Entry("uri/new", "song.mp3"))
        val plan = FolderScanDecisions.plan(entries, existingUris = emptySet())
        val staleIdByUri = emptyMap<String, Long>()

        assertThat(plan.toImport).containsExactly("uri/new")
        assertThat(FolderScanDecisions.resolveSongIds(plan.audioUris, staleIdByUri)).isEmpty()
    }

    @Test
    fun resolve_fillsPlaylistWhenIdMapIsFreshFromAfterTheImport() {
        val entries = listOf(
            FolderScanDecisions.Entry("uri/new", "song.mp3"),
            FolderScanDecisions.Entry("uri/old", "older.mp3")
        )
        val plan = FolderScanDecisions.plan(entries, existingUris = setOf("uri/old"))
        val freshIdByUri = mapOf("uri/new" to 10L, "uri/old" to 4L)

        assertThat(plan.toImport).containsExactly("uri/new")
        assertThat(FolderScanDecisions.resolveSongIds(plan.audioUris, freshIdByUri))
            .containsExactly(10L, 4L).inOrder()
    }
}
