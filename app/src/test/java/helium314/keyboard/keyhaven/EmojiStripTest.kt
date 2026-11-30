// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven

import helium314.keyboard.latin.suggestions.Suggest
import org.junit.Test
import kotlin.test.assertEquals

class EmojiStripTest {
    @Test
    fun emojiNameMatching() {
        assertEquals(3, Suggest.emojiNameMatch("🐕", "dog"))     // DOG
        assertEquals(2, Suggest.emojiNameMatch("🐶", "dog"))     // DOG FACE
        assertEquals(1, Suggest.emojiNameMatch("🌭", "dog"))     // HOT DOG
        assertEquals(1, Suggest.emojiNameMatch("🎹", "Keyboard")) // MUSICAL KEYBOARD
        assertEquals(0, Suggest.emojiNameMatch("🎂", "happy"))
        assertEquals(0, Suggest.emojiNameMatch("🍕", ""))
    }
}
