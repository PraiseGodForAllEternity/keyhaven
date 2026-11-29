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

    /**
     * Key baked into release builds from a GitHub secret, so GIFs work without setup.
     * Empty in source code and in builds without the secret (e.g. F-Droid).
     */
    val builtInKey: String? get() = BuildConfig.BUILT_IN_KLIPY_KEY.takeIf { it.isNotBlank() }

    /** A key the user typed in themselves, if any. */
    fun userKey(ctx: Context): String? = prefs(ctx).getString(KEY_API_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

    /** The key to use: the user's own if they entered one, otherwise the built-in one. */
    fun apiKey(ctx: Context): String? = userKey(ctx) ?: builtInKey

    fun contentFilter(ctx: Context): String = prefs(ctx).getString(KEY_FILTER, "medium")?.takeIf { it in FILTERS } ?: "medium"

    /** Saves settings. A blank key removes the user's own key (falling back to the built-in one, if any). */
    fun save(ctx: Context, apiKey: String, filter: String) {
        val e = prefs(ctx).edit().putString(KEY_FILTER, filter)
        if (apiKey.isBlank()) e.remove(KEY_API_KEY) else e.putString(KEY_API_KEY, apiKey.trim())
        e.apply()
    }
}
