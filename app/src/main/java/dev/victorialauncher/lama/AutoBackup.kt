// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A dated copy of the settings every week, in a folder picked once and for all. */
object AutoBackup {
    private const val PREFIX = "LamaLauncher-auto-"
    private const val KEEP = 5
    private const val EVERY_MS = 7 * 24 * 3_600_000L
    private const val STORE = "lama_backup"

    fun folder(context: Context): Uri? =
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getString("folder", null)?.let(Uri::parse)
            // Taken back in the system's settings, or the folder is gone.
            ?.takeIf { uri -> context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission } }

    fun lastAt(context: Context): Long =
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getLong("at", 0L)

    fun choose(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
            .putString("folder", uri.toString()).putLong("at", 0L).apply()
    }

    fun stop(context: Context) {
        folder(context)?.let { uri ->
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().remove("folder").apply()
    }

    fun isDue(context: Context): Boolean =
        folder(context) != null && System.currentTimeMillis() - lastAt(context) !in 0 until EVERY_MS

    /** True once the copy has been written and read back the same. */
    suspend fun run(context: Context, json: suspend () -> String): Boolean {
        val tree = folder(context) ?: return false
        val bytes = json().toByteArray()
        return withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                val day = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
                val file = DocumentsContract.createDocument(resolver, root, "application/json", "$PREFIX$day.json")
                    ?: return@runCatching false
                resolver.openOutputStream(file, "wt")?.use { it.write(bytes) } ?: return@runCatching false
                val written = resolver.openInputStream(file)?.use { it.readBytes() }
                if (written == null || !written.contentEquals(bytes)) return@runCatching false
                context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
                    .putLong("at", System.currentTimeMillis()).apply()
                // Only now that the new one is known to be good, and only ever its own files.
                runCatching { trim(context, tree) }
                true
            }.getOrDefault(false)
        }
    }

    private fun trim(context: Context, tree: Uri) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val ours = context.contentResolver.query(children, columns, null, null, null)?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val name = c.getString(1) ?: continue
                    if (name.startsWith(PREFIX) && name.endsWith(".json")) add(name to c.getString(0))
                }
            }
        }.orEmpty()
        ours.sortedByDescending { it.first }.drop(KEEP).forEach { (_, id) ->
            runCatching {
                DocumentsContract.deleteDocument(context.contentResolver, DocumentsContract.buildDocumentUriUsingTree(tree, id))
            }
        }
    }
}
