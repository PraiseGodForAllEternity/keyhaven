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
 * While on: the Code layout (Esc, Tab, Ctrl, Alt, arrows + a symbol on every letter), the number row,
 * and no autocorrect, auto-capitals, auto-spacing or word learning (see SettingsValues).
 */
object CodeMode {
    const val PREF = "keyhaven_code_mode"
    /** main layout used for the alphabet keyboard while Code mode is on (assets/layouts/main) */
    const val LAYOUT = "keyhaven_code"

    fun isOn(prefs: SharedPreferences) = prefs.getBoolean(PREF, false)

    fun toggle(context: Context) {
        val on = !isOn(context.prefs())
        context.prefs().edit { putBoolean(PREF, on) }
        // the layout and settings change: rebuild keyboards from scratch
        KeyboardLayoutSet.onKeyboardThemeChanged()
        if (context is LatinIME) context.reloadKeyboardInPlace() // keeps the keyboard on screen
        else KeyboardSwitcher.getInstance().setThemeNeedsReload()
        Toast.makeText(context, if (on) R.string.code_mode_on else R.string.code_mode_off, Toast.LENGTH_SHORT).show()
    }
}
