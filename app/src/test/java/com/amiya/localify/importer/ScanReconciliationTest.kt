package com.amiya.localify.importer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * JVM tests for [ScanReconciliation]: which rows a scan hides, restores or refreshes.
 *
 * No Android runtime is needed — rows and URIs are plain data, which is the point of
 * keeping the rules separate from the MediaStore and SAF walkers.
 */
class ScanReconciliationTest {

    private fun row(
        id: Long,
        uri: String,
        sourceType: String = "media_store",
        missing: Boolean = false,
        title: String = "Song $id",
        artist: String = "Artist",
        album: String? = null,
        albumArtist: String? = null,
        durationMs: Long = 180_000,
    ) = ScanReconciliation.LibraryRow(
        id = id,
        title = title,
        localUri = uri,
        sourceType = sourceType,
        isMissing = missing,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        durationMs = durationMs
    )

    private fun fresh(
        title: String = "Song",
        artist: String = "Artist",
        album: String? = null,
        albumArtist: String? = null,
        durationMs: Long = 180_000,
        mimeType: String? = "audio/mpeg"
    ) = ScanReconciliation.FreshMetadata(title, artist, album, albumArtist, durationMs, mimeType)

    private val snapshot = ScanReconciliation.MetadataSnapshot(
        title = "Song",
        artist = "Artist",
        album = null,
        albumArtist = null,
        durationMs = 180_000
    )

    // --- device scan -------------------------------------------------------

    @Test
    fun deviceScan_marksRowsWhoseUriWasNotSeen() {
        val actions = ScanReconciliation.planForDeviceScan(
            libraryRows = listOf(row(1, "content://media/1"), row(2, "content://media/2")),
            scannedUris = setOf("content://media/1")
        )

        assertThat(actions).containsExactly(
            ScanReconciliation.Action.MarkMissing(2, "Song 2")
        )
    }

    @Test
    fun deviceScan_restoresPreviouslyMissingRowThatReappeared() {
        val actions = ScanReconciliation.planForDeviceScan(
            libraryRows = listOf(row(3, "content://media/3", missing = true)),
            scannedUris = setOf("content://media/3")
        )

        assertThat(actions).containsExactly(
            ScanReconciliation.Action.Restore(3, "Song 3")
        )
    }

    @Test
    fun deviceScan_leavesPresentAndAlreadyMissingRowsAlone() {
        val actions = ScanReconciliation.planForDeviceScan(
            libraryRows = listOf(
                row(1, "content://media/1"),
                row(2, "content://media/2", missing = true)
            ),
            scannedUris = setOf("content://media/1")
        )

        assertThat(actions).isEmpty()
    }

    /**
     * A folder import is invisible to a MediaStore walk. Treating its absence as
     * deletion would hide a whole SAF library the user never scanned.
     */
    @Test
    fun deviceScan_ignoresNonMediaStoreSourceTypes() {
        val actions = ScanReconciliation.planForDeviceScan(
            libraryRows = listOf(
                row(1, "content://tree/folder/document/1", sourceType = "folder"),
                row(2, "content://media/2", sourceType = "media_store")
            ),
            scannedUris = emptySet()
        )

        assertThat(actions).containsExactly(
            ScanReconciliation.Action.MarkMissing(2, "Song 2")
        )
    }

    /** The same track can exist under both a SAF and a MediaStore URI. */
    @Test
    fun deviceScan_matchesOnTheRowsOwnUriOnly() {
        val actions = ScanReconciliation.planForDeviceScan(
            libraryRows = listOf(row(1, "content://tree/folder/document/1", sourceType = "media_store")),
            scannedUris = setOf("content://media/1")
        )

        assertThat(actions).containsExactly(
            ScanReconciliation.Action.MarkMissing(1, "Song 1")
        )
    }

    // --- folder scan -------------------------------------------------------

    @Test
    fun folderScan_onlyTouchesRowsUnderItsTreePrefix() {
        val actions = ScanReconciliation.planForFolderScan(
            libraryRows = listOf(
                row(1, "content://tree/music/document/1", sourceType = "folder"),
                row(2, "content://tree/other/document/2", sourceType = "folder")
            ),
            discoveredUris = emptySet(),
            treePrefix = "content://tree/music/"
        )

        assertThat(actions).containsExactly(
            ScanReconciliation.Action.MarkMissing(1, "Song 1")
        )
    }

    /**
     * A revoked SAF grant discovers nothing, which is indistinguishable from "all
     * files deleted". Hiding the library must lose to doing nothing.
     */
    @Test
    fun folderScan_withRevokedGrant_plansNothing() {
        val actions = ScanReconciliation.planForFolderScan(
            libraryRows = listOf(row(1, "content://tree/music/document/1", sourceType = "folder")),
            discoveredUris = emptySet(),
            treePrefix = "content://tree/music/",
            granted = false
        )

        assertThat(actions).isEmpty()
    }

    @Test
    fun folderScan_restoresMissingFileThatIsBack() {
        val actions = ScanReconciliation.planForFolderScan(
            libraryRows = listOf(
                row(1, "content://tree/music/document/1", sourceType = "folder", missing = true)
            ),
            discoveredUris = setOf("content://tree/music/document/1"),
            treePrefix = "content://tree/music/"
        )

        assertThat(actions).containsExactly(
            ScanReconciliation.Action.Restore(1, "Song 1")
        )
    }

    @Test
    fun folderScan_refreshesTagsThatChangedWhilePresent() {
        val actions = ScanReconciliation.planForFolderScan(
            libraryRows = listOf(row(1, "content://tree/music/document/1", sourceType = "folder")),
            discoveredUris = setOf("content://tree/music/document/1"),
            treePrefix = "content://tree/music/",
            freshMetadata = mapOf(
                "content://tree/music/document/1" to fresh(title = "Renamed", artist = "New Artist", mimeType = "audio/flac")
            )
        )

        assertThat(actions).containsExactly(
            ScanReconciliation.Action.RefreshMetadata(
                songId = 1,
                title = "Renamed",
                artist = "New Artist",
                album = null,
                albumArtist = null,
                durationMs = 180_000,
                mimeType = "audio/flac"
            )
        )
    }

    @Test
    fun folderScan_doesNotRefreshUnchangedOrAbsentMetadata() {
        val actions = ScanReconciliation.planForFolderScan(
            libraryRows = listOf(
                row(1, "content://tree/music/document/1", sourceType = "folder"),
                row(2, "content://tree/music/document/2", sourceType = "folder")
            ),
            discoveredUris = setOf(
                "content://tree/music/document/1",
                "content://tree/music/document/2"
            ),
            treePrefix = "content://tree/music/",
            freshMetadata = mapOf(
                "content://tree/music/document/1" to fresh(title = "Song 1")
            )
        )

        assertThat(actions).isEmpty()
    }

    // --- metadata comparison ----------------------------------------------

    @Test
    fun metadataChanged_detectsEachVisibleField() {
        assertThat(ScanReconciliation.metadataChanged(snapshot, snapshot.copy(title = "Other"))).isTrue()
        assertThat(ScanReconciliation.metadataChanged(snapshot, snapshot.copy(artist = "Other"))).isTrue()
        assertThat(ScanReconciliation.metadataChanged(snapshot, snapshot.copy(album = "Other"))).isTrue()
        assertThat(ScanReconciliation.metadataChanged(snapshot, snapshot.copy(albumArtist = "Other"))).isTrue()
    }

    @Test
    fun metadataChanged_ignoresDurationWithinTolerance() {
        assertThat(
            ScanReconciliation.metadataChanged(snapshot, snapshot.copy(durationMs = 180_999))
        ).isFalse()
        assertThat(
            ScanReconciliation.metadataChanged(snapshot, snapshot.copy(durationMs = 179_000))
        ).isFalse()
    }

    @Test
    fun metadataChanged_detectsDurationBeyondTolerance() {
        assertThat(
            ScanReconciliation.metadataChanged(snapshot, snapshot.copy(durationMs = 181_001))
        ).isTrue()
    }

    @Test
    fun metadataChanged_isCaseSensitive() {
        assertThat(
            ScanReconciliation.metadataChanged(snapshot, snapshot.copy(title = "SONG"))
        ).isTrue()
    }
}
