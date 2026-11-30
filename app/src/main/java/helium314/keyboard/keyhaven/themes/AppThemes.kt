// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Per-app themes: a different theme while typing in a chosen app (for example a terminal theme in Termux).
 * Only the app's package name is used, read from the text field like Code mode does; stored on the phone.
 */
object AppThemes {
    const val PREF = "keyhaven_app_themes"
    private val serializer = MapSerializer(String.serializer(), String.serializer())
    private val json = Json { ignoreUnknownKeys = true }

    /** app the keyboard is typing in right now */
    @Volatile var currentPackage: String? = null
        private set
    private var lastResolved: String? = null

    /** package name to theme name (a classic theme name, or [KeyhavenThemes.PREFIX] + id) */
    fun load(prefs: SharedPreferences): Map<String, String> =
        prefs.getString(PREF, null)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() } ?: emptyMap()

    fun set(prefs: SharedPreferences, packageName: String, themeName: String?) {
        val map = load(prefs).toMutableMap()
        if (themeName == null) map.remove(packageName) else map[packageName] = themeName
        prefs.edit { putString(PREF, json.encodeToString(serializer, map)) }
    }

    /** theme name for the current app, or null to use the normal (day/night) theme */
    fun override(prefs: SharedPreferences): String? = currentPackage?.let { load(prefs)[it] }

    /** Called when typing starts in a text field. Returns true if the theme changes because of the app. */
    fun onStartInput(prefs: SharedPreferences, packageName: String?): Boolean {
        currentPackage = packageName
        val resolved = override(prefs)
        val changed = resolved != lastResolved
        lastResolved = resolved
        return changed
    }
}
