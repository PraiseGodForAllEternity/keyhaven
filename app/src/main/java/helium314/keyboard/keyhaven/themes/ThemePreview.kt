// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import helium314.keyboard.keyhaven.feel.KeyEffects
import helium314.keyboard.keyhaven.feel.KeyFonts
import helium314.keyboard.keyhaven.feel.SoundPacks
import helium314.keyboard.latin.utils.prefs
import kotlin.math.cos
import kotlin.math.sin

private val ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

/** one key of the miniature keyboard: where it is, what it shows, and what it types */
private class PreviewKey(val rect: RectF, val label: String?, val kind: Int, val hint: String?, val types: String)

private const val KIND_LETTER = 0
private const val KIND_FUNCTIONAL = 1
private const val KIND_ACTION = 2
const val PREVIEW_DELETE = "\b"
const val PREVIEW_ENTER = "\n"

/** the keys of a miniature keyboard [w] x [h] pixels, laid out with the theme's key spacing */
private fun layoutKeys(theme: KeyhavenTheme, w: Float, h: Float): List<PreviewKey> {
    val base = w * 0.012f
    val pad = base * theme.gapX
    val padY = base * theme.gapY
    val rowHeight = (h - padY) / 4
    val keyWidth = (w - pad) / 10
    val keys = ArrayList<PreviewKey>(40)
    fun key(x: Float, y: Float, kw: Float, kind: Int, label: String?, types: String, hint: String? = null) =
        keys.add(PreviewKey(RectF(x + pad, y + padY, x + kw, y + rowHeight), label, kind, hint, types))
    ROWS.forEachIndexed { row, letters ->
        val y = row * rowHeight
        var x = (10 - letters.length) * keyWidth / 2
        if (row == 2) { key(0f, y, keyWidth * 1.5f, KIND_FUNCTIONAL, "⇧", ""); x = keyWidth * 1.5f }
        letters.forEachIndexed { i, ch ->
            key(x, y, keyWidth, KIND_LETTER, ch.toString(), ch.toString(), if (row == 0) ((i + 1) % 10).toString() else null); x += keyWidth
        }
        if (row == 2) key(x, y, keyWidth * 1.5f, KIND_FUNCTIONAL, "⌫", PREVIEW_DELETE)
    }
    val y = 3 * rowHeight
    key(0f, y, keyWidth * 1.5f, KIND_FUNCTIONAL, "?123", "")
    key(keyWidth * 1.5f, y, keyWidth, KIND_FUNCTIONAL, ",", ",")
    key(keyWidth * 2.5f, y, keyWidth * 5f, KIND_LETTER, null, " ")
    key(keyWidth * 7.5f, y, keyWidth, KIND_FUNCTIONAL, ".", ".")
    key(keyWidth * 8.5f, y, keyWidth * 1.5f, KIND_ACTION, "↵", PREVIEW_ENTER)
    return keys
}

/**
 * A miniature keyboard drawn with a theme's colors, key shapes, font and spacing, for the gallery and the editor.
 * [image] is the theme's (processed) background picture, if it has one.
 * With [onType] it can be typed on: keys press down, the theme's key effect and sound play, and [onType] gets
 * what was typed (a letter, " ", [PREVIEW_DELETE] or [PREVIEW_ENTER]).
 */
@Composable
fun ThemePreview(theme: KeyhavenTheme, image: Bitmap?, modifier: Modifier = Modifier, animate: Boolean = false,
                 onType: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val animation = remember(theme) { KeyhavenThemes.animationFor(theme) }
    // the theme's font, or the keyboard's current one if the theme keeps it
    val typeface = remember(theme.font) {
        KeyFonts.typeface(ctx, theme.font ?: KeyFonts.selected(ctx.prefs())) ?: Typeface.DEFAULT
    }
    val interactive = onType != null
    val effects = remember(interactive) { if (interactive) KeyEffects(android.view.View(ctx)) else null }
    var pressed by remember { mutableIntStateOf(-1) }
    var tick by remember { mutableLongStateOf(0L) }
    val currentTheme by rememberUpdatedState(theme)
    val currentOnType by rememberUpdatedState(onType)
    // a still frame in the gallery, moving in the editor
    var time by remember { mutableLongStateOf(2500L) }
    if (animate && animation != null) LaunchedEffect(animation) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { time = 2500L + it - start }
    }
    val touch = if (effects == null) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val t = currentTheme
            val keys = layoutKeys(t, size.width.toFloat(), size.height.toFloat())
            val index = keys.indexOfFirst { it.rect.contains(down.position.x, down.position.y) }
            if (index < 0) return@awaitEachGesture
            val k = keys[index]
            pressed = index
            // the key's effect, color and sound, exactly as the theme will have them
            effects.color = t.outline
            effects.colorChoice = KeyEffects.colorChoice(ctx.prefs())
            val style = t.effect ?: KeyEffects.selected(ctx.prefs())
            effects.onPressed(k.rect, style)
            tick++
            val code = when (k.types) { " " -> 32; PREVIEW_DELETE -> -7; PREVIEW_ENTER -> 10; "" -> 0; else -> k.types[0].code }
            SoundPacks.tapPreview(ctx, t.sound ?: SoundPacks.selected(ctx.prefs()), code)
            waitForUpOrCancellation()
            pressed = -1
            if (k.types.isNotEmpty()) currentOnType?.invoke(k.types)
        }
    }
    // keep drawing frames while an effect runs
    var frame by remember { mutableLongStateOf(0L) }
    if (effects != null) LaunchedEffect(tick) { while (effects.isRunning()) withFrameMillis { frame = it } }
    Canvas(modifier.then(touch)) {
        frame.let { } // redraw on each effect frame
        drawBackground(theme, image)
        animation?.draw(drawContext.canvas.nativeCanvas, size.width.toInt(), size.height.toInt(), time, size.width / 360f)
        drawKeys(theme, typeface, pressed)
        effects?.draw(drawContext.canvas.nativeCanvas)
    }
}

private fun DrawScope.drawBackground(theme: KeyhavenTheme, image: Bitmap?) {
    when {
        theme.bgType == KeyhavenTheme.BG_IMAGE && image != null -> {
            drawContext.canvas.nativeCanvas.drawBitmap(image, null,
                android.graphics.Rect(0, 0, size.width.toInt(), size.height.toInt()), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        theme.bgType == KeyhavenTheme.BG_GRADIENT -> {
            // Android gradient angles: 0 = left to right, 90 = bottom to top
            val rad = Math.toRadians(theme.gradientAngle.toDouble())
            val dx = cos(rad).toFloat() * size.width / 2
            val dy = -sin(rad).toFloat() * size.height / 2
            val c = Offset(size.width / 2, size.height / 2)
            drawRect(Brush.linearGradient(listOf(Color(theme.bg), Color(theme.bg2)), c - Offset(dx, dy), c + Offset(dx, dy)))
        }
        else -> drawRect(Color(theme.bg))
    }
}

private val PRESSED = intArrayOf(android.R.attr.state_pressed)
private val NOT_PRESSED = intArrayOf()

private fun DrawScope.drawKeys(theme: KeyhavenTheme, font: Typeface = Typeface.DEFAULT, pressedIndex: Int = -1) {
    val canvas = drawContext.canvas.nativeCanvas
    val density = size.width / 360f // preview scale relative to a 360dp wide keyboard
    val keys = layoutKeys(theme, size.width, size.height)
    val rowHeight = keys.first().rect.height()
    val keyFill = KeyhavenThemes.withAlpha(theme.key, theme.keyAlpha)
    val functionalFill = KeyhavenThemes.withAlpha(theme.functional, theme.keyAlpha)
    // the same key drawing as the real keyboard, so borders, glow and shapes match exactly
    val shapes = listOf(
        KeyhavenColors.keyShape(theme, keyFill, false, density),
        KeyhavenColors.keyShape(theme, functionalFill, false, density),
        KeyhavenColors.keyShape(theme, theme.accent, true, density),
    )
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.text
        textAlign = Paint.Align.CENTER
        textSize = rowHeight * 0.42f
        typeface = if (theme.boldLetters) Typeface.create(font, Typeface.BOLD) else font
    }
    val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.hint ?: KeyhavenThemes.withAlpha(theme.text, 0x99)
        textAlign = Paint.Align.RIGHT
        textSize = rowHeight * 0.2f
        typeface = Typeface.create(font, Typeface.BOLD)
    }
    val highlight = Paint(Paint.ANTI_ALIAS_FLAG)
    keys.forEachIndexed { i, k ->
        val shape = shapes[k.kind]
        shape.position = k.rect.centerX() / size.width
        shape.setBounds(k.rect.left.toInt(), k.rect.top.toInt(), k.rect.right.toInt(), k.rect.bottom.toInt())
        if (i == pressedIndex) shape.state = PRESSED
        shape.draw(canvas)
        if (i == pressedIndex) {
            shape.state = NOT_PRESSED
            // a clear highlight, since some themes' pressed color is subtle
            val r = minOf(theme.radiusDp * density, k.rect.height() / 2)
            highlight.color = KeyhavenThemes.withAlpha(theme.text or 0xFF000000.toInt(), 0x33)
            canvas.drawRoundRect(k.rect, r, r, highlight)
        }
        // pressed keys (and 3D keycaps) sink a little, so the letter moves with them
        val sink = if (i == pressedIndex) rowHeight * 0.04f else 0f
        if (k.label != null) {
            textPaint.color = if (k.kind == KIND_ACTION) (if (isBright(theme.accent)) 0xFF202020.toInt() else -1) else theme.text
            canvas.drawText(k.label, k.rect.centerX(), k.rect.centerY() + sink - (textPaint.ascent() + textPaint.descent()) / 2, textPaint)
        }
        if (k.hint != null) canvas.drawText(k.hint, k.rect.right - k.rect.width() * 0.12f,
            k.rect.top + sink - hintPaint.ascent() + k.rect.height() * 0.06f, hintPaint)
    }
}

private fun isBright(color: Int): Boolean {
    val r = (color shr 16) and 0xFF; val g = (color shr 8) and 0xFF; val b = color and 0xFF
    return (r * 299 + g * 587 + b * 114) / 1000 > 160
}
