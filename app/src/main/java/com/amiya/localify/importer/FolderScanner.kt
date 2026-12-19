package com.amiya.localify.importer

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/**
 * Recursively walks a user-authorized SAF document tree (Phase 6.1) and returns
 * every child file as a [FolderScanDecisions.Entry].
 *
 * READ-ONLY: only queries the DocumentsProvider for names/mime types and builds
 * child document URIs. Never reads audio content, never writes, never copies —
 * audio bytes stay in the original location and playback uses the original URI.
 *
 * The [treeUri] must be a tree URI granted via OpenDocumentTree with a persistable
 * read grant, so discovered children remain playable across app restarts.
 */
class FolderScanner(
    private val context: Context,
    /** Depth guard against pathological/deeply nested trees. */
    private val maxDepth: Int = 12
) {

    /**
     * Discover all files under [treeUri] (recursive). Directory entries are
     * traversed, not returned. Best-effort: a query failure on one subtree stops
     * that subtree only.
     */
    fun discoverFiles(treeUri: Uri): List<FolderScanDecisions.Entry> {
        val out = mutableListOf<FolderScanDecisions.Entry>()
        return try {
            walk(treeUri, DocumentsContract.getTreeDocumentId(treeUri), depth = 0, out = out)
            out
        } catch (_: Exception) {
            out // best-effort discovery — caller reports an empty/partial result
        }
    }

    private fun walk(
        treeUri: Uri,
        parentDocumentId: String,
        depth: Int,
        out: MutableList<FolderScanDecisions.Entry>
    ) {
        if (depth > maxDepth) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val cursor = try {
            context.contentResolver.query(childrenUri, projection, null, null, null)
        } catch (_: Exception) {
            null
        } ?: return

        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (c.moveToNext()) {
                val documentId = c.getString(idIdx)
                val name = c.getString(nameIdx)
                val mime = c.getString(mimeIdx)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    walk(treeUri, documentId, depth + 1, out)
                } else {
                    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                    out.add(FolderScanDecisions.Entry(uri.toString(), name))
                }
            }
        }
    }
}
