// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import helium314.keyboard.latin.RichInputConnection
import helium314.keyboard.latin.settings.SettingsValues

/**
 * Code mode editing helpers: closing brackets and quotes like a code editor.
 * - Typing ( [ { or " also inserts the closing character, with the cursor in between.
 * - Typing that closing character right before one Keyhaven inserted steps over it.
 * - Backspace between an empty pair Keyhaven inserted removes both.
 * Only active in Code mode with the "Close brackets and quotes" setting on.
 */
object CodeEditing {
    private val PAIRS = mapOf('(' to ')', '[' to ']', '{' to '}', '"' to '"')
    private val CLOSERS = PAIRS.values.toSet()

    /** closing characters Keyhaven inserted that haven't been stepped over or deleted yet */
    private var pendingClosers = 0

    fun reset() { pendingClosers = 0 }

    private fun active(sv: SettingsValues) = sv.mCodeMode && sv.mCodeAutoClose

    /** Decides what typing [c] does; pure logic for tests. Null: type normally. */
    fun decide(c: Char, before: Char?, after: Char?, pending: Int): Action? {
        if (pending > 0 && c in CLOSERS && after == c) return Action.STEP_OVER
        val closer = PAIRS[c] ?: return null
        // a quote right after a letter or digit is closing a string, not opening one
        if (c == '"' && before != null && before.isLetterOrDigit()) return null
        // only pair before whitespace, the end, or another closer (like code editors)
        if (after != null && !after.isWhitespace() && after !in CLOSERS && after != ',' && after != ';') return null
        return Action.PAIR
    }

    enum class Action { PAIR, STEP_OVER }

    /** Called for a typed separator; returns true if it was handled here (so it must not be committed again). */
    fun onSeparator(conn: RichInputConnection, codePoint: Int, sv: SettingsValues): Boolean {
        if (!active(sv) || conn.hasSelection() || Character.charCount(codePoint) != 1) return false
        val c = codePoint.toChar()
        val after = conn.getTextAfterCursor(1, 0)?.firstOrNull()
        val beforeCp = conn.codePointBeforeCursor
        val before = if (beforeCp > 0 && Character.charCount(beforeCp) == 1) beforeCp.toChar() else null
        when (decide(c, before, after, pendingClosers)) {
            Action.STEP_OVER -> {
                conn.moveCursorForwardOver(c.toString())
                pendingClosers--
            }
            Action.PAIR -> {
                conn.commitText("$c${PAIRS.getValue(c)}", 1)
                conn.moveCursorBackOverCommitted(1)
                pendingClosers++
            }
            null -> return false
        }
        return true
    }

    /** Called on backspace with no word being typed; returns true if it removed an empty pair. */
    fun onBackspace(conn: RichInputConnection, sv: SettingsValues): Boolean {
        if (!active(sv) || pendingClosers <= 0 || conn.hasSelection()) return false
        val beforeCp = conn.codePointBeforeCursor
        if (beforeCp <= 0 || Character.charCount(beforeCp) != 1) return false
        val closer = PAIRS[beforeCp.toChar()] ?: return false
        if (conn.getTextAfterCursor(1, 0)?.firstOrNull() != closer) return false
        conn.deleteTextBeforeCursor(1)
        conn.deleteTextAfterCursor(1)
        pendingClosers--
        return true
    }
}
