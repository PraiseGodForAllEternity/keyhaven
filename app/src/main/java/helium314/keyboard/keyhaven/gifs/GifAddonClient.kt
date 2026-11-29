// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.gifs

import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import helium314.keyboard.latin.utils.Log
import java.io.File
import java.io.InputStream

/**
 * Talks to the Keyhaven GIF add-on (a separate app, the only Keyhaven part with internet access).
 * The keyboard never goes online itself: it asks the add-on, and the add-on asks KLIPY.
 * What the add-on receives from here: GIF search words, GIF ids and page numbers. Nothing else.
 */
object GifAddonClient {
    private const val TAG = "GifAddonClient"
    const val ADDON_PACKAGE = "io.github.praisegodforalleternity.keyhaven.gifs"
    private const val AUTHORITY = "$ADDON_PACKAGE.provider"
    const val SETUP_ACTION = "$ADDON_PACKAGE.SETUP"
    const val DOWNLOAD_PAGE = "https://github.com/PraiseGodForAllEternity/keyhaven/releases"
    private const val SENT_DIR = "gifs" // must match res/xml/clipboard_provider_path.xml
    private const val SENT_MAX_AGE_MS = 60L * 60 * 1000
    private const val MAX_PREVIEW_BYTES = 4L * 1024 * 1024
    private const val MAX_SEND_BYTES = 12L * 1024 * 1024

    enum class Status { NOT_INSTALLED, WRONG_SIGNATURE, NOT_CONFIGURED, READY }

    data class Gif(
        val slug: String, val title: String, val previewUri: Uri, val fullUri: Uri,
        val url: String?, val width: Int, val height: Int,
    )

    data class Page(val gifs: List<Gif>, val hasNext: Boolean, val error: String?)

    data class Category(val name: String, val query: String, val previewUri: Uri?)

    private fun uri(path: String, vararg params: Pair<String, String>): Uri =
        Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(path).apply {
            params.forEach { appendQueryParameter(it.first, it.second) }
        }.build()

    /**
     * True only if the app answering for the add-on's address really is our add-on, signed with the
     * same key as this keyboard. Without this, an impostor app installed under the add-on's name would
     * receive GIF searches and could hand back arbitrary files.
     */
    private fun isTrustedAddon(context: Context): Boolean {
        val pm = context.packageManager
        val owner = try { pm.resolveContentProvider(AUTHORITY, 0)?.packageName } catch (_: Exception) { null }
        return owner == ADDON_PACKAGE && pm.checkSignatures(ADDON_PACKAGE, context.packageName) == PackageManager.SIGNATURE_MATCH
    }

    /** Media links must point back into the add-on, never at other apps' (or our own) files. */
    private fun isAddonUri(uri: Uri?) = uri != null && uri.scheme == "content" && uri.authority == AUTHORITY

    fun status(context: Context): Status {
        try {
            context.packageManager.getPackageInfo(ADDON_PACKAGE, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return Status.NOT_INSTALLED
        }
        if (!isTrustedAddon(context)) return Status.WRONG_SIGNATURE
        return try {
            context.contentResolver.query(uri("status"), null, null, null, null)?.use { c ->
                if (c.moveToFirst() && c.getInt(0) == 1) Status.READY else Status.NOT_CONFIGURED
            } ?: Status.NOT_INSTALLED
        } catch (e: SecurityException) {
            Log.w(TAG, "GIF add-on refused us", e)
            Status.WRONG_SIGNATURE
        }
    }

    fun trending(context: Context, page: Int) = queryGifs(context, uri("trending", "page" to page.toString()))

    fun search(context: Context, query: String, page: Int) =
        queryGifs(context, uri("search", "q" to query, "page" to page.toString()))

    /** Looks up GIFs by id, for the keyboard's own recents and favorites lists. Keeps the given order. */
    fun items(context: Context, slugs: List<String>): Page {
        if (slugs.isEmpty()) return Page(emptyList(), false, null)
        val page = queryGifs(context, uri("items", "slugs" to slugs.joinToString(",")))
        val bySlug = page.gifs.associateBy { it.slug }
        return page.copy(gifs = slugs.mapNotNull { bySlug[it] }, hasNext = false)
    }

    fun categories(context: Context): List<Category> = if (!isTrustedAddon(context)) emptyList() else try {
        context.contentResolver.query(uri("categories"), null, null, null, null)?.use { c ->
            if (c.getColumnIndex("error") >= 0) return emptyList()
            val name = c.getColumnIndexOrThrow("name")
            val query = c.getColumnIndexOrThrow("query")
            val preview = c.getColumnIndexOrThrow("preview_uri")
            buildList {
                while (c.moveToNext()) add(Category(c.getString(name), c.getString(query),
                    c.getString(preview)?.let(Uri::parse)?.takeIf(::isAddonUri)))
            }
        } ?: emptyList()
    } catch (e: Exception) {
        Log.w(TAG, "categories failed", e)
        emptyList()
    }

    private fun queryGifs(context: Context, uri: Uri): Page = if (!isTrustedAddon(context))
        Page(emptyList(), false, "GIF add-on not trusted")
    else try {
        context.contentResolver.query(uri, null, null, null, null)?.use { readGifs(it) }
            ?: Page(emptyList(), false, "GIF add-on not available")
    } catch (e: Exception) {
        Log.w(TAG, "GIF query failed", e)
        Page(emptyList(), false, e.message ?: e.javaClass.simpleName)
    }

    private fun readGifs(c: Cursor): Page {
        val errorCol = c.getColumnIndex("error")
        if (errorCol >= 0) return Page(emptyList(), false, if (c.moveToFirst()) c.getString(errorCol) else "error")
        val slug = c.getColumnIndexOrThrow("slug")
        val title = c.getColumnIndexOrThrow("title")
        val preview = c.getColumnIndexOrThrow("preview_uri")
        val full = c.getColumnIndexOrThrow("full_uri")
        val url = c.getColumnIndexOrThrow("url")
        val width = c.getColumnIndexOrThrow("width")
        val height = c.getColumnIndexOrThrow("height")
        val hasNext = c.getColumnIndexOrThrow("has_next")
        var next = false
        val gifs = buildList {
            while (c.moveToNext()) {
                next = c.getInt(hasNext) == 1
                val previewUri = c.getString(preview)?.let(Uri::parse)
                val fullUri = c.getString(full)?.let(Uri::parse)
                val id = c.getString(slug)
                if (id.isNullOrBlank() || !isAddonUri(previewUri) || !isAddonUri(fullUri)) continue
                // the link is only ever copied as text (when an app doesn't accept GIFs); keep it to https
                val link = c.getString(url)?.takeIf { it.startsWith("https://") }
                add(Gif(id, c.getString(title) ?: "", previewUri!!, fullUri!!, link, c.getInt(width), c.getInt(height)))
            }
        }
        return Page(gifs, next, null)
    }

    /** Reads a preview image, at most [MAX_PREVIEW_BYTES]. */
    fun readPreview(context: Context, uri: Uri): ByteArray? {
        if (!isAddonUri(uri) || !isTrustedAddon(context)) return null
        return try {
            context.contentResolver.openInputStream(uri)?.use { readLimited(it, MAX_PREVIEW_BYTES) }
        } catch (e: Exception) {
            Log.w(TAG, "preview failed", e)
            null
        }
    }

    /** Reads a whole stream, or returns null if it's bigger than [limit]. */
    private fun readLimited(input: InputStream, limit: Long): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > limit) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /**
     * Copies the GIF to send into the keyboard's own storage, so it can be handed to the chat app.
     * Old copies are deleted after an hour (KLIPY asks integrations not to keep media).
     */
    fun fetchForSending(context: Context, gif: Gif): File {
        require(isAddonUri(gif.fullUri) && isTrustedAddon(context)) { "GIF add-on not trusted" }
        val dir = File(context.filesDir, SENT_DIR).apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - SENT_MAX_AGE_MS
        dir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
        val safe = gif.slug.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
        val file = File(dir, "$safe.gif")
        val bytes = context.contentResolver.openInputStream(gif.fullUri)?.use { readLimited(it, MAX_SEND_BYTES) }
            ?: error("GIF missing or too large")
        file.writeBytes(bytes)
        return file
    }

    /** Lets KLIPY know a GIF was sent (improves their ranking). Sends only the GIF id and search words. */
    fun registerShare(context: Context, gif: Gif, query: String?) {
        if (!isTrustedAddon(context)) return
        try {
            context.contentResolver.call(Uri.parse("content://$AUTHORITY"), "share", gif.slug,
                Bundle().apply { if (!query.isNullOrBlank()) putString("q", query) })
        } catch (e: Exception) {
            Log.w(TAG, "share report failed", e)
        }
    }

    fun sentDir(context: Context) = File(context.filesDir, SENT_DIR)
}
