// SPDX-License-Identifier: GPL-3.0-only
package io.github.praisegodforalleternity.keyhaven.gifs

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * The bridge between the Keyhaven keyboard (no internet) and KLIPY.
 *
 * content://AUTHORITY/status                    -> configured (1/0)
 * content://AUTHORITY/trending?page=N           -> GIF rows
 * content://AUTHORITY/search?q=WORDS&page=N     -> GIF rows
 * content://AUTHORITY/items?slugs=a,b           -> GIF rows (for the keyboard's local recents/favorites)
 * content://AUTHORITY/categories                -> category rows
 * openFile content://AUTHORITY/media/preview/SLUG | media/full/SLUG | media/category/INDEX
 * call("share", SLUG, extras{q})                -> tells KLIPY the GIF was sent
 *
 * Only the Keyhaven keyboard, signed with the same key as this add-on, may call it.
 */
class GifProvider : ContentProvider() {

    /** details of GIFs we've shown, kept across restarts so Recent and Favorites always load */
    private val known by lazy { GifMetaStore(context!!) }
    @Volatile private var categories: List<KlipyClient.Category> = emptyList()

    override fun onCreate() = true

    private fun client(): KlipyClient? {
        val ctx = context ?: return null
        val key = AddonPrefs.apiKey(ctx) ?: return null
        return KlipyClient(key, AddonPrefs.contentFilter(ctx))
    }

    /** Rejects every caller except the Keyhaven keyboard signed with our own key. */
    private fun enforceCaller() {
        val ctx = context ?: throw SecurityException("no context")
        val caller = callingPackage ?: throw SecurityException("unknown caller")
        if (caller !in ALLOWED_CALLERS)
            throw SecurityException("caller not allowed")
        if (ctx.packageManager.checkSignatures(caller, ctx.packageName) != PackageManager.SIGNATURE_MATCH)
            throw SecurityException("caller not signed with the same key")
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        enforceCaller()
        val ctx = context!!
        if (uri.pathSegments.firstOrNull() == "status")
            return MatrixCursor(arrayOf(COL_CONFIGURED)).apply { addRow(arrayOf<Any?>(if (AddonPrefs.apiKey(ctx) != null) 1 else 0)) }

        val client = client() ?: return errorCursor("not_configured")
        return try {
            when (uri.pathSegments.firstOrNull()) {
                "trending" -> gifCursor(client.trending(uri.page()))
                "search" -> {
                    val q = uri.getQueryParameter("q")?.trim().orEmpty()
                    if (q.isEmpty()) gifCursor(client.trending(uri.page())) else gifCursor(client.search(q, uri.page()))
                }
                "items" -> {
                    val slugs = uri.getQueryParameter("slugs").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(50)
                    // answer from remembered details; only ask KLIPY about GIFs we've never seen
                    val missing = slugs.filter { known.get(it) == null }
                    val fetched = if (missing.isEmpty()) emptyList() else
                        try { client.items(missing) } catch (_: Exception) { emptyList() }
                    known.putAll(fetched)
                    gifCursor(KlipyClient.Page(slugs.mapNotNull { known.get(it) }, false))
                }
                "categories" -> {
                    val list = client.categories()
                    categories = list
                    MatrixCursor(arrayOf(COL_NAME, COL_QUERY, COL_PREVIEW_URI)).apply {
                        list.forEachIndexed { i, c ->
                            addRow(arrayOf<Any?>(c.name, c.query, if (c.previewUrl != null) mediaUri("category", i.toString()).toString() else null))
                        }
                    }
                }
                else -> null
            }
        } catch (e: Exception) {
            errorCursor(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun gifCursor(page: KlipyClient.Page): Cursor {
        val c = MatrixCursor(arrayOf(COL_SLUG, COL_TITLE, COL_PREVIEW_URI, COL_FULL_URI, COL_URL, COL_WIDTH, COL_HEIGHT, COL_HAS_NEXT))
        known.putAll(page.gifs.filter { it.preview != null })
        for (g in page.gifs) {
            val preview = g.preview ?: continue
            c.addRow(arrayOf<Any?>(g.slug, g.title, mediaUri("preview", g.slug).toString(), mediaUri("full", g.slug).toString(),
                g.full?.url, preview.width, preview.height, if (page.hasNext) 1 else 0))
        }
        return c
    }

    private fun errorCursor(message: String) = MatrixCursor(arrayOf(COL_ERROR)).apply { addRow(arrayOf<Any?>(message)) }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        enforceCaller()
        if (mode != "r") throw SecurityException("read only")
        val ctx = context!!
        val seg = uri.pathSegments
        if (seg.size != 3 || seg[0] != "media") throw FileNotFoundException(uri.toString())
        val kind = seg[1]
        val id = seg[2]
        val url: String = when (kind) {
            "category" -> categories.getOrNull(id.toIntOrNull() ?: -1)?.previewUrl
            "preview" -> gif(id)?.preview?.url
            "full" -> gif(id)?.full?.url
            else -> null
        } ?: throw FileNotFoundException(uri.toString())
        val file = cachedFile(ctx, kind, id, url)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String? {
        // other apps must not be able to probe which GIFs the user has looked at
        try { enforceCaller() } catch (_: SecurityException) { return null }
        val seg = uri.pathSegments
        if (seg.size != 3 || seg[0] != "media") return null
        val url = when (seg[1]) {
            "preview" -> known.get(seg[2])?.preview?.url
            "full" -> known.get(seg[2])?.full?.url
            else -> categories.getOrNull(seg[2].toIntOrNull() ?: -1)?.previewUrl
        } ?: return null
        return mimeFor(url)
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        enforceCaller()
        if (method == "share" && !arg.isNullOrBlank()) {
            try { client()?.registerShare(arg, extras?.getString("q")) } catch (_: Exception) { }
        }
        return null
    }

    private fun gif(slug: String): KlipyClient.Gif? = known.get(slug) ?: try {
        client()?.items(listOf(slug))?.firstOrNull()?.also { known.putAll(listOf(it)) }
    } catch (_: Exception) { null }

    /**
     * KLIPY asks integrations not to keep copies of their media. Files are downloaded only to show
     * or send them and are deleted after [MAX_AGE_MS].
     */
    private fun cachedFile(ctx: Context, kind: String, id: String, url: String): File {
        val dir = File(ctx.cacheDir, "klipy").apply { mkdirs() }
        prune(dir)
        val safeId = id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
        val ext = url.substringAfterLast('/').substringBefore('?').substringAfterLast('.', "bin")
            .filter { it.isLetterOrDigit() }.take(5).ifEmpty { "bin" }
        val file = File(dir, "$kind-$safeId.$ext")
        if (!file.exists() || file.length() == 0L) KlipyClient.download(url, file)
        return file
    }

    private fun prune(dir: File) {
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        dir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
    }

    private fun Uri.page() = (getQueryParameter("page")?.toIntOrNull() ?: 1).coerceAtLeast(1)

    private fun mediaUri(kind: String, id: String): Uri =
        Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("media").appendPath(kind).appendPath(id).build()

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        const val AUTHORITY = "io.github.praisegodforalleternity.keyhaven.gifs.provider"
        private val ALLOWED_CALLERS = setOf(
            "io.github.praisegodforalleternity.keyhaven",
            "io.github.praisegodforalleternity.keyhaven.debug",
        )
        private const val MAX_AGE_MS = 60L * 60 * 1000

        const val COL_CONFIGURED = "configured"
        const val COL_ERROR = "error"
        const val COL_SLUG = "slug"
        const val COL_TITLE = "title"
        const val COL_PREVIEW_URI = "preview_uri"
        const val COL_FULL_URI = "full_uri"
        const val COL_URL = "url"
        const val COL_WIDTH = "width"
        const val COL_HEIGHT = "height"
        const val COL_HAS_NEXT = "has_next"
        const val COL_NAME = "name"
        const val COL_QUERY = "query"

        fun mimeFor(url: String) = when (url.substringAfterLast('.').substringBefore('?').lowercase()) {
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "jpg", "jpeg" -> "image/jpeg"
            "mp4" -> "video/mp4"
            else -> "application/octet-stream"
        }
    }
}
