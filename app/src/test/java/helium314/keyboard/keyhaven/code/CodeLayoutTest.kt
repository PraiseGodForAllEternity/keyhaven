// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import helium314.keyboard.keyboard.internal.keyboard_parser.LayoutParser
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.TextKeyData
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CodeLayoutTest {
    private fun layoutText(): String {
        // unit tests run with the module directory as working directory
        val f = listOf("src/main/assets/layouts/main/${CodeMode.LAYOUT}.json",
            "app/src/main/assets/layouts/main/${CodeMode.LAYOUT}.json").map(::File).first { it.exists() }
        return f.readText()
    }

    @Test
    fun codeLayoutIsDetectedAsJson() {
        // LayoutParser only treats built-in layouts as JSON when the file starts with '[' (no leading
        // comments), otherwise it shows the raw text as keys
        assertTrue(layoutText().startsWith("["), "layout file must start with '['")
    }

    @Test
    fun codeLayoutParsesStrictly() {
        // strict parsing rejects unknown properties, like the in-app layout check
        val rows = LayoutParser.parseJsonString(layoutText(), strict = true)
        assertEquals(4, rows.size)
        val extra = rows[0].map { (it as TextKeyData).label }
        assertEquals(listOf("esc", "tab", "ctrl", "alt", "left", "down", "up", "right", "DEL"), extra)
        assertEquals(10, rows[1].size)
        assertEquals(9, rows[2].size)
        assertEquals(7, rows[3].size)
    }

    @Test
    fun everyLetterHasASymbol() {
        val rows = LayoutParser.parseJsonString(layoutText(), strict = true)
        val symbols = rows.drop(1).flatten().map { key ->
            val k = key as TextKeyData
            assertTrue(k.popup.relevant?.isNotEmpty() == true, "no symbol on ${k.label}")
            (k.popup.relevant!!.first() as TextKeyData).label
        }
        // all distinct, so every symbol is reachable
        assertEquals(symbols.size, symbols.toSet().size)
        listOf("{", "(", "[", "=", ";", ":", "<", ">", "|", "&", "\"", "'").forEach { s ->
            assertTrue(rows.drop(1).flatten().any { k -> (k as TextKeyData).popup.relevant!!.any { (it as TextKeyData).label == s } }, "missing $s")
        }
    }
}
