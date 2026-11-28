// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.typingtest

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TypingTestScoringTest {
    @Test
    fun classifiesEdits() {
        assertEquals(Edit(EditKind.INSERT, 0, 1), classifyEdit("hell", "hello"))
        assertEquals(Edit(EditKind.DELETE, 1, 0), classifyEdit("hello", "hell"))
        // autocorrect replacing a word in the middle of the text
        assertEquals(EditKind.REPLACE, classifyEdit("I tjink so", "I think so").kind)
        assertEquals(Edit(EditKind.NONE, 0, 0), classifyEdit("same", "same"))
        // repeated letters must not produce negative lengths
        assertEquals(Edit(EditKind.INSERT, 0, 1), classifyEdit("aa", "aaa"))
        assertEquals(Edit(EditKind.DELETE, 1, 0), classifyEdit("aaa", "aa"))
    }

    @Test
    fun editDistanceBasics() {
        assertEquals(0, editDistance("hello", "hello"))
        assertEquals(1, editDistance("hello", "helo"))
        assertEquals(1, editDistance("hello", "hellp"))
        assertEquals(3, editDistance("", "abc"))
        assertEquals(3, editDistance("kitten", "sitting"))
    }

    @Test
    fun perfectTrialScoresCleanly() {
        val phrase = "Hey, are you awake?"
        val rec = TrialRecorder(phrase)
        // type one character every 200 ms
        var t = 1_000L
        for (i in 1..phrase.length) { rec.onTextChanged(phrase.substring(0, i), t); t += 200 }
        val r = rec.finish("Keyhaven", t)
        assertTrue(r.exactMatch)
        assertEquals(0.0, r.errorRate)
        assertEquals(0, r.deletedChars)
        // (19 - 1) chars over 3.6 s = 5 chars/s = 60 WPM
        assertEquals(60.0, r.wpm, 0.01)
    }

    @Test
    fun countsCorrectionsAndRemainingErrors() {
        val rec = TrialRecorder("I think so")
        rec.onTextChanged("I", 0)
        rec.onTextChanged("I ", 100)
        rec.onTextChanged("I tj", 200)
        rec.onTextChanged("I t", 300) // backspace
        rec.onTextChanged("I th", 400)
        rec.onTextChanged("I thibk", 500)
        rec.onTextChanged("I think ", 600) // autocorrect at space
        rec.onTextChanged("I think sp", 700) // typo left in
        val r = rec.finish("Gboard", 800)
        assertEquals(1, r.deletedChars)
        assertEquals(1, r.deleteEvents)
        assertEquals(1, r.replacements)
        assertEquals(1, r.wrongChars)
        assertEquals(0.1, r.errorRate, 1e-9)
        assertEquals("I think sp", r.typed)
    }

    @Test
    fun trailingAndDoubleSpacesAreIgnored() {
        val rec = TrialRecorder("See you soon.")
        rec.onTextChanged("See  you soon. ", 0)
        val r = rec.finish("x", 1)
        assertTrue(r.exactMatch)
    }

    @Test
    fun summarizesPerKeyboard() {
        fun result(kb: String, wpm: Double, exact: Boolean) = TrialResult(0, kb, "p", "p", 1.0, wpm, if (exact) 0.0 else 0.1, 0, 0, 0, 0, exact)
        val s = summarize(listOf(result("A", 40.0, true), result("A", 60.0, false), result("B", 30.0, true)))
        val a = s.first { it.keyboard == "A" }
        assertEquals(2, a.trials)
        assertEquals(50.0, a.avgWpm, 1e-9)
        assertEquals(0.5, a.exactPhrases, 1e-9)
    }

    @Test
    fun csvEscapesQuotes() {
        val r = TrialResult(1, "My \"kb\"", "a,b", "a,b", 1.0, 10.0, 0.0, 0, 0, 0, 0, true)
        val line = toCsv(listOf(r)).lines()[1]
        assertTrue(line.startsWith("1,\"My \"\"kb\"\"\",\"a,b\""))
    }

    @Test
    fun phraseSetIsUsable() {
        assertTrue(TYPING_TEST_PHRASES.size >= 50)
        assertEquals(TYPING_TEST_PHRASES.size, TYPING_TEST_PHRASES.toSet().size)
        assertTrue(TYPING_TEST_PHRASES.all { it == normalizeForScoring(it) })
    }
}
