// SPDX-License-Identifier: GPL-3.0-only
package io.github.praisegodforalleternity.keyhaven.gifs

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * Remembers the details (id, title, media URLs and sizes) of GIFs the add-on has shown, so the
 * keyboard's Recent and Favorites lists load without asking KLIPY again. No images are stored,
 * only KLIPY's URLs, which are loaded straight from KLIPY when shown (as KLIPY requires).
 */
class GifMetaStore(context: Context) {
    private val file = File(context.filesDir, "known_gifs.json")
    private val io = Executors.newSingleThreadExecutor()
    // access-ordered, so the least recently used entries are dropped first
    private val map = object : LinkedHashMap<String, KlipyClient.Gif>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, KlipyClient.Gif>?) = size > MAX_ENTRIES
    }
    @Volatile private var loaded = false
    @Volatile private var dirty = false

    @Synchronized
    fun get(slug: String): KlipyClient.Gif? { load(); return map[slug] }

    @Synchronized
    fun putAll(gifs: List<KlipyClient.Gif>) {
        if (gifs.isEmpty()) return
        load()
        gifs.forEach { map[it.slug] = it }
        dirty = true
        scheduleSave()
    }

    private fun load() {
        if (loaded) return
        loaded = true
        try {
            if (!file.exists()) return
            val root = JSONObject(file.readText())
            root.keys().forEach { slug ->
                root.optJSONObject(slug)?.let { o -> fromJson(slug, o)?.let { map[slug] = it } }
            }
        } catch (_: Exception) {
            map.clear()
        }
    }

    private fun scheduleSave() {
        io.execute {
            val text = synchronized(this) {
                if (!dirty) return@execute
                dirty = false
                JSONObject().apply { map.forEach { (slug, g) -> put(slug, toJson(g)) } }.toString()
            }
            try {
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(text)
                tmp.renameTo(file)
            } catch (_: Exception) { }
        }
    }

    companion object {
        private const val MAX_ENTRIES = 600

        private fun mediaJson(m: KlipyClient.Media?) = m?.let {
            JSONObject().put("url", it.url).put("w", it.width).put("h", it.height).put("s", it.size)
        }

        private fun media(o: JSONObject?): KlipyClient.Media? {
            if (o == null) return null
            val url = o.optString("url").takeIf { u -> u.startsWith("https://") } ?: return null
            return KlipyClient.Media(url, o.optInt("w"), o.optInt("h"), o.optLong("s"))
        }

        private fun toJson(g: KlipyClient.Gif) = JSONObject().put("t", g.title)
            .put("p", mediaJson(g.preview)).put("f", mediaJson(g.full))

        private fun fromJson(slug: String, o: JSONObject): KlipyClient.Gif? {
            val preview = media(o.optJSONObject("p")) ?: return null
            return KlipyClient.Gif(slug, o.optString("t"), preview, media(o.optJSONObject("f")))
        }
    }
}
