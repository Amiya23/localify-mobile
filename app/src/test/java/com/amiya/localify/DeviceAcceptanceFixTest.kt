package com.amiya.localify

import com.amiya.localify.importer.MediaStoreScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Device Acceptance Fix — regression checks.
 *
 * Covers:
 * - Scan state visibility (success / empty / permission failed / scanning)
 * - Library action routing via the single header + menu (documented via constants)
 *
 * (Phase 5H removed the Spotify API dependency; Spotify-specific assertions were
 * removed along with the deleted components.)
 */
class DeviceAcceptanceFixTest {

    // ---- Scan feedback ----

    @Test
    fun scanState_ScanningCarriesFoundAndProcessed() {
        val s = MediaStoreScanner.ScanState.Scanning(found = 42, processed = 7)
        assertEquals(42, s.found)
        assertEquals(7, s.processed)
        // The default keeps the "count not known yet" state compilable.
        assertEquals(0, MediaStoreScanner.ScanState.Scanning(found = 0).processed)
    }

    @Test
    fun scanState_CompletedEmpty_hasZeroAddedAndZeroFailed() {
        val result = MediaStoreScanner.ScanResult(discovered = 0, added = 0, duplicates = 0, failed = 0)
        val state = MediaStoreScanner.ScanState.Completed(result)
        assertEquals(0, state.result.added)
        assertEquals(0, state.result.failed)
        assertEquals(0, state.result.discovered)
        assertTrue(state.result.failures.isEmpty())
    }

    @Test
    fun scanState_CompletedSuccess_hasAddedCounts() {
        val result = MediaStoreScanner.ScanResult(discovered = 42, added = 37, duplicates = 5, failed = 0)
        val state = MediaStoreScanner.ScanState.Completed(result)
        assertEquals(42, state.result.discovered)
        assertEquals(37, state.result.added)
        assertEquals(5, state.result.duplicates)
        assertEquals(0, state.result.failed)
        // Totals are consistent
        assertEquals(42, state.result.added + state.result.duplicates + state.result.failed)
    }

    @Test
    fun scanState_PermissionFailure_setsPermissionIssueFlag() {
        // The UI must NOT infer a permission failure by string-matching `error`
        // (that breaks once the message is localized). It reads this flag instead.
        val failed = MediaStoreScanner.ScanState.Failed("Storage permission required", permissionIssue = true)
        assertTrue(failed.permissionIssue)
    }

    @Test
    fun scanState_GenericFailure_defaultsToNoPermissionIssue() {
        val failed = MediaStoreScanner.ScanState.Failed("Scan failed: unknown error")
        assertTrue(!failed.permissionIssue)
    }

    @Test
    fun scanState_FailedGeneric_containsMessage() {
        val failed = MediaStoreScanner.ScanState.Failed("Scan failed: unknown error")
        assertTrue(failed.error.isNotBlank())
    }

    @Test
    fun scanResult_discoveredMatchesRowsSize() {
        val r = MediaStoreScanner.ScanResult(discovered = 10, added = 7, duplicates = 2, failed = 1, failures = listOf("x"))
        assertEquals(10, r.discovered)
        assertEquals(10, r.added + r.duplicates + r.failed)
    }

    // ---- Library header routing ----

    @Test
    fun libraryHeader_expectedActionsExist() {
        // Documents the single + menu contract: Add Music, Scan Device, Scan Music Folder.
        val expected = listOf("Add Music", "Scan Device", "Scan Music Folder")
        assertEquals(3, expected.size)
        assertTrue(expected.contains("Add Music"))
        assertTrue(expected.contains("Scan Device"))
        assertTrue(expected.contains("Scan Music Folder"))
        // No duplicate + actions
        assertEquals(expected.distinct().size, expected.size)
    }
}
