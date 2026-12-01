// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.utils.brightenOrDarken
import helium314.keyboard.latin.utils.isBrightColor
import kotlin.math.max
import kotlin.math.min

/**
 * Colors for a [KeyhavenTheme]: everything comes from HeliBoard's DefaultColors ([base]), except the key
 * backgrounds, which are drawn by [KeyShapeDrawable] (corner roundness, transparency, outline, glow, border design).
 */
class KeyhavenColors(val theme: KeyhavenTheme, private val base: Colors, private val density: Float) : Colors by base {
    private val glows = theme.keyStyle == KeyhavenTheme.STYLE_GLOW || theme.keyStyle == KeyhavenTheme.STYLE_RAINBOW

    override fun selectAndColorDrawable(attr: TypedArray, color: ColorType): Drawable = when (color) {
        ColorType.KEY_BACKGROUND, ColorType.SPACE_BAR_BACKGROUND -> keyShape(theme, KeyhavenThemes.withAlpha(theme.key, theme.keyAlpha), false, density)
        ColorType.FUNCTIONAL_KEY_BACKGROUND -> keyShape(theme, KeyhavenThemes.withAlpha(theme.functional, theme.keyAlpha), false, density)
        ColorType.ACTION_KEY_BACKGROUND -> keyShape(theme, theme.accent, true, density)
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
     * key shape: past the glow, outline and border, and clear of the rounded corner. 0 if nothing needs to move.
     */
    fun hintInset(keyHeight: Int): Float {
        val glow = if (glows) 3f * theme.glowStrength * density else 0f
        val border = theme.border ?: KeyhavenTheme.BORDER_SOLID
        val w = theme.borderWidth * density
        val line = when {
            border == KeyhavenTheme.BORDER_NONE -> 0f
            border == KeyhavenTheme.BORDER_THICK -> 2 * w
            border == KeyhavenTheme.BORDER_DOUBLE -> w + 3f * density
            border == KeyhavenTheme.BORDER_PIXEL -> w + 1.5f * density
            theme.keyStyle == KeyhavenTheme.STYLE_FILLED && !KeyhavenTheme.borderNeedsLine(border) -> 0f
            else -> w
        }
        // circle keys sit in the middle, so hints move in further
        if (border == KeyhavenTheme.BORDER_CIRCLE) return line + keyHeight * 0.12f
        // the corner of a rounded key cuts in diagonally; small for normal corners, capped for pill keys
        val radius = min(theme.radiusDp * density, keyHeight / 2f)
        return glow * 0.6f + line + min(radius * 0.15f, 3f * density)
    }

    companion object {
        /** The background of one key in [theme]; also used by the previews in settings, so both always match. */
        fun keyShape(theme: KeyhavenTheme, fill: Int, action: Boolean, density: Float): KeyShapeDrawable {
            val style = theme.keyStyle
            val border = theme.border ?: KeyhavenTheme.BORDER_SOLID
            val glows = style == KeyhavenTheme.STYLE_GLOW || style == KeyhavenTheme.STYLE_RAINBOW
            // rainbow keys get their color per key when drawn; white is just a placeholder.
            // filled keys have no line, unless the border design is a line (dashed, brackets...)
            val line = when {
                action -> 0
                style == KeyhavenTheme.STYLE_RAINBOW -> 0xFFFFFFFF.toInt()
                style == KeyhavenTheme.STYLE_FILLED && !KeyhavenTheme.borderNeedsLine(border) -> 0
                else -> theme.outline
            }
            val pressed = if ((fill ushr 24) < 0x20) KeyhavenThemes.withAlpha(theme.outline, 0x55)
                else brightenOrDarken(fill, isBrightColor(fill))
            val width = theme.borderWidth * (if (border == KeyhavenTheme.BORDER_THICK) 2f else 1f)
            return KeyShapeDrawable(
                fill = fill,
                pressedFill = pressed,
                lineColor = if (border == KeyhavenTheme.BORDER_NONE) 0 else line,
                lineWidth = if (line == 0 || border == KeyhavenTheme.BORDER_NONE) 0f else width * density,
                radius = theme.radiusDp * density,
                glow = if (glows && !action) 3f * theme.glowStrength * density else 0f,
                rainbow = style == KeyhavenTheme.STYLE_RAINBOW && !action,
                border = border,
                density = density,
                edgeColor = theme.outline,
            )
        }
    }
}

/**
 * A key background: fill, optional outline and glow, and a border design (dashed, double, 3D keycap,
 * pixel corners...). Darker or lighter when pressed; a 3D keycap also moves down when pressed.
 */
class KeyShapeDrawable(
    private val fill: Int,
    private val pressedFill: Int,
    private val lineColor: Int,
    private val lineWidth: Float,
    private val radius: Float,
    private val glow: Float,
    /** color the outline by [position] across the keyboard (rainbow RGB) */
    private val rainbow: Boolean = false,
    private val border: String = KeyhavenTheme.BORDER_SOLID,
    private val density: Float = 1f,
    /** color for the 3D edge of see-through keys */
    private val edgeColor: Int = lineColor,
) : Drawable() {
    /** where this key is across the keyboard, 0 = left edge, 1 = right edge (set before drawing each key) */
    var position = 0f
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = when (border) { KeyhavenTheme.BORDER_DOTTED -> lineWidth * 1.4f; else -> lineWidth }
        color = lineColor
        strokeCap = if (border == KeyhavenTheme.BORDER_DOTTED || border == KeyhavenTheme.BORDER_BRACKETS
            || border == KeyhavenTheme.BORDER_UNDERLINE) Paint.Cap.ROUND else Paint.Cap.BUTT
        pathEffect = when (border) {
            KeyhavenTheme.BORDER_DASHED -> DashPathEffect(floatArrayOf(5f * density, 3.5f * density), 0f)
            KeyhavenTheme.BORDER_DOTTED -> DashPathEffect(floatArrayOf(0.01f, 4f * density), 0f)
            else -> null
        }
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = lineWidth * 1.5f
        color = lineColor
        if (glow > 0) setShadowLayer(glow, 0f, 0f, lineColor)
    }
    private val extraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val inner = RectF()
    private val path = Path()
    private val edgePath = Path()
    private val edgeFor = RectF()
    private var shaderFor = RectF()
    private var shader: Shader? = null
    private var pressed = false
    private var alphaValue = 255

    /** how far a 3D keycap's edge shows below the key */
    private val depth = 3.5f * density

    override fun draw(canvas: Canvas) {
        // keep the glow inside the key's area, so redrawing a single key never leaves glow bits behind
        val inset = glow * 0.6f + lineWidth / 2
        rect.set(bounds)
        rect.inset(inset, inset)
        if (rect.width() <= 0 || rect.height() <= 0) return
        if (rainbow) {
            val c = rainbowColor(position)
            linePaint.color = c
            glowPaint.color = c
            glowPaint.setShadowLayer(glow, 0f, 0f, c)
        }
        val face = if (pressed) pressedFill else fill

        // circle keys: a round key in the middle of the key's space
        if (border == KeyhavenTheme.BORDER_CIRCLE) {
            val d = min(rect.width(), rect.height())
            val cx = rect.centerX(); val cy = rect.centerY()
            rect.set(cx - d / 2, cy - d / 2, cx + d / 2, cy + d / 2)
            // wide keys (space, shift) become pills instead
            if (bounds.width() > bounds.height() * 1.4f) rect.set(bounds.left + inset, cy - d / 2, bounds.right - inset, cy + d / 2)
            val r = d / 2
            if (glow > 0 && lineColor != 0) canvas.drawRoundRect(rect, r, r, glowPaint)
            fillPaint.color = face
            if ((face ushr 24) != 0) canvas.drawRoundRect(rect, r, r, fillPaint)
            if (lineWidth > 0 && lineColor != 0) canvas.drawRoundRect(rect, r, r, linePaint)
            return
        }

        // pudding: a solid key top over a see-through base that lets the light through
        if (border == KeyhavenTheme.BORDER_PUDDING) {
            val r = min(radius, min(rect.width(), rect.height()) / 2)
            val baseColor = if (lineColor != 0) lineColor else edgeColor
            extraPaint.style = Paint.Style.FILL
            extraPaint.shader = null
            extraPaint.color = KeyhavenThemes.withAlpha(baseColor or 0xFF000000.toInt(), if (pressed) 0x99 else 0x66)
            canvas.drawRoundRect(rect, r, r, extraPaint)
            // the solid top covers the upper part, leaving a glowing band at the bottom
            inner.set(rect.left, rect.top, rect.right, rect.top + rect.height() * (if (pressed) 0.74f else 0.68f))
            // the top is solid: see-through key colors are laid over a dark base so light letters stay readable
            fillPaint.color = if ((face ushr 24) >= 0xE0) face
                else ColorUtils.compositeColors(face, 0xFF15161C.toInt())
            canvas.drawRoundRect(inner, r, r, fillPaint)
            extraPaint.color = KeyhavenThemes.withAlpha(baseColor or 0xFF000000.toInt(), 0xCC)
            extraPaint.style = Paint.Style.STROKE
            extraPaint.strokeWidth = max(1f, lineWidth)
            canvas.drawRoundRect(rect, r, r, extraPaint)
            return
        }

        // 3D keycap: a darker edge under the key; pressing pushes the key down onto it
        if (border == KeyhavenTheme.BORDER_KEYCAP) {
            val r = min(radius, min(rect.width(), rect.height()) / 2)
            if (!pressed) {
                // only the strip below the key face, so see-through keys don't show the edge through their face
                if (edgeFor != rect) {
                    edgeFor.set(rect)
                    edgePath.reset()
                    edgePath.addRoundRect(rect, r, r, Path.Direction.CW)
                    inner.set(rect.left, rect.top, rect.right, rect.bottom - depth)
                    val fr = min(radius, min(inner.width(), inner.height()) / 2)
                    path.reset()
                    path.addRoundRect(inner, fr, fr, Path.Direction.CW)
                    edgePath.op(path, Path.Op.DIFFERENCE)
                }
                extraPaint.style = Paint.Style.FILL
                extraPaint.shader = null
                extraPaint.color = keycapEdge(fill)
                canvas.drawPath(edgePath, extraPaint)
                rect.bottom -= depth
            } else rect.top += depth * 0.4f
        }
        val r = min(radius, min(rect.width(), rect.height()) / 2)

        if (glow > 0 && lineColor != 0) shapePath(canvas, rect, r, glowPaint)
        fillPaint.color = face
        if ((face ushr 24) != 0) shapePath(canvas, rect, r, fillPaint)

        when (border) {
            KeyhavenTheme.BORDER_BEVEL -> bevel(canvas, r)
            KeyhavenTheme.BORDER_KEYCAP -> {
                // a soft highlight along the top of the keycap
                extraPaint.style = Paint.Style.STROKE
                extraPaint.strokeWidth = 1f * density
                extraPaint.shader = null
                extraPaint.color = 0x33FFFFFF
                inner.set(rect.left + r * 0.5f, rect.top + 0.5f * density, rect.right - r * 0.5f, rect.top + 0.5f * density)
                canvas.drawLine(inner.left, inner.top, inner.right, inner.top, extraPaint)
            }
            else -> {}
        }
        if (lineWidth <= 0 || lineColor == 0) return
        when (border) {
            KeyhavenTheme.BORDER_DOUBLE -> {
                canvas.drawRoundRect(rect, r, r, linePaint)
                val gap = 3f * density
                inner.set(rect.left + gap, rect.top + gap, rect.right - gap, rect.bottom - gap)
                val ir = max(0f, r - gap)
                linePaint.strokeWidth = lineWidth * 0.6f
                canvas.drawRoundRect(inner, ir, ir, linePaint)
                linePaint.strokeWidth = lineWidth
            }
            KeyhavenTheme.BORDER_UNDERLINE -> {
                // a short bar under the letter, a fixed share of the key's width (rounded corners don't shorten it)
                val y = rect.bottom - lineWidth * 1.5f
                val margin = rect.width() * 0.22f
                linePaint.strokeWidth = lineWidth * 1.6f
                canvas.drawLine(rect.left + margin, y, rect.right - margin, y, linePaint)
                linePaint.strokeWidth = lineWidth
            }
            KeyhavenTheme.BORDER_BRACKETS -> brackets(canvas, r)
            KeyhavenTheme.BORDER_GRADIENT -> {
                if (shader == null || shaderFor != rect) {
                    shaderFor.set(rect)
                    shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(linePaint.color, ThemeAnimation.hueShift(linePaint.color, 70f), ThemeAnimation.hueShift(linePaint.color, 140f)),
                        null, Shader.TileMode.CLAMP)
                }
                linePaint.shader = shader
                canvas.drawRoundRect(rect, r, r, linePaint)
                linePaint.shader = null
            }
            KeyhavenTheme.BORDER_KEYCAP, KeyhavenTheme.BORDER_BEVEL -> canvas.drawRoundRect(rect, r, r, linePaint)
            else -> shapePath(canvas, rect, r, linePaint)
        }
    }

    /** the key's outline shape: a rounded rectangle, or stepped pixel corners */
    private fun shapePath(canvas: Canvas, rect: RectF, r: Float, paint: Paint) {
        if (border != KeyhavenTheme.BORDER_PIXEL) { canvas.drawRoundRect(rect, r, r, paint); return }
        val s = max(2f * density, min(rect.width(), rect.height()) * 0.08f)
        val l = rect.left; val t = rect.top; val rt = rect.right; val b = rect.bottom
        path.reset()
        path.moveTo(l + 2 * s, t); path.lineTo(rt - 2 * s, t); path.lineTo(rt - 2 * s, t + s); path.lineTo(rt - s, t + s)
        path.lineTo(rt - s, t + 2 * s); path.lineTo(rt, t + 2 * s); path.lineTo(rt, b - 2 * s); path.lineTo(rt - s, b - 2 * s)
        path.lineTo(rt - s, b - s); path.lineTo(rt - 2 * s, b - s); path.lineTo(rt - 2 * s, b); path.lineTo(l + 2 * s, b)
        path.lineTo(l + 2 * s, b - s); path.lineTo(l + s, b - s); path.lineTo(l + s, b - 2 * s); path.lineTo(l, b - 2 * s)
        path.lineTo(l, t + 2 * s); path.lineTo(l + s, t + 2 * s); path.lineTo(l + s, t + s); path.lineTo(l + 2 * s, t + s)
        path.close()
        canvas.drawPath(path, paint)
    }

    /** light catching the top edge and shadow on the bottom edge, like a raised button */
    private fun bevel(canvas: Canvas, r: Float) {
        if (shader == null || shaderFor != rect) {
            shaderFor.set(rect)
            shader = LinearGradient(0f, rect.top, 0f, rect.bottom,
                intArrayOf(0x66FFFFFF, 0x00FFFFFF, 0x00000000, 0x55000000), floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP)
        }
        extraPaint.style = Paint.Style.STROKE
        extraPaint.strokeWidth = 2f * density
        extraPaint.color = -1
        extraPaint.shader = if (pressed) null else shader
        if (pressed) extraPaint.color = 0x22000000
        inner.set(rect.left + density, rect.top + density, rect.right - density, rect.bottom - density)
        canvas.drawRoundRect(inner, r, r, extraPaint)
        extraPaint.shader = null
    }

    /** only the four corners, like a camera viewfinder */
    private fun brackets(canvas: Canvas, r: Float) {
        val len = min(rect.width(), rect.height()) * 0.3f
        val c = min(r, len * 0.6f)
        val l = rect.left; val t = rect.top; val rt = rect.right; val b = rect.bottom
        path.reset()
        path.moveTo(l, t + len); path.lineTo(l, t + c); path.quadTo(l, t, l + c, t); path.lineTo(l + len, t)
        path.moveTo(rt - len, t); path.lineTo(rt - c, t); path.quadTo(rt, t, rt, t + c); path.lineTo(rt, t + len)
        path.moveTo(rt, b - len); path.lineTo(rt, b - c); path.quadTo(rt, b, rt - c, b); path.lineTo(rt - len, b)
        path.moveTo(l + len, b); path.lineTo(l + c, b); path.quadTo(l, b, l, b - c); path.lineTo(l, b - len)
        canvas.drawPath(path, linePaint)
    }

    /** the side of a keycap: the key color, darker; see-through keys use the theme's line color */
    private fun keycapEdge(c: Int): Int =
        if ((c ushr 24) < 0x60) KeyhavenThemes.withAlpha(edgeColor, 0x99)
        else ColorUtils.blendARGB(c, 0xFF000000.toInt(), 0.35f)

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
