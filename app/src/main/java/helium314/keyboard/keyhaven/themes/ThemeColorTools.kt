// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import kotlin.random.Random

/**
 * One-tap color helpers for the theme editor: colors that suit a background picture, a whole matching
 * set built from one accent color, and random good-looking combinations. They only change colors (and,
 * for shuffle, a few shape choices), never the picture, font, effect or sound.
 */
object ThemeColorTools {

    private fun hsv(h: Float, s: Float, v: Float) = Color.HSVToColor(floatArrayOf(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
    private fun hueOf(c: Int) = FloatArray(3).also { Color.colorToHSV(c, it) }
    private fun white(alpha: Int) = (alpha shl 24) or 0xFFFFFF
    private fun black(alpha: Int) = alpha shl 24

    /** true if dark letters read better than light ones on [bg] */
    fun isLight(bg: Int) = ColorUtils.calculateLuminance(bg) > 0.45

    /**
     * Colors that go with [picture] (the processed background): see-through keys so the picture shows,
     * letters that stand out from its average color, and its most vivid color as the accent.
     */
    fun fromPicture(theme: KeyhavenTheme, picture: Bitmap): KeyhavenTheme {
        val small = Bitmap.createScaledBitmap(picture, 24, 16, true)
        var r = 0L; var g = 0L; var b = 0L
        var vivid = 0; var vividScore = -1f
        val hsvTmp = FloatArray(3)
        for (y in 0 until small.height) for (x in 0 until small.width) {
            val p = small.getPixel(x, y)
            r += Color.red(p); g += Color.green(p); b += Color.blue(p)
            Color.colorToHSV(p, hsvTmp)
            // vivid: saturated and not too dark or washed out
            val score = hsvTmp[1] * (1f - kotlin.math.abs(hsvTmp[2] - 0.75f))
            if (score > vividScore) { vividScore = score; vivid = p }
        }
        if (small != picture) small.recycle()
        val n = 24 * 16
        val avg = Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
        val light = isLight(avg)
        val accentHsv = hueOf(vivid)
        // a vivid accent bright enough to see on the keys; grayscale pictures get a soft blue
        val accent = if (vividScore < 0.12f) hsv(215f, 0.55f, 0.95f) else hsv(accentHsv[0], maxOf(accentHsv[1], 0.55f), 0.95f)
        return theme.copy(
            bg = avg, bg2 = avg,
            key = if (light) white(0xA6) else white(0x2E),
            functional = if (light) white(0x80) else white(0x1F),
            keyAlpha = 255,
            text = if (light) 0xFF1A1A1A.toInt() else Color.WHITE,
            hint = null,
            accent = accent,
            lineColor = if (light) black(0x33) else white(0x40),
        )
    }

    /** A whole matching set from one [accent] color, dark or light. */
    fun matchAccent(theme: KeyhavenTheme, accent: Int, dark: Boolean): KeyhavenTheme {
        val h = hueOf(accent)[0]
        return if (dark) theme.copy(
            bg = hsv(h, 0.55f, 0.13f), bg2 = hsv(h + 25f, 0.6f, 0.22f),
            key = hsv(h, 0.35f, 0.24f), functional = hsv(h, 0.4f, 0.18f), keyAlpha = 255,
            text = hsv(h, 0.06f, 0.97f), hint = hsv(h, 0.35f, 0.75f),
            accent = accent, lineColor = hsv(h, 0.5f, 0.45f),
        ) else theme.copy(
            bg = hsv(h, 0.14f, 0.95f), bg2 = hsv(h + 25f, 0.2f, 0.99f),
            key = Color.WHITE, functional = hsv(h, 0.18f, 0.88f), keyAlpha = 255,
            text = hsv(h, 0.55f, 0.18f), hint = hsv(h, 0.45f, 0.5f),
            accent = accent, lineColor = hsv(h, 0.3f, 0.75f),
        )
    }

    /**
     * A random look: picks a color scheme (one color, neighbors on the color wheel, or opposites),
     * dark or light, solid or gradient, and a key style and roundness. Keeps the picture if there is one.
     */
    fun shuffle(theme: KeyhavenTheme, rnd: Random = Random.Default): KeyhavenTheme {
        val h = rnd.nextFloat() * 360f
        val accentHue = when (rnd.nextInt(3)) {
            0 -> h // one color
            1 -> h + if (rnd.nextBoolean()) 35f else -35f // neighbors
            else -> h + 180f // opposites
        }
        val dark = rnd.nextFloat() < 0.6f
        val accent = hsv(accentHue, 0.6f + 0.35f * rnd.nextFloat(), 0.9f + 0.1f * rnd.nextFloat())
        var t = matchAccent(theme, accent, dark)
        // the background follows the main hue, so accent and background contrast nicely
        t = if (dark) t.copy(bg = hsv(h, 0.5f + 0.3f * rnd.nextFloat(), 0.1f + 0.08f * rnd.nextFloat()),
            bg2 = hsv(h + 20f + 40f * rnd.nextFloat(), 0.6f, 0.2f + 0.1f * rnd.nextFloat()))
        else t.copy(bg = hsv(h, 0.12f + 0.15f * rnd.nextFloat(), 0.93f + 0.06f * rnd.nextFloat()),
            bg2 = hsv(h + 30f, 0.2f, 0.98f))
        val styles = listOf(KeyhavenTheme.STYLE_FILLED, KeyhavenTheme.STYLE_FILLED, KeyhavenTheme.STYLE_OUTLINE, KeyhavenTheme.STYLE_GLOW)
        return t.copy(
            bgType = if (theme.bgType == KeyhavenTheme.BG_IMAGE) theme.bgType
                else if (rnd.nextBoolean()) KeyhavenTheme.BG_GRADIENT else KeyhavenTheme.BG_SOLID,
            gradientAngle = listOf(0, 45, 270, 315)[rnd.nextInt(4)],
            keyStyle = styles[rnd.nextInt(styles.size)],
            radiusDp = listOf(4f, 8f, 12f, 16f, 20f)[rnd.nextInt(5)],
            // outline and glow keys look best see-through
            keyAlpha = if (rnd.nextInt(3) == 0) 0x66 else 255,
        )
    }
}
