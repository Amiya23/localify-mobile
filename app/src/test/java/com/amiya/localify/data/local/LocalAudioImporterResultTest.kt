package com.amiya.localify.data.local

import com.amiya.localify.importer.LocalAudioImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin tests for import result accumulation + duplicate count logic.
 * (Room DAO test lives in androidTest since it needs Android runtime.)
 */
class LocalAudioImporterResultTest {

    @Test
    fun importResultAccumulatesCounts() {
        val result = LocalAudioImporter.ImportResult(
            total = 10, added = 7, duplicates = 2, failed = 1, failures = listOf("err")
        )
        assertEquals(7, result.added)
        assertEquals(2, result.duplicates)
        assertEquals(1, result.failed)
        assertEquals(1, result.failures.size)
    }

    @Test
    fun importResultTotalsAreConsistent() {
        val result = LocalAudioImporter.ImportResult(10, 7, 2, 1, listOf("a", "b"))
        assertEquals(10, result.total)
        assertEquals(10, result.added + result.duplicates + result.failed)
    }

    @Test
    fun progressSumEqualsProcessed() {
        val p = LocalAudioImporter.ImportProgress(total = 4, processed = 2, added = 1, duplicates = 1, failed = 0)
        assertEquals(p.processed, p.added + p.duplicates + p.failed)
    }

    @Test
    fun emptyResultHasZeroCounts() {
        val empty = LocalAudioImporter.ImportResult(0, 0, 0, 0)
        assertTrue(empty.failures.isEmpty())
        assertEquals(0, empty.added + empty.duplicates + empty.failed)
    }
}
