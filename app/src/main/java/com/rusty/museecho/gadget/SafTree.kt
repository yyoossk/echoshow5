package com.rusty.museecho.gadget

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/**
 * The SAF (document-tree) plumbing shared by the folder writers:
 * [ModelBackup] and [PairingExport] each used to carry a private,
 * byte-identical copy of these helpers.
 */
internal object SafTree {
    data class Child(val docId: String, val name: String, val isDir: Boolean)

    fun children(context: Context, treeUri: Uri, parentDocId: String): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val out = mutableListOf<Child>()
        context.contentResolver.query(
            uri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                out += Child(
                    c.getString(0),
                    c.getString(1) ?: "",
                    c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR,
                )
            }
        }
        return out
    }

    fun docUri(treeUri: Uri, docId: String): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

    /** Find (or create) a child file, deleting any same-named one first so the copy is whole. */
    fun ensureFile(context: Context, treeUri: Uri, parentDocId: String, name: String): Uri {
        children(context, treeUri, parentDocId).firstOrNull { it.name == name && !it.isDir }?.let {
            DocumentsContract.deleteDocument(context.contentResolver, docUri(treeUri, it.docId))
        }
        return DocumentsContract.createDocument(
            context.contentResolver, docUri(treeUri, parentDocId),
            "application/octet-stream", name,
        ) ?: error("ファイルを作れませんでした")
    }
}
