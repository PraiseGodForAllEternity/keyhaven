// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import helium314.keyboard.latin.utils.prefs
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

/**
 * A miniature keyboard drawn with a theme's colors and key shapes, for the gallery and the editor.
 * [image] is the theme's (processed) background picture, if it has one.
 */
@Composable
fun ThemePreview(theme: KeyhavenTheme, image: Bitmap?, modifier: Modifier = Modifier, animate: Boolean = false) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val animation = remember(theme) { KeyhavenThemes.animationFor(theme) }
    // the theme's font, or the keyboard's current one if the theme keeps it
    val typeface = remember(theme.font) {
        helium314.keyboard.keyhaven.feel.KeyFonts.typeface(ctx, theme.font ?: helium314.keyboard.keyhaven.feel.KeyFonts.selected(ctx.prefs()))
            ?: Typeface.DEFAULT
    }
    // in the editor, tapping the preview shows the key press effect
    val effects = remember { if (animate) helium314.keyboard.keyhaven.feel.KeyEffects(android.view.View(ctx)) else null }
    val effectStyle = theme.effect ?: helium314.keyboard.keyhaven.feel.KeyEffects.selected(ctx.prefs())
    var tick by remember { mutableLongStateOf(0L) }
    // a still frame in the gallery, moving in the editor
    var time by remember { mutableLongStateOf(2500L) }
    if (animate && animation != null) LaunchedEffect(animation) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { time = 2500L + it - start }
    }
    val tapModifier = if (effects == null) Modifier else Modifier.pointerInput(theme) {
        detectTapGestures { pos ->
            val w = size.width / 10f; val h = size.height / 4f
            effects.color = theme.outline
            effects.colorChoice = helium314.keyboard.keyhaven.feel.KeyEffects.colorChoice(ctx.prefs())
            effects.onPressed(RectF(pos.x - w / 2, pos.y - h / 2, pos.x + w / 2, pos.y + h / 2),
                effectStyle.takeIf { it != helium314.keyboard.keyhaven.feel.KeyEffects.NONE } ?: helium314.keyboard.keyhaven.feel.KeyEffects.RIPPLE)
            tick++
        }
    }
    // keep drawing frames while an effect runs
    var frame by remember { mutableLongStateOf(0L) }
    if (effects != null) LaunchedEffect(tick) { while (effects.isRunning()) withFrameMillis { frame = it } }
    Canvas(modifier.then(tapModifier)) {
        frame.let { } // redraw on each effect frame
        drawBackground(theme, image)
        animation?.draw(drawContext.canvas.nativeCanvas, size.width.toInt(), size.height.toInt(), time, size.width / 360f)
        drawKeys(theme, typeface)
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

private fun DrawScope.drawKeys(theme: KeyhavenTheme, font: Typeface = Typeface.DEFAULT) {
    val canvas = drawContext.canvas.nativeCanvas
    val density = size.width / 360f // preview scale relative to a 360dp wide keyboard
    val base = size.width * 0.012f
    // the theme's key spacing, across and between rows
    val pad = base * theme.gapX
    val padY = base * theme.gapY
    val rowHeight = (size.height - padY) / 4
    val keyWidth = (size.width - pad) / 10
    val keyFill = KeyhavenThemes.withAlpha(theme.key, theme.keyAlpha)
    val functionalFill = KeyhavenThemes.withAlpha(theme.functional, theme.keyAlpha)
    // the same key drawing as the real keyboard, so borders, glow and shapes match exactly
    val keyShape = KeyhavenColors.keyShape(theme, keyFill, false, density)
    val functionalShape = KeyhavenColors.keyShape(theme, functionalFill, false, density)
    val actionShape = KeyhavenColors.keyShape(theme, theme.accent, true, density)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.text
        textAlign = Paint.Align.CENTER
        textSize = rowHeight * 0.38f
        typeface = if (theme.boldLetters) Typeface.create(font, Typeface.BOLD) else font
    }
    val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.hint ?: KeyhavenThemes.withAlpha(theme.text, 0x99)
        textAlign = Paint.Align.RIGHT
        textSize = rowHeight * 0.2f
        typeface = Typeface.DEFAULT_BOLD
    }
    val rect = RectF()

    fun key(x: Float, y: Float, w: Float, fill: Int, label: String?, action: Boolean = false, hint: String? = null) {
        rect.set(x + pad, y + padY, x + w, y + rowHeight)
        val shape = if (action) actionShape else if (fill == functionalFill && fill != keyFill) functionalShape else keyShape
        shape.position = rect.centerX() / size.width
        shape.setBounds(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
        shape.draw(canvas)
        if (label != null) {
            textPaint.color = if (action) (if (isBright(fill)) 0xFF202020.toInt() else -1) else theme.text
            canvas.drawText(label, rect.centerX(), rect.centerY() - (textPaint.ascent() + textPaint.descent()) / 2, textPaint)
        }
        if (hint != null) canvas.drawText(hint, rect.right - rect.width() * 0.12f, rect.top - hintPaint.ascent() + rect.height() * 0.06f, hintPaint)
    }

    ROWS.forEachIndexed { row, letters ->
        val y = row * rowHeight
        var x = (10 - letters.length) * keyWidth / 2
        if (row == 2) {
            key(0f, y, keyWidth * 1.5f, functionalFill, "⇧")
            x = keyWidth * 1.5f
        }
        letters.forEachIndexed { i, ch ->
            key(x, y, keyWidth, keyFill, ch.toString(), hint = if (row == 0) ((i + 1) % 10).toString() else null); x += keyWidth
        }
        if (row == 2) key(x, y, keyWidth * 1.5f, functionalFill, "⌫")
    }
    val y = 3 * rowHeight
    key(0f, y, keyWidth * 1.5f, functionalFill, "?123")
    key(keyWidth * 1.5f, y, keyWidth, functionalFill, ",")
    key(keyWidth * 2.5f, y, keyWidth * 5f, keyFill, null)
    key(keyWidth * 7.5f, y, keyWidth, functionalFill, ".")
    key(keyWidth * 8.5f, y, keyWidth * 1.5f, theme.accent, "↵", action = true)
}

private fun isBright(color: Int): Boolean {
    val r = (color shr 16) and 0xFF; val g = (color shr 8) and 0xFF; val b = color and 0xFF
    return (r * 299 + g * 587 + b * 114) / 1000 > 160
}
