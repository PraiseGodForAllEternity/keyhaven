// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.utils.brightenOrDarken
import helium314.keyboard.latin.utils.isBrightColor
import kotlin.math.min

/**
 * Colors for a [KeyhavenTheme]: everything comes from HeliBoard's DefaultColors ([base]), except the key
 * backgrounds, which are drawn by [KeyShapeDrawable] (corner roundness, transparency, outline, glow).
 */
class KeyhavenColors(val theme: KeyhavenTheme, private val base: Colors, private val density: Float) : Colors by base {
    private val glows = theme.keyStyle == KeyhavenTheme.STYLE_GLOW || theme.keyStyle == KeyhavenTheme.STYLE_RAINBOW

    override fun selectAndColorDrawable(attr: TypedArray, color: ColorType): Drawable = when (color) {
        ColorType.KEY_BACKGROUND, ColorType.SPACE_BAR_BACKGROUND -> shape(KeyhavenThemes.withAlpha(theme.key, theme.keyAlpha), false)
        ColorType.FUNCTIONAL_KEY_BACKGROUND -> shape(KeyhavenThemes.withAlpha(theme.functional, theme.keyAlpha), false)
        ColorType.ACTION_KEY_BACKGROUND -> shape(theme.accent, true)
        else -> base.selectAndColorDrawable(attr, color)
    }

    override fun setBackground(view: android.view.View, color: ColorType) {
        val animation = if (color == ColorType.MAIN_BACKGROUND) KeyhavenThemes.animationFor(theme) else null
        if (animation == null) { base.setBackground(view, color); return }
        // moving background: the theme's normal background with the animation drawn over it
        view.background = AnimatedBackground(view.context, KeyhavenThemes.backgroundDrawable(view.context, theme), theme.bg, animation)
    }

    /**
     * How far corner hints (the small numbers and symbols) must move in so they sit inside this theme's
     * key shape: past the glow and outline, and clear of the rounded corner. 0 if nothing needs to move.
     */
    fun hintInset(keyHeight: Int): Float {
        val glow = if (glows) 3f * density else 0f
        val line = if (theme.keyStyle == KeyhavenTheme.STYLE_FILLED) 0f else 1.5f * density
        // the corner of a rounded key cuts in diagonally; small for normal corners, capped for pill keys
        val radius = min(theme.radiusDp * density, keyHeight / 2f)
        return glow * 0.6f + line + min(radius * 0.15f, 3f * density)
    }

    private fun shape(fill: Int, action: Boolean): Drawable {
        val style = theme.keyStyle
        // rainbow keys get their color per key when drawn; white is just a placeholder
        val line = if (style == KeyhavenTheme.STYLE_FILLED || action) 0
            else if (style == KeyhavenTheme.STYLE_RAINBOW) 0xFFFFFFFF.toInt() else theme.outline
        val pressed = if ((fill ushr 24) < 0x20) KeyhavenThemes.withAlpha(theme.outline, 0x55)
            else brightenOrDarken(fill, isBrightColor(fill))
        return KeyShapeDrawable(
            fill = fill,
            pressedFill = pressed,
            lineColor = line,
            lineWidth = if (line == 0) 0f else 1.5f * density,
            radius = theme.radiusDp * density,
            glow = if (glows && !action) 3f * density else 0f,
            rainbow = style == KeyhavenTheme.STYLE_RAINBOW && !action,
        )
    }
}

/** A key background: rounded rectangle with fill, optional outline and optional glow, darker/lighter when pressed. */
class KeyShapeDrawable(
    private val fill: Int,
    private val pressedFill: Int,
    private val lineColor: Int,
    private val lineWidth: Float,
    private val radius: Float,
    private val glow: Float,
    /** color the outline by [position] across the keyboard (rainbow RGB) */
    private val rainbow: Boolean = false,
) : Drawable() {
    /** where this key is across the keyboard, 0 = left edge, 1 = right edge (set before drawing each key) */
    var position = 0f
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = lineWidth
        color = lineColor
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = lineWidth * 1.5f
        color = lineColor
        if (glow > 0) setShadowLayer(glow, 0f, 0f, lineColor)
    }
    private val rect = RectF()
    private var pressed = false
    private var alphaValue = 255

    override fun draw(canvas: Canvas) {
        // keep the glow inside the key's area, so redrawing a single key never leaves glow bits behind
        val inset = glow * 0.6f + lineWidth / 2
        rect.set(bounds)
        rect.inset(inset, inset)
        if (rect.width() <= 0 || rect.height() <= 0) return
        val r = min(radius, min(rect.width(), rect.height()) / 2)
        if (rainbow) {
            val c = rainbowColor(position)
            linePaint.color = c
            glowPaint.color = c
            glowPaint.setShadowLayer(glow, 0f, 0f, c)
        }
        if (glow > 0 && lineColor != 0) canvas.drawRoundRect(rect, r, r, glowPaint)
        fillPaint.color = if (pressed) pressedFill else fill
        if ((fillPaint.color ushr 24) != 0) canvas.drawRoundRect(rect, r, r, fillPaint)
        if (lineWidth > 0 && lineColor != 0) canvas.drawRoundRect(rect, r, r, linePaint)
    }

    override fun isStateful() = true

    override fun onStateChange(state: IntArray): Boolean {
        val p = state.contains(android.R.attr.state_pressed)
        if (p == pressed) return false
        pressed = p
        invalidateSelf()
        return true
    }

    override fun setAlpha(alpha: Int) {
        alphaValue = alpha
        fillPaint.alpha = alpha
        linePaint.alpha = alpha
    }

    override fun getAlpha() = alphaValue

    override fun setColorFilter(colorFilter: ColorFilter?) {
        // colors come from the theme; tints from the classic color code don't apply
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** a bright color along the rainbow, [position] 0..1 left to right */
fun rainbowColor(position: Float): Int =
    android.graphics.Color.HSVToColor(floatArrayOf((position.coerceIn(0f, 1f) * 300f) % 360f, 0.85f, 1f))
