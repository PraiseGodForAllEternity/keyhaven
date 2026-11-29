// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs

/**
 * Keyhaven Code mode: a keyboard for writing code.
 * While on: the Code layout (Esc, Tab, Ctrl, Alt, arrows, Del + a symbol on every letter), the number row,
 * and no autocorrect, auto-capitals, auto-spacing or word learning (see SettingsValues).
 * It's on when switched on by hand, or by itself while typing in a coding app (see [onStartInput]).
 */
object CodeMode {
    const val PREF = "keyhaven_code_mode"
    const val PREF_AUTO_APPS = "keyhaven_code_auto_apps"
    const val PREF_EXTRA_APPS = "keyhaven_code_extra_apps"
    const val PREF_AUTO_CLOSE = "keyhaven_code_auto_close"
    /** main layout used for the alphabet keyboard while Code mode is on (assets/layouts/main) */
    const val LAYOUT = "keyhaven_code"

    /** coding apps where Code mode turns on by itself (package name to display name) */
    val KNOWN_APPS = linkedMapOf(
        "com.termux" to "Termux",
        "com.foxdebug.acode" to "Acode",
        "com.foxdebug.acodefree" to "Acode",
        "ru.iiec.pydroid3" to "Pydroid 3",
        "ru.iiec.jvdroid" to "Jvdroid",
        "ru.iiec.cxxdroid" to "Cxxdroid",
        "io.spck" to "Spck Editor",
        "com.blacksquircle.ui" to "Squircle CE",
        "com.rhmsoft.code" to "Code Editor",
        "com.rhmsoft.edit" to "QuickEdit",
        "com.rhmsoft.edit.pro" to "QuickEdit Pro",
        "com.paprbit.dcoder" to "Dcoder",
        "com.aide.ui" to "AIDE",
        "org.connectbot" to "ConnectBot",
        "com.sonelli.juicessh" to "JuiceSSH",
        "com.server.auditor.ssh.client" to "Termius",
    )

    /** on because the current app is a coding app */
    @Volatile private var autoActive = false
    /** package where the user switched Code mode off by hand, so it doesn't come back on there right away */
    private var suppressedFor: String? = null
    private var currentPackage: String? = null

    fun isOn(prefs: SharedPreferences) = autoActive || prefs.getBoolean(PREF, false)

    fun autoAppsEnabled(prefs: SharedPreferences) = prefs.getBoolean(PREF_AUTO_APPS, true)

    fun extraApps(prefs: SharedPreferences): Set<String> = parsePackages(prefs.getString(PREF_EXTRA_APPS, "").orEmpty())

    /** Splits a comma/space separated list into valid-looking package names. */
    fun parsePackages(text: String): Set<String> = text.split(',', ' ', '\n', ';')
        .map { it.trim() }
        .filter { it.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")) }
        .toSet()

    fun isCodingApp(prefs: SharedPreferences, packageName: String?): Boolean =
        packageName != null && (packageName in KNOWN_APPS || packageName in extraApps(prefs))

    /** Called when typing starts in a text field. Returns true if Code mode turned on or off. */
    fun onStartInput(context: Context, packageName: String?): Boolean {
        val prefs = context.prefs()
        val before = isOn(prefs)
        if (packageName != currentPackage) {
            currentPackage = packageName
            if (packageName != suppressedFor) suppressedFor = null
        }
        autoActive = autoAppsEnabled(prefs) && isCodingApp(prefs, packageName) && suppressedFor != packageName
        return before != isOn(prefs)
    }

    fun toggle(context: Context) {
        val prefs = context.prefs()
        val on = !isOn(prefs)
        if (on) {
            if (autoAppsEnabled(prefs) && isCodingApp(prefs, currentPackage)) {
                // back on in a coding app: just undo the override for this app
                suppressedFor = null
                autoActive = true
            } else prefs.edit { putBoolean(PREF, true) }
        } else {
            prefs.edit { putBoolean(PREF, false) }
            if (autoActive) {
                autoActive = false
                suppressedFor = currentPackage
            }
        }
        // the layout and settings change: rebuild keyboards from scratch
        KeyboardLayoutSet.onKeyboardThemeChanged()
        if (context is LatinIME) context.reloadKeyboardInPlace() // keeps the keyboard on screen
        else KeyboardSwitcher.getInstance().setThemeNeedsReload()
        Toast.makeText(context, if (on) R.string.code_mode_on else R.string.code_mode_off, Toast.LENGTH_SHORT).show()
    }
}
