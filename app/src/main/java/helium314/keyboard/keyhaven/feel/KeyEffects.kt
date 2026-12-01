// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.feel

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import helium314.keyboard.keyboard.Key
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Short animations drawn over a key when it's pressed: ripple, glow, pop or sparks.
 * They're drawn on top of the finished keyboard for about a quarter second, and only while
 * something is animating, so typing speed and battery aren't affected otherwise.
 */
class KeyEffects(private val view: View) {
    data class Style(val id: String, val nameRes: Int)

    private class Active(val style: String, val rect: RectF, val start: Long, val seed: Int)

    private val active = ArrayList<Active>(8)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = view.resources.displayMetrics.density

    /** effect color, normally the theme's accent */
    var color: Int = 0xFF64B5F6.toInt()

    fun onKeyPressed(key: Key, style: String, offsetX: Int, offsetY: Int) {
        if (style == NONE) return
        val x = (key.x + offsetX).toFloat()
        val y = (key.y + offsetY).toFloat()
        val r = RectF(x, y, x + key.width, y + key.height)
        if (active.size >= 8) active.removeAt(0)
        active.add(Active(style, r, SystemClock.uptimeMillis(), Random.nextInt()))
        view.postInvalidateOnAnimation()
    }

    fun draw(canvas: Canvas) {
        if (active.isEmpty()) return
        val now = SystemClock.uptimeMillis()
        val it = active.iterator()
        while (it.hasNext()) {
            val a = it.next()
            val p = (now - a.start).toFloat() / durationOf(a.style)
            if (p >= 1f) { it.remove(); continue }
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
            }
        }
        if (active.isNotEmpty()) view.postInvalidateOnAnimation()
    }

    private fun alpha(base: Float, p: Float) = (255 * base * (1 - p) * (1 - p)).toInt().coerceIn(0, 255)

    /** a circle spreading out from the key's middle, clipped to the key */
    private fun ripple(canvas: Canvas, a: Active, p: Float) {
        val radius = hypot(a.rect.width(), a.rect.height()) / 2 * (0.3f + 0.9f * easeOut(p))
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.alpha = alpha(0.45f, p)
        canvas.save()
        canvas.clipRect(a.rect)
        canvas.drawCircle(a.rect.centerX(), a.rect.centerY(), radius, paint)
        canvas.restore()
    }

    /** a soft light around the key that fades */
    private fun glow(canvas: Canvas, a: Active, p: Float) {
        val grow = 6 * density * easeOut(p)
        val rect = RectF(a.rect).apply { inset(-grow, -grow) }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3 * density
        paint.color = color
        paint.alpha = alpha(0.9f, p)
        paint.setShadowLayer(10 * density, 0f, 0f, color)
        val r = min(rect.width(), rect.height()) * 0.25f
        canvas.drawRoundRect(rect, r, r, paint)
        paint.clearShadowLayer()
    }

    /** the key bubbles up a little and fades, like it popped */
    private fun pop(canvas: Canvas, a: Active, p: Float) {
        val scale = 1f + 0.18f * sin(PI.toFloat() * min(1f, p * 1.6f))
        val w = a.rect.width() * scale / 2
        val h = a.rect.height() * scale / 2
        val rect = RectF(a.rect.centerX() - w, a.rect.centerY() - h, a.rect.centerX() + w, a.rect.centerY() + h)
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.alpha = alpha(0.35f, p)
        val r = min(rect.width(), rect.height()) * 0.3f
        canvas.drawRoundRect(rect, r, r, paint)
    }

    /** little sparks flying out of the key */
    private fun sparks(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        val distance = max(a.rect.width(), a.rect.height()) * (0.2f + 0.9f * easeOut(p))
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.alpha = alpha(1f, p)
        repeat(10) {
            val angle = rnd.nextFloat() * 2 * PI.toFloat()
            val d = distance * (0.6f + 0.6f * rnd.nextFloat())
            val size = (1.5f + 2f * rnd.nextFloat()) * density * (1 - p * 0.6f)
            canvas.drawCircle(a.rect.centerX() + cos(angle) * d, a.rect.centerY() + sin(angle) * d * 0.8f, size, paint)
        }
    }

    private val path = android.graphics.Path()

    /** little hearts floating up from the key */
    private fun hearts(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.alpha = alpha(0.95f, p)
        repeat(3) { i ->
            val x = a.rect.centerX() + (rnd.nextFloat() - 0.5f) * a.rect.width() * 0.9f
            val y = a.rect.centerY() - a.rect.height() * (0.2f + 1.1f * easeOut(p)) * (0.7f + 0.3f * i / 2f)
            val s = (5f + 3f * rnd.nextFloat()) * density * (0.6f + 0.4f * easeOut(p))
            heart(x + sin(p * 9f + i) * 3 * density, y, s)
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

    /** warm flames licking up from the key */
    private fun fire(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        paint.style = Paint.Style.FILL
        repeat(9) {
            val start = rnd.nextFloat() * 0.3f
            val q = ((p - start) / (1 - start)).coerceIn(0f, 1f)
            if (q <= 0f) return
            val x = a.rect.left + a.rect.width() * (0.15f + 0.7f * rnd.nextFloat()) + sin(q * 12f + it) * 2 * density
            val y = a.rect.bottom - a.rect.height() * (0.1f + 1.3f * q)
            val r = (4f + 4f * rnd.nextFloat()) * density * (1 - q)
            paint.color = when { q < 0.3f -> 0xFFFFE082.toInt(); q < 0.6f -> 0xFFFFA726.toInt(); else -> 0xFFE53935.toInt() }
            paint.alpha = (230 * (1 - q)).toInt()
            canvas.drawCircle(x, y, r, paint)
        }
    }

    /** colorful bits bursting out and falling */
    private fun confetti(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        paint.style = Paint.Style.FILL
        repeat(12) {
            val angle = -PI.toFloat() * (0.1f + 0.8f * rnd.nextFloat())
            val speed = max(a.rect.width(), a.rect.height()) * (0.7f + 0.8f * rnd.nextFloat())
            val x = a.rect.centerX() + cos(angle) * speed * easeOut(p)
            val y = a.rect.centerY() + sin(angle) * speed * easeOut(p) + 40 * density * p * p
            paint.color = CONFETTI_COLORS[rnd.nextInt(CONFETTI_COLORS.size)]
            paint.alpha = alpha(1f, p)
            val w = 3 * density
            canvas.save()
            canvas.rotate(p * 540f * (if (it % 2 == 0) 1 else -1), x, y)
            canvas.drawRect(x - w, y - w * 0.5f, x + w, y + w * 0.5f, paint)
            canvas.restore()
        }
    }

    /** a ring in rainbow colors spreading out around the key */
    private fun rainbowRing(canvas: Canvas, a: Active, p: Float) {
        val radius = max(a.rect.width(), a.rect.height()) * (0.3f + 0.8f * easeOut(p))
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.5f * density * (1 - p * 0.5f)
        paint.shader = android.graphics.SweepGradient(a.rect.centerX(), a.rect.centerY(), RAINBOW_COLORS, null)
        paint.alpha = alpha(1f, p)
        canvas.drawCircle(a.rect.centerX(), a.rect.centerY(), radius, paint)
        paint.shader = null
    }

    /** a quick electric zap with little bolts */
    private fun zap(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed + (p * 6).toInt()) // the bolts flicker
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2 * density
        paint.strokeJoin = Paint.Join.MITER
        paint.color = color
        paint.alpha = alpha(1f, p)
        paint.setShadowLayer(6 * density, 0f, 0f, color)
        val reach = max(a.rect.width(), a.rect.height()) * (0.5f + 0.5f * easeOut(p))
        repeat(4) {
            val angle = rnd.nextFloat() * 2 * PI.toFloat()
            path.reset()
            path.moveTo(a.rect.centerX(), a.rect.centerY())
            for (step in 1..4) {
                val d = reach * step / 4f
                val jitter = (rnd.nextFloat() - 0.5f) * 0.6f
                path.lineTo(a.rect.centerX() + cos(angle + jitter) * d, a.rect.centerY() + sin(angle + jitter) * d)
            }
            canvas.drawPath(path, paint)
        }
        paint.clearShadowLayer()
    }

    /** see-through bubbles rising from the key */
    private fun bubbles(canvas: Canvas, a: Active, p: Float) {
        val rnd = Random(a.seed)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * density
        paint.color = color
        repeat(5) {
            val x = a.rect.left + a.rect.width() * rnd.nextFloat() + sin(p * 10f + it) * 3 * density
            val y = a.rect.centerY() - a.rect.height() * (1.2f * easeOut(p)) * (0.5f + 0.5f * rnd.nextFloat())
            val r = (3f + 4f * rnd.nextFloat()) * density
            paint.alpha = alpha(0.9f, p)
            canvas.drawCircle(x, y, r, paint)
        }
    }

    private fun easeOut(p: Float) = 1 - (1 - p) * (1 - p)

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
        const val DURATION_MS = 260f

        /** floating effects last a bit longer so they can be seen */
        fun durationOf(style: String) = when (style) {
            HEARTS, FIRE, CONFETTI, BUBBLES -> 520f
            RAINBOW, ZAP -> 340f
            else -> DURATION_MS
        }

        private val CONFETTI_COLORS = intArrayOf(0xFFEF5350.toInt(), 0xFFFFCA28.toInt(), 0xFF66BB6A.toInt(),
            0xFF42A5F5.toInt(), 0xFFAB47BC.toInt(), 0xFFFF7043.toInt())
        private val RAINBOW_COLORS = intArrayOf(0xFFFF0000.toInt(), 0xFFFFA500.toInt(), 0xFFFFFF00.toInt(), 0xFF00FF00.toInt(),
            0xFF00BFFF.toInt(), 0xFF8A2BE2.toInt(), 0xFFFF0000.toInt())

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
        )

        fun selected(prefs: SharedPreferences): String = prefs.getString(PREF, NONE) ?: NONE

        /** the effect in use: the edited theme's while trying it in the theme editor, else the chosen one */
        fun active(prefs: SharedPreferences): String =
            helium314.keyboard.keyhaven.themes.KeyhavenThemes.livePreview?.effect ?: selected(prefs)
    }
}
