package com.prismtechbd.leveluptodo.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/** Automatic backups into a folder the person picked once. Keeps the newest 5. */
object Backups {
    private const val PREFIX = "LevelUpTodo-auto-"
    private const val KEEP = 5

    data class Item(val name: String, val uri: Uri, val modified: Long)

    fun takeFolder(context: Context, tree: Uri) {
        context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }

    fun folderName(uri: String?): String? = uri?.let { Uri.decode(it).substringAfterLast(':').substringAfterLast('/').ifBlank { "Phone storage" } }

    private fun root(tree: Uri): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

    fun list(context: Context, treeUri: String): List<Item> {
        val tree = Uri.parse(treeUri)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val out = mutableListOf<Item>()
        context.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_LAST_MODIFIED),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                if (!name.startsWith(PREFIX)) continue
                out += Item(name, DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)), c.getLong(2))
            }
        }
        return out.sortedByDescending { it.name }
    }

    /** Writes a backup now. Returns true when it worked. */
    fun write(context: Context, s: TodoState): Boolean = runCatching {
        val tree = Uri.parse(s.backupUri ?: return false)
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HHmm", java.util.Locale.US).format(java.util.Date())
        val doc = DocumentsContract.createDocument(context.contentResolver, root(tree), "application/json", "$PREFIX$stamp.json") ?: return false
        context.contentResolver.openOutputStream(doc, "w")!!.use { it.write(Store.encode(s).toByteArray()) }
        list(context, s.backupUri).drop(KEEP).forEach { runCatching { DocumentsContract.deleteDocument(context.contentResolver, it.uri) } }
        true
    }.getOrDefault(false)

    fun read(context: Context, uri: Uri): TodoState? = runCatching {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        Store.json.decodeFromString(TodoState.serializer(), text)
    }.getOrNull()

    /** Called at midnight and when the app opens: backs up if one is due. */
    suspend fun maybeRun(context: Context) {
        val s = Store.current(context)
        if (s.autoBackup == "off" || s.backupUri == null) return
        val every = if (s.autoBackup == "daily") 1 else 7
        val today = Rules.today()
        if (today - s.lastBackup < every) return
        if (write(context, s)) Store.update(context) { it.copy(lastBackup = today) }
    }
}
