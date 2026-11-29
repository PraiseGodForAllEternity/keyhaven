// SPDX-License-Identifier: GPL-3.0-only
package io.github.praisegodforalleternity.keyhaven.gifs

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Minimal KLIPY GIF API client (https://docs.klipy.com).
 *
 * Privacy: no customer_id is ever sent, so KLIPY can't link searches to a person or device.
 * Requests go straight from this phone to KLIPY, as KLIPY's integration rules require.
 */
class KlipyClient(private val apiKey: String, private val contentFilter: String) {

    data class Media(val url: String, val width: Int, val height: Int, val size: Long)

    data class Gif(val slug: String, val title: String, val preview: Media?, val full: Media?)

    data class Page(val gifs: List<Gif>, val hasNext: Boolean)

    data class Category(val name: String, val query: String, val previewUrl: String?)

    fun trending(page: Int): Page =
        parsePage(get("gifs/trending", mapOf("page" to page.toString(), "per_page" to PER_PAGE.toString(),
            "locale" to country(), "content_filter" to contentFilter)))

    fun search(query: String, page: Int): Page =
        parsePage(get("gifs/search", mapOf("q" to query, "page" to page.toString(), "per_page" to PER_PAGE.toString(),
            "locale" to country(), "content_filter" to contentFilter)))

    fun items(slugs: List<String>): List<Gif> {
        if (slugs.isEmpty()) return emptyList()
        val data = get("gifs/items", mapOf("slugs" to slugs.joinToString(","))).optJSONObject("data")
        return parseGifs(data?.optJSONArray("data"))
    }

    fun categories(): List<Category> {
        val data = get("gifs/categories", mapOf("locale" to languageAndCountry())).optJSONObject("data")
        val arr = data?.optJSONArray("categories") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val c = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = c.optString("category").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Category(name, c.optString("query", name), c.optString("preview_url").takeIf { it.isNotBlank() })
        }
    }

    /** Tells KLIPY a GIF was shared (helps their ranking). Sends only the GIF id and search words. */
    fun registerShare(slug: String, query: String?) {
        val body = JSONObject().apply { if (!query.isNullOrBlank()) put("q", query) }.toString()
        request("POST", url("gifs/share/${enc(slug)}", emptyMap()), body)
    }

    private fun parsePage(json: JSONObject): Page {
        val data = json.optJSONObject("data") ?: return Page(emptyList(), false)
        return Page(parseGifs(data.optJSONArray("data")), data.optBoolean("has_next", false))
    }

    private fun parseGifs(arr: JSONArray?): List<Gif> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            if (o.optString("type") == "ad") return@mapNotNull null // ads are off for our key; never show them anyway
            val slug = o.optString("slug").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val file = o.optJSONObject("file") ?: return@mapNotNull null
            Gif(slug, o.optString("title"), pickPreview(file), pickFull(file))
        }
    }

    /** Small animated preview for the picker grid. */
    private fun pickPreview(file: JSONObject): Media? =
        media(file, "sm", "webp") ?: media(file, "sm", "gif") ?: media(file, "xs", "gif") ?: media(file, "sm", "jpg")

    /** The GIF that gets sent: medium quality, falling back to smaller if it's huge. */
    private fun pickFull(file: JSONObject): Media? {
        val md = media(file, "md", "gif")
        if (md != null && md.size in 1..MAX_SEND_BYTES) return md
        return media(file, "sm", "gif") ?: md ?: media(file, "hd", "gif")
    }

    private fun media(file: JSONObject, size: String, format: String): Media? {
        val m = file.optJSONObject(size)?.optJSONObject(format) ?: return null
        val url = m.optString("url").takeIf { it.startsWith("https://") } ?: return null
        return Media(url, m.optInt("width"), m.optInt("height"), m.optLong("size"))
    }

    private fun get(path: String, params: Map<String, String>): JSONObject =
        JSONObject(request("GET", url(path, params), null))

    private fun url(path: String, params: Map<String, String>): URL {
        val query = params.filterValues { it.isNotBlank() }.entries.joinToString("&") {
            // the slugs list is comma separated; KLIPY expects literal commas, not %2C
            val value = if (it.key == "slugs") it.value.split(',').joinToString(",") { s -> enc(s) } else enc(it.value)
            "${enc(it.key)}=$value"
        }
        return URL("$BASE/api/v1/${enc(apiKey)}/$path" + if (query.isEmpty()) "" else "?$query")
    }

    private fun request(method: String, url: URL, body: String?): String {
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "KeyhavenGifs")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                // show KLIPY's own explanation, e.g. "The provided API key is invalid."
                val message = try {
                    val err = JSONObject(conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "{}").optJSONObject("errors")
                    err?.optJSONArray("message")?.optString(0)?.takeIf { it.isNotBlank() }
                } catch (_: Exception) { null }
                throw IOException(if (message != null) "$message (HTTP $code)" else "HTTP $code")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val BASE = "https://api.klipy.com"
        private const val PER_PAGE = 24
        private const val TIMEOUT_MS = 15_000
        private const val MAX_SEND_BYTES = 6L * 1024 * 1024
        private const val MAX_MEDIA_BYTES = 12L * 1024 * 1024

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        private fun country() = Locale.getDefault().country.lowercase(Locale.ROOT)
        private fun languageAndCountry(): String {
            val l = Locale.getDefault()
            return if (l.country.isBlank()) l.language else "${l.language}_${l.country}"
        }

        /** Downloads a KLIPY media file (only https URLs from KLIPY's own hosts). */
        private fun isKlipyHttps(u: URL) = u.protocol == "https" && (u.host == "klipy.com" || u.host.endsWith(".klipy.com"))

        fun download(url: String, target: File) {
            val u = URL(url)
            require(isKlipyHttps(u)) { "unexpected media host" }
            val conn = u.openConnection() as HttpURLConnection
            var tmp: File? = null
            try {
                conn.connectTimeout = TIMEOUT_MS
                conn.readTimeout = TIMEOUT_MS
                if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
                // redirects are followed automatically; make sure we still ended up at KLIPY
                if (!isKlipyHttps(conn.url)) throw IOException("redirected to unexpected host")
                if (conn.contentLength > MAX_MEDIA_BYTES) throw IOException("file too large") // contentLengthLong needs API 24
                // unique temp file, so two downloads of the same GIF can't corrupt each other
                val part = File.createTempFile(target.name, ".part", target.parentFile)
                tmp = part
                conn.inputStream.use { input ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_MEDIA_BYTES) throw IOException("file too large")
                            out.write(buf, 0, n)
                        }
                    }
                }
                if (!part.renameTo(target) && !target.exists()) throw IOException("could not save file")
            } finally {
                tmp?.takeIf { it.exists() }?.delete()
                conn.disconnect()
            }
        }
    }
}
