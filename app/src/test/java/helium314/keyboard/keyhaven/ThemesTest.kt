// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven

import android.graphics.drawable.GradientDrawable
import helium314.keyboard.keyhaven.themes.KeyhavenTheme
import helium314.keyboard.keyhaven.themes.KeyhavenThemes
import helium314.keyboard.keyhaven.themes.ThemeImage
import helium314.keyboard.keyhaven.themes.ThemeAnimation
import helium314.keyboard.keyhaven.themes.ThemeFiles
import kotlinx.serialization.json.Json
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemesTest {
    @Test
    fun builtInThemesHaveUniqueIds() {
        val ids = KeyhavenThemes.BUILT_IN.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.size >= 20)
    }

    @Test
    fun everyThemeIsInExactlyOneGalleryGroup() {
        val grouped = KeyhavenThemes.CATEGORIES.flatMap { it.second }
        assertEquals(grouped.size, grouped.toSet().size, "a theme is in two groups")
        assertEquals(KeyhavenThemes.BUILT_IN.map { it.id }.toSet(), grouped.toSet())
    }

    @Test
    fun importedThemesAreCleanedUp() {
        val evil = KeyhavenTheme("x", "0000" + "n".repeat(200), "weird", 1, 1, 77, imageFile = "../../etc/passwd",
            key = 1, keyAlpha = 9999, accent = 1, text = 1, radiusDp = Float.NaN, keyStyle = "script",
            effect = "rm -rf", sound = "http://x", animation = "javascript")
        val t = ThemeFiles.sanitize(evil, "new")
        assertEquals("new", t.id)
        assertEquals(40, t.name.length)
        assertEquals(KeyhavenTheme.BG_SOLID, t.bgType)
        assertEquals(45, t.gradientAngle)
        assertEquals(null, t.imageFile)
        assertEquals(255, t.keyAlpha)
        assertEquals(8f, t.radiusDp)
        assertEquals(KeyhavenTheme.STYLE_FILLED, t.keyStyle)
        assertEquals(null, t.effect)
        assertEquals(null, t.sound)
        assertEquals(null, t.animation)
    }

    @Test
    fun animatedThemesUseKnownAnimations() {
        val kinds = ThemeAnimation.KINDS.map { it.first }
        KeyhavenThemes.BUILT_IN.mapNotNull { it.animation }.forEach { assertTrue(it in kinds, it) }
        // every moving background has a ready-made theme
        val used = KeyhavenThemes.BUILT_IN.mapNotNull { it.animation }.toSet()
        kinds.filter { it != ThemeAnimation.NONE }.forEach { assertTrue(it in used, "no theme uses $it") }
    }

    @Test
    fun themesUseKnownEffectsAndSounds() {
        val effects = helium314.keyboard.keyhaven.feel.KeyEffects.STYLES.map { it.id }
        val sounds = helium314.keyboard.keyhaven.feel.SoundPacks.PACKS.map { it.id }
        KeyhavenThemes.BUILT_IN.forEach { t ->
            t.effect?.let { assertTrue(it in effects, "${t.id}: unknown effect $it") }
            t.sound?.let { assertTrue(it in sounds, "${t.id}: unknown sound $it") }
            t.border?.let { b -> assertTrue(KeyhavenTheme.BORDERS.any { it.first == b }, "${t.id}: unknown border $b") }
        }
    }

    @Test
    fun themeSurvivesSavingAsJson() {
        val t = KeyhavenTheme("x", "Mine", KeyhavenTheme.BG_GRADIENT, 0xFF112233.toInt(), 0xFF445566.toInt(), 45,
            key = 0x33FFFFFF, keyAlpha = 200, accent = 0xFFFF0000.toInt(), text = -1, radiusDp = 20f,
            keyStyle = KeyhavenTheme.STYLE_GLOW, lineColor = 0xFF00FFFF.toInt())
        val json = Json.encodeToString(KeyhavenTheme.serializer(), t)
        assertEquals(t, Json.decodeFromString(KeyhavenTheme.serializer(), json))
    }

    @Test
    fun transparencyMultipliesExistingAlpha() {
        assertEquals(0xFF123456.toInt(), KeyhavenThemes.withAlpha(0xFF123456.toInt(), 255))
        assertEquals(0x00123456, KeyhavenThemes.withAlpha(0xFF123456.toInt(), 0))
        assertEquals(0x33123456, KeyhavenThemes.withAlpha(0x66123456, 128))
    }

    @Test
    fun gradientDirections() {
        assertEquals(GradientDrawable.Orientation.TOP_BOTTOM, KeyhavenThemes.orientation(270))
        assertEquals(GradientDrawable.Orientation.LEFT_RIGHT, KeyhavenThemes.orientation(360))
        assertEquals(GradientDrawable.Orientation.BL_TR, KeyhavenThemes.orientation(45))
    }

    @Test
    fun pictureCropKeepsKeyboardShape() {
        // tall picture: full width, cut by position
        val (l, t, r, b) = ThemeImage.cropBounds(1200, 1600, 0f).toList()
        assertEquals(0, t)
        assertEquals(1200, r - l)
        assertEquals(Math.round(1200 / ThemeImage.ASPECT), b - t)
        assertEquals(1600, ThemeImage.cropBounds(1200, 1600, 1f)[3])
        // wide picture: full height, centered
        val (wl, wt, wr, wb) = ThemeImage.cropBounds(3000, 1000, 0.5f).toList()
        assertEquals(1000, wb - wt)
        assertEquals(Math.round(1000 * ThemeImage.ASPECT), wr - wl)
        assertEquals((3000 - (wr - wl)) / 2, wl)
    }
}
