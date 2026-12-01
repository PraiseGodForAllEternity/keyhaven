// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.feel

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.SystemClock
import android.view.View
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.PointerTracker
import helium314.keyboard.keyboard.internal.AbstractDrawingPreview
import helium314.keyboard.latin.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Short animations drawn over a key when it's pressed.
 *
 * They're drawn on the keyboard's see-through overlay ([view]), not on the keyboard itself, so an effect
 * only repaints the effect: the keys underneath aren't drawn again for every frame. Soft light is drawn
 * from one small pre-made glow picture instead of blur shadows, which looks softer and costs much less.
 * Nothing is created while animating, and nothing is drawn when no effect is running.
 */
class KeyEffects(private val view: View) {
    data class Style(val id: String, val nameRes: Int)

    /** [color] is picked when the key is pressed (rainbow gives each press its own); [custom] if the user chose it */
    private class Active(val style: String, val rect: RectF, val start: Long, val seed: Int, val color: Int, val custom: Boolean)

    private val active = ArrayList<Active>(MAX_ACTIVE)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val density = view.resources.displayMetrics.density
    private val path = Path()
    private val tmp = RectF()
    private val matrix = Matrix()
    private val rainbow = SweepGradient(0f, 0f, RAINBOW_COLORS, null)

    /** effect color, normally the theme's accent */
    var color: Int = 0xFF64B5F6.toInt()
    /** the user's effect color choice: [COLOR_THEME], [COLOR_RAINBOW] or a color as #AARRGGBB */
    var colorChoice: String = COLOR_THEME
    private var rainbowHue = Random.nextFloat() * 360f
        set(value) { field = value; tintCache.clear() }

    fun onKeyPressed(key: Key, style: String, offsetX: Int, offsetY: Int) {
        val x = (key.x + offsetX).toFloat()
        val y = (key.y + offsetY).toFloat()
        onPressed(RectF(x, y, x + key.width, y + key.height), style)
    }

    /** starts [style] over [r] (also used by the theme previews in settings) */
    fun onPressed(r: RectF, style: String) {
        if (style == NONE) return
        if (active.size >= MAX_ACTIVE) active.removeAt(0)
        val c = when (colorChoice) {
            COLOR_THEME -> color
            COLOR_RAINBOW -> { rainbowHue = (rainbowHue + 47f) % 360f; android.graphics.Color.HSVToColor(floatArrayOf(rainbowHue, 0.75f, 1f)) }
            else -> parseColor(colorChoice) ?: color
        }
        active.add(Active(style, RectF(r), SystemClock.uptimeMillis(), Random.nextInt(),
            c, colorChoice != COLOR_THEME))
        view.postInvalidateOnAnimation()
    }

    fun isRunning() = active.isNotEmpty()

    fun draw(canvas: Canvas) {
        if (active.isEmpty()) return
        val now = SystemClock.uptimeMillis()
        val it = active.iterator()
        while (it.hasNext()) {
            val a = it.next()
            val p = (now - a.start).toFloat() / durationOf(a.style)
            if (p >= 1f) { it.remove(); continue }
            if (p < 0f) continue
            when (a.style) {
                RIPPLE -> ripple(canvas, a, p)
                GLOW -> glow(canvas, a, p)
                POP -> pop(canvas, a, p)
                SPARKS -> sparks(canvas, a, p)
                HEARTS -> hearts(canvas, a, p)
                FIRE -> fire(canvas, a, p)
                CONFETTI -> confetti(canvas, a, p)
                RAINBOW -> rainbowRing(canvas, a, p)
                ZAP -> zap(canvas, a, p)
                BUBBLES -> bubbles(canvas, a, p)
                STARS -> stars(canvas, a, p)
                SNOW -> snow(canvas, a, p)
                SHOCKWAVE -> shockwave(canvas, a, p)
                PETALS -> petals(canvas, a, p)
                NOTES -> notes(canvas, a, p)
            }
        }
        if (active.isNotEmpty()) view.postInvalidateOnAnimation()
    }

    // ---- easing: everything starts fast and settles gently, and fades out instead of stopping ----

    /** little twinkling stars bursting out and fading */
    private fun stars(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        val f = fade(p, 0.4f)
        paint.style = Paint.Style.FILL
        repeat(7) {
            val angle = rnd.nextFloat() * 2 * PI.toFloat()
            val d = max(a.rect.width(), a.rect.height()) * (0.3f + 0.8f * rnd.nextFloat()) * easeOut(p)
            val x = a.rect.centerX() + cos(angle) * d
            val y = a.rect.centerY() + sin(angle) * d * 0.8f
            val twinkle = 0.6f + 0.4f * sin(p * 25f + it)
            val s = (3f + 3f * rnd.nextFloat()) * density * twinkle
            light(canvas, x, y, s * 3f, a.color, 0.5f * f)
            star(x, y, s, p * 180f + it * 40f)
            paint.color = a.color
            paint.alpha = a255(f)
            canvas.drawPath(path, paint)
        }
    }

    private fun star(cx: Float, cy: Float, s: Float, rotation: Float) {
        path.reset()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) s else s * 0.42f
            val ang = Math.toRadians((rotation + i * 36f - 90f).toDouble())
            val x = cx + (cos(ang) * r).toFloat(); val y = cy + (sin(ang) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    /** snowflakes drifting down from the key */
    private fun snow(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        val f = fade(p, 0.45f)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        repeat(5) {
            val x = a.rect.left + a.rect.width() * rnd.nextFloat() + sin(p * 6f + it * 2f) * 5 * density
            val y = a.rect.top + a.rect.height() * (0.2f + 1.0f * easeOut(p) * (0.6f + 0.4f * rnd.nextFloat()))
            val s = (3f + 2.5f * rnd.nextFloat()) * density
            paint.strokeWidth = 1.2f * density
            paint.color = a.color
            paint.alpha = a255(f)
            val rot = p * 90f + it * 30f
            for (k in 0 until 3) {
                val ang = Math.toRadians((rot + k * 60f).toDouble())
                val dx = (cos(ang) * s).toFloat(); val dy = (sin(ang) * s).toFloat()
                canvas.drawLine(x - dx, y - dy, x + dx, y + dy, paint)
            }
        }
        paint.strokeCap = Paint.Cap.BUTT
    }

    /** two rings rushing outward, like a shockwave */
    private fun shockwave(canvas: Canvas, a: Active, p: Float) {
        paint.style = Paint.Style.STROKE
        val reach = max(a.rect.width(), a.rect.height()) * 1.3f
        for (k in 0 until 2) {
            val q = ((p - k * 0.18f) / (1 - k * 0.18f)).coerceIn(0f, 1f)
            if (q <= 0f) continue
            paint.strokeWidth = (4f - 2.5f * q) * density
            paint.color = a.color
            paint.alpha = a255(0.9f * (1 - q) * (1 - q))
            canvas.drawCircle(a.rect.centerX(), a.rect.centerY(), reach * easeOut(q), paint)
        }
        light(canvas, a.rect.centerX(), a.rect.centerY(), a.rect.width() * 0.8f, a.color, 0.4f * fade(p, 0.1f))
    }

    /** petals floating off the key and turning */
    private fun petals(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        val f = fade(p, 0.45f)
        paint.style = Paint.Style.FILL
        repeat(5) {
            val angle = -PI.toFloat() * (0.15f + 0.7f * rnd.nextFloat())
            val d = max(a.rect.width(), a.rect.height()) * (0.4f + 0.7f * rnd.nextFloat()) * easeOut(p)
            val x = a.rect.centerX() + cos(angle) * d + sin(p * 7f + it) * 4 * density
            val y = a.rect.centerY() + sin(angle) * d + 25 * density * p * p
            val s = (3f + 2.5f * rnd.nextFloat()) * density
            paint.color = a.color
            paint.alpha = a255(0.95f * f)
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(p * 300f + it * 70f)
            canvas.scale(0.4f + 0.6f * kotlin.math.abs(cos(p * 9f + it)), 1f)
            path.reset()
            path.moveTo(0f, -s)
            path.cubicTo(s * 0.9f, -s * 0.6f, s * 0.7f, s * 0.7f, 0f, s)
            path.cubicTo(-s * 0.7f, s * 0.7f, -s * 0.9f, -s * 0.6f, 0f, -s)
            canvas.drawPath(path, paint)
            canvas.restore()
        }
    }

    /** music notes floating up, swaying */
    private fun notes(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        val f = fade(p, 0.45f)
        repeat(2) { i ->
            val q = ((p - i * 0.15f) / (1 - i * 0.15f)).coerceIn(0f, 1f)
            if (q <= 0f) return@repeat
            val x = a.rect.centerX() + (if (i == 0) -1 else 1) * a.rect.width() * 0.25f + sin(q * 8f + i) * 4 * density
            val y = a.rect.centerY() - a.rect.height() * 1.2f * easeOut(q)
            val s = (4.5f + 1.5f * rnd.nextFloat()) * density * (if (q < 0.25f) easeOutBack(q / 0.25f) else 1f)
            paint.color = a.color
            paint.alpha = a255(f)
            // note head, stem and flag
            paint.style = Paint.Style.FILL
            canvas.save()
            canvas.rotate(-20f, x, y)
            canvas.drawOval(x - s, y - s * 0.7f, x + s, y + s * 0.7f, paint)
            canvas.restore()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.4f * density
            canvas.drawLine(x + s * 0.9f, y, x + s * 0.9f, y - s * 3.2f, paint)
            canvas.drawLine(x + s * 0.9f, y - s * 3.2f, x + s * 2f, y - s * 2.4f, paint)
        }
    }
    private fun easeOut(p: Float) = 1 - (1 - p) * (1 - p) * (1 - p)
    private fun easeOutBack(p: Float): Float { val c = 1.7f; val q = p - 1; return 1 + (c + 1) * q * q * q + c * q * q }
    /** full strength for the first part, then a smooth fade */
    private fun fade(p: Float, hold: Float = 0.35f) = if (p < hold) 1f else { val q = (p - hold) / (1 - hold); 1 - q * q * (3 - 2 * q) }
    private fun a255(v: Float) = (255 * v).toInt().coerceIn(0, 255)

    // ---- soft light: one small glow picture, tinted and scaled ----
    private val tintCache = HashMap<Int, PorterDuffColorFilter>()
    private fun tint(c: Int) = tintCache.getOrPut(c or 0xFF000000.toInt()) { PorterDuffColorFilter(c or 0xFF000000.toInt(), PorterDuff.Mode.SRC_IN) }

    private fun light(canvas: Canvas, cx: Float, cy: Float, radius: Float, c: Int, alpha: Float) {
        if (radius <= 0f || alpha <= 0f) return
        spritePaint.colorFilter = tint(c)
        spritePaint.alpha = a255(alpha)
        tmp.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawBitmap(glowSprite, null, tmp, spritePaint)
    }

    /** a soft circle of color spreading from the middle, with a bright edge, kept inside the key */
    private fun ripple(canvas: Canvas, a: Active, p: Float) {
        val e = easeOut(p)
        val radius = hypot(a.rect.width(), a.rect.height()) / 2 * (0.25f + 0.85f * e)
        canvas.save()
        canvas.clipRect(a.rect)
        light(canvas, a.rect.centerX(), a.rect.centerY(), radius * 1.3f, a.color, 0.55f * fade(p, 0.2f))
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * density
        paint.color = a.color
        paint.alpha = a255(0.6f * fade(p, 0.1f))
        canvas.drawCircle(a.rect.centerX(), a.rect.centerY(), radius, paint)
        canvas.restore()
    }

    /** a soft light around the key that breathes out and fades */
    private fun glow(canvas: Canvas, a: Active, p: Float) {
        val e = easeOut(p)
        val f = fade(p, 0.25f)
        val size = max(a.rect.width(), a.rect.height()) * (0.75f + 0.35f * e)
        light(canvas, a.rect.centerX(), a.rect.centerY(), size, a.color, 0.6f * f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * density
        paint.color = a.color
        paint.alpha = a255(0.9f * f)
        val grow = 3 * density * e
        tmp.set(a.rect.left - grow, a.rect.top - grow, a.rect.right + grow, a.rect.bottom + grow)
        val r = min(tmp.width(), tmp.height()) * 0.25f
        canvas.drawRoundRect(tmp, r, r, paint)
    }

    /** the key bubbles up with a little bounce, then fades */
    private fun pop(canvas: Canvas, a: Active, p: Float) {
        val grow = if (p < 0.45f) easeOutBack(p / 0.45f) else 1f
        val scale = 1f + 0.16f * grow
        val w = a.rect.width() * scale / 2
        val h = a.rect.height() * scale / 2
        tmp.set(a.rect.centerX() - w, a.rect.centerY() - h, a.rect.centerX() + w, a.rect.centerY() + h)
        paint.style = Paint.Style.FILL
        paint.color = a.color
        paint.alpha = a255(0.4f * fade(p, 0.3f))
        val r = min(tmp.width(), tmp.height()) * 0.3f
        canvas.drawRoundRect(tmp, r, r, paint)
    }

    /** glowing sparks flying out of the key, curving down a little, with short tails */
    private fun sparks(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        val f = fade(p, 0.3f)
        val reach = max(a.rect.width(), a.rect.height()) * 1.1f
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        repeat(12) {
            val angle = rnd.nextFloat() * 2 * PI.toFloat()
            val speed = 0.55f + 0.6f * rnd.nextFloat()
            val e = easeOut(p) * speed
            val ePrev = easeOut(max(0f, p - 0.08f)) * speed
            val gravity = 22 * density
            val x = a.rect.centerX() + cos(angle) * reach * e
            val y = a.rect.centerY() + sin(angle) * reach * 0.8f * e + gravity * p * p
            val px = a.rect.centerX() + cos(angle) * reach * ePrev
            val py = a.rect.centerY() + sin(angle) * reach * 0.8f * ePrev + gravity * (p - 0.08f).coerceAtLeast(0f).let { q -> q * q }
            paint.strokeWidth = 1.6f * density
            paint.color = a.color
            paint.alpha = a255(0.7f * f)
            canvas.drawLine(px, py, x, y, paint)
            light(canvas, x, y, (5f + 3f * rnd.nextFloat()) * density, a.color, f)
        }
        paint.strokeCap = Paint.Cap.BUTT
    }

    /** little hearts popping out and floating up, swaying */
    private fun hearts(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        paint.style = Paint.Style.FILL
        val f = fade(p, 0.45f)
        repeat(3) { i ->
            val delay = i * 0.12f
            val q = ((p - delay) / (1 - delay)).coerceIn(0f, 1f)
            if (q <= 0f) return@repeat
            val grow = if (q < 0.3f) easeOutBack(q / 0.3f) else 1f
            val x = a.rect.centerX() + (rnd.nextFloat() - 0.5f) * a.rect.width() * 0.9f + sin(q * 7f + i * 2f) * 4 * density
            val y = a.rect.centerY() - a.rect.height() * (0.15f + 1.2f * easeOut(q))
            val s = (5f + 3f * rnd.nextFloat()) * density * grow
            light(canvas, x, y, s * 2.6f, a.color, 0.35f * f)
            paint.color = a.color
            paint.alpha = a255(0.95f * f)
            heart(x, y, s)
            canvas.drawPath(path, paint)
        }
    }

    private fun heart(cx: Float, cy: Float, s: Float) {
        path.reset()
        path.moveTo(cx, cy + s)
        path.cubicTo(cx - s * 1.6f, cy - s * 0.2f, cx - s * 0.7f, cy - s * 1.4f, cx, cy - s * 0.45f)
        path.cubicTo(cx + s * 0.7f, cy - s * 1.4f, cx + s * 1.6f, cy - s * 0.2f, cx, cy + s)
        path.close()
    }

    /** soft flames rising and flickering, yellow at the heart and red at the tips */
    private fun fire(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        repeat(14) {
            val start = rnd.nextFloat() * 0.35f
            val q = ((p - start) / (1 - start)).coerceIn(0f, 1f)
            if (q <= 0f || q >= 1f) return@repeat
            val sway = sin(q * 10f + it * 1.7f) * 3 * density * q
            val x = a.rect.left + a.rect.width() * (0.2f + 0.6f * rnd.nextFloat()) + sway
            val y = a.rect.bottom - a.rect.height() * (0.15f + 1.35f * easeOut(q))
            val r = (7f + 6f * rnd.nextFloat()) * density * (1 - q * 0.75f)
            // classic flames, or flames in the chosen color: pale at the heart, deeper at the tips
            val c = if (a.custom) when {
                q < 0.25f -> androidx.core.graphics.ColorUtils.blendARGB(a.color, -1, 0.6f)
                q < 0.55f -> a.color
                else -> androidx.core.graphics.ColorUtils.blendARGB(a.color, 0xFF000000.toInt(), 0.3f)
            } else when { q < 0.25f -> 0xFFFFE9A8.toInt(); q < 0.55f -> 0xFFFFA726.toInt(); else -> 0xFFE53935.toInt() }
            light(canvas, x, y, r, c, 0.9f * (1 - q))
        }
    }

    /** colorful bits bursting up, spinning and drifting down */
    private fun confetti(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        paint.style = Paint.Style.FILL
        val f = fade(p, 0.5f)
        repeat(16) {
            val angle = -PI.toFloat() * (0.08f + 0.84f * rnd.nextFloat())
            val speed = max(a.rect.width(), a.rect.height()) * (0.8f + 0.9f * rnd.nextFloat())
            val e = easeOut(min(1f, p * 1.4f))
            val x = a.rect.centerX() + cos(angle) * speed * e + sin(p * 8f + it) * 2 * density
            val y = a.rect.centerY() + sin(angle) * speed * e + 50 * density * p * p
            // party colors, or shades around the chosen color
            val pick = rnd.nextInt(CONFETTI_COLORS.size)
            paint.color = if (a.custom) helium314.keyboard.keyhaven.themes.ThemeAnimation.hueShift(a.color, (pick - 2.5f) * 12f)
                else CONFETTI_COLORS[pick]
            paint.alpha = a255(f)
            val w = (2.5f + 1.5f * rnd.nextFloat()) * density
            canvas.save()
            canvas.rotate(p * 720f * (if (it % 2 == 0) 1 else -1) + rnd.nextFloat() * 180f, x, y)
            // pieces flip as they spin, so they look like paper catching the light
            val flip = 0.35f + 0.65f * kotlin.math.abs(cos(p * 12f + it))
            if (it % 4 == 0) canvas.drawCircle(x, y, w * 0.7f, paint)
            else canvas.drawRect(x - w, y - w * 0.45f * flip, x + w, y + w * 0.45f * flip, paint)
            canvas.restore()
        }
    }

    /** a turning ring in rainbow colors spreading out around the key */
    private fun rainbowRing(canvas: Canvas, a: Active, p: Float) {
        val e = easeOut(p)
        val radius = max(a.rect.width(), a.rect.height()) * (0.3f + 0.75f * e)
        matrix.setRotate(p * 240f)
        matrix.postTranslate(a.rect.centerX(), a.rect.centerY())
        rainbow.setLocalMatrix(matrix)
        paint.shader = rainbow
        paint.style = Paint.Style.STROKE
        val f = fade(p, 0.2f)
        // a soft wide ring under a crisp thin one
        paint.strokeWidth = 7f * density * (1 - p * 0.5f)
        paint.alpha = a255(0.25f * f)
        canvas.drawCircle(a.rect.centerX(), a.rect.centerY(), radius, paint)
        paint.strokeWidth = 2.5f * density * (1 - p * 0.4f)
        paint.alpha = a255(f)
        canvas.drawCircle(a.rect.centerX(), a.rect.centerY(), radius, paint)
        paint.shader = null
    }

    /** a quick electric zap: crackling bolts with a soft glow */
    private fun zap(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed + (p * 7).toInt()) // the bolts flicker
        val f = fade(p, 0.3f)
        val reach = max(a.rect.width(), a.rect.height()) * (0.55f + 0.5f * easeOut(p))
        light(canvas, a.rect.centerX(), a.rect.centerY(), max(a.rect.width(), a.rect.height()) * 0.9f, a.color, 0.45f * f)
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeCap = Paint.Cap.ROUND
        repeat(4) {
            val angle = rnd.nextFloat() * 2 * PI.toFloat()
            path.reset()
            path.moveTo(a.rect.centerX(), a.rect.centerY())
            for (step in 1..5) {
                val d = reach * step / 5f
                val jitter = (rnd.nextFloat() - 0.5f) * 0.7f
                path.lineTo(a.rect.centerX() + cos(angle + jitter) * d, a.rect.centerY() + sin(angle + jitter) * d)
            }
            paint.color = a.color
            paint.strokeWidth = 5f * density
            paint.alpha = a255(0.3f * f)
            canvas.drawPath(path, paint)
            paint.color = 0xFFFFFFFF.toInt()
            paint.strokeWidth = 1.4f * density
            paint.alpha = a255(f)
            canvas.drawPath(path, paint)
        }
        paint.strokeCap = Paint.Cap.BUTT
    }

    /** see-through bubbles rising from the key, wobbling, with a shine */
    private fun bubbles(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        val f = fade(p, 0.45f)
        repeat(6) {
            val delay = rnd.nextFloat() * 0.25f
            val q = ((p - delay) / (1 - delay)).coerceIn(0f, 1f)
            if (q <= 0f) return@repeat
            val x = a.rect.left + a.rect.width() * rnd.nextFloat() + sin(q * 9f + it) * 3 * density
            val y = a.rect.centerY() - a.rect.height() * 1.3f * easeOut(q) * (0.5f + 0.5f * rnd.nextFloat())
            val r = (3f + 4.5f * rnd.nextFloat()) * density * (if (q < 0.25f) easeOutBack(q / 0.25f) else 1f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.3f * density
            paint.color = a.color
            paint.alpha = a255(0.85f * f)
            canvas.drawCircle(x, y, r, paint)
            paint.style = Paint.Style.FILL
            paint.color = 0xFFFFFFFF.toInt()
            paint.alpha = a255(0.7f * f)
            canvas.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.22f, paint)
        }
    }

    companion object {
        const val PREF = "keyhaven_key_effect"
        const val NONE = "none"
        const val RIPPLE = "ripple"
        const val GLOW = "glow"
        const val POP = "pop"
        const val SPARKS = "sparks"
        const val HEARTS = "hearts"
        const val FIRE = "fire"
        const val CONFETTI = "confetti"
        const val RAINBOW = "rainbow"
        const val ZAP = "zap"
        const val BUBBLES = "bubbles"
        const val STARS = "stars"
        const val SNOW = "snow"
        const val SHOCKWAVE = "shockwave"
        const val PETALS = "petals"
        const val NOTES = "notes"
        const val DURATION_MS = 300f
        private const val MAX_ACTIVE = 10

        /** floating effects last longer so they can be seen; quick ones stay snappy for fast typing */
        fun durationOf(style: String) = when (style) {
            HEARTS, CONFETTI, PETALS, NOTES, SNOW -> 700f
            STARS -> 560f
            SHOCKWAVE -> 420f
            FIRE, BUBBLES -> 620f
            SPARKS -> 480f
            RAINBOW, ZAP -> 380f
            RIPPLE, GLOW -> 340f
            else -> DURATION_MS
        }

        private val CONFETTI_COLORS = intArrayOf(0xFFEF5350.toInt(), 0xFFFFCA28.toInt(), 0xFF66BB6A.toInt(),
            0xFF42A5F5.toInt(), 0xFFAB47BC.toInt(), 0xFFFF7043.toInt())
        private val RAINBOW_COLORS = intArrayOf(0xFFFF3B30.toInt(), 0xFFFF9500.toInt(), 0xFFFFCC00.toInt(), 0xFF34C759.toInt(),
            0xFF00C7FF.toInt(), 0xFFAF52DE.toInt(), 0xFFFF3B30.toInt())

        /** a white dot fading softly to nothing, drawn once and reused for all soft light */
        val glowSprite: Bitmap by lazy {
            val size = 64
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { b ->
                val half = size / 2f
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.shader = RadialGradient(half, half, half,
                    intArrayOf(0xFFFFFFFF.toInt(), 0xB3FFFFFF.toInt(), 0x40FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.25f, 0.6f, 1f), Shader.TileMode.CLAMP)
                Canvas(b).drawCircle(half, half, half, p)
            }
        }

        val STYLES = listOf(
            Style(NONE, R.string.effect_none),
            Style(RIPPLE, R.string.effect_ripple),
            Style(GLOW, R.string.effect_glow),
            Style(POP, R.string.effect_pop),
            Style(SPARKS, R.string.effect_sparks),
            Style(HEARTS, R.string.effect_hearts),
            Style(FIRE, R.string.effect_fire),
            Style(CONFETTI, R.string.effect_confetti),
            Style(RAINBOW, R.string.effect_rainbow),
            Style(ZAP, R.string.effect_zap),
            Style(BUBBLES, R.string.effect_bubbles),
            Style(STARS, R.string.effect_stars),
            Style(SNOW, R.string.effect_snow),
            Style(SHOCKWAVE, R.string.effect_shockwave),
            Style(PETALS, R.string.effect_petals),
            Style(NOTES, R.string.effect_notes),
        )

        fun selected(prefs: SharedPreferences): String = prefs.getString(PREF, NONE) ?: NONE

        /** effect color: the theme's, a new color on every press, or one the user picked (#AARRGGBB) */
        const val PREF_COLOR = "keyhaven_effect_color"
        const val COLOR_THEME = "theme"
        const val COLOR_RAINBOW = "rainbow"

        fun colorChoice(prefs: SharedPreferences): String = prefs.getString(PREF_COLOR, COLOR_THEME) ?: COLOR_THEME

        fun parseColor(s: String): Int? = runCatching { android.graphics.Color.parseColor(s) }.getOrNull()

        fun colorString(c: Int) = String.format("#%08X", c)

        /** one-tap effect colors */
        val COLOR_PRESETS = listOf(0xFFFFFFFF, 0xFFFFD700, 0xFFFF4D8D, 0xFFFF3B30, 0xFFFF9500, 0xFF34C759, 0xFF00E5FF,
            0xFF2979FF, 0xFFAF52DE, 0xFF39FF14).map { it.toInt() }

        /** the effect in use: the edited theme's while trying it in the theme editor, else the chosen one */
        fun active(prefs: SharedPreferences): String =
            helium314.keyboard.keyhaven.themes.KeyhavenThemes.livePreview?.effect ?: selected(prefs)
    }
}

/** Puts [KeyEffects] on the keyboard's see-through overlay, in keyboard coordinates. */
class KeyEffectsPreview(private val effects: KeyEffects) : AbstractDrawingPreview() {
    override fun drawPreview(canvas: Canvas) = effects.draw(canvas)
    override fun onDeallocateMemory() {}
    override fun setPreviewPosition(tracker: PointerTracker) {}
}
