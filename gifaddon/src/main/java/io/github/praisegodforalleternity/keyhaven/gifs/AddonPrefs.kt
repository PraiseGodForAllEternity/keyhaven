// SPDX-License-Identifier: GPL-3.0-only
package io.github.praisegodforalleternity.keyhaven.gifs

import android.content.Context

/** The add-on's own settings, stored privately on the phone (backups are off for this app). */
object AddonPrefs {
    private const val FILE = "gif_addon"
    private const val KEY_API_KEY = "klipy_api_key"
    private const val KEY_FILTER = "content_filter"
    val FILTERS = listOf("off", "low", "medium", "high")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun apiKey(ctx: Context): String? = prefs(ctx).getString(KEY_API_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun contentFilter(ctx: Context): String = prefs(ctx).getString(KEY_FILTER, "medium")?.takeIf { it in FILTERS } ?: "medium"

    fun save(ctx: Context, apiKey: String, filter: String) {
        prefs(ctx).edit().putString(KEY_API_KEY, apiKey.trim()).putString(KEY_FILTER, filter).apply()
    }
}
