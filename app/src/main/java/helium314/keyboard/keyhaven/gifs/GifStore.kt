// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.gifs

import android.content.Context
import androidx.core.content.edit
import helium314.keyboard.latin.utils.prefs

/**
 * Recent and favorite GIFs, stored on the phone as GIF ids only (no images are kept, as KLIPY asks).
 * The images are fetched through the add-on when the lists are shown.
 */
object GifStore {
    private const val PREF_RECENT = "keyhaven_gif_recent"
    private const val PREF_FAVORITES = "keyhaven_gif_favorites"
    private const val MAX_RECENT = 32
    private const val MAX_FAVORITES = 50

    private fun read(context: Context, key: String): List<String> =
        context.prefs().getString(key, "").orEmpty().split(',').filter { it.isNotBlank() }

    private fun write(context: Context, key: String, list: List<String>) =
        context.prefs().edit { putString(key, list.joinToString(",")) }

    fun recent(context: Context) = read(context, PREF_RECENT)
    fun favorites(context: Context) = read(context, PREF_FAVORITES)

    fun addRecent(context: Context, slug: String) =
        write(context, PREF_RECENT, (listOf(slug) + recent(context).filter { it != slug }).take(MAX_RECENT))

    /** Returns true if the GIF is now a favorite. */
    fun toggleFavorite(context: Context, slug: String): Boolean {
        val favs = favorites(context)
        return if (slug in favs) {
            write(context, PREF_FAVORITES, favs - slug); false
        } else {
            write(context, PREF_FAVORITES, (listOf(slug) + favs).take(MAX_FAVORITES)); true
        }
    }
}
