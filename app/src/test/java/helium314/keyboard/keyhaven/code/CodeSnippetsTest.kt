// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodeSnippetsTest {
    @Test
    fun cursorMarkerIsRemovedAndCursorPlaced() {
        val (text, back) = CodeSnippets.prepare("print($0)", "")
        assertEquals("print()", text)
        assertEquals(1, back) // cursor goes before ")"
    }

    @Test
    fun noMarkerLeavesCursorAtEnd() {
        assertEquals("ls -la" to 0, CodeSnippets.prepare("ls -la", null))
    }

    @Test
    fun laterLinesGetCurrentIndentation() {
        val (text, back) = CodeSnippets.prepare("if $0:\n    pass", "def f():\n    ")
        assertEquals("if :\n        pass", text)
        assertEquals("pass".length + 9 + 1, back) // ":" + newline + 8 spaces + "pass"
    }

    @Test
    fun onlyFirstMarkerCounts() {
        assertEquals("a b\$0" to 4, CodeSnippets.prepare("a$0 b$0", "")) // cursor right after "a"
    }

    @Test
    fun previewIsOneLine() {
        assertEquals("if x:… ⏎ pass", CodeSnippets.preview("if x:$0\npass\n"))
    }

    @Test
    fun everyLanguageHasDefaults() {
        CodeSnippets.LANGUAGES.forEach { assertTrue(CodeSnippets.DEFAULTS[it.id].orEmpty().size >= 10, it.id) }
    }

    @Test
    fun bashVariableSnippetsKeepTheirDollar() {
        val (text, back) = CodeSnippets.prepare("\${$0}", "")
        assertEquals("\${}", text)
        assertEquals(1, back)
    }

    @Test
    fun bracketDecisions() {
        assertEquals(CodeEditing.Action.PAIR, CodeEditing.decide('(', 'f', null, 0))
        assertEquals(CodeEditing.Action.PAIR, CodeEditing.decide('{', ' ', ')', 1)) // inside another pair
        assertNull(CodeEditing.decide('(', null, 'x', 0)) // right before text: don't pair
        assertNull(CodeEditing.decide('"', 'a', null, 0)) // closing a string
        assertEquals(CodeEditing.Action.PAIR, CodeEditing.decide('"', '(', ')', 1))
        assertEquals(CodeEditing.Action.STEP_OVER, CodeEditing.decide(')', '(', ')', 1))
        assertNull(CodeEditing.decide(')', '(', ')', 0)) // not one we added
        assertNull(CodeEditing.decide('a', null, null, 0))
    }

    @Test
    fun packageListParsing() {
        assertEquals(setOf("com.example.editor", "org.foo_bar.app"),
            CodeMode.parsePackages(" com.example.editor, org.foo_bar.app ;not a package, single, 1bad.name"))
    }
}
