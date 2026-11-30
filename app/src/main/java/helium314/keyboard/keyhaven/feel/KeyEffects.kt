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
            val p = (now - a.start).toFloat() / DURATION_MS
            if (p >= 1f) { it.remove(); continue }
            when (a.style) {
                RIPPLE -> ripple(canvas, a, p)
                GLOW -> glow(canvas, a, p)
                POP -> pop(canvas, a, p)
                SPARKS -> sparks(canvas, a, p)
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

    private fun easeOut(p: Float) = 1 - (1 - p) * (1 - p)

    companion object {
        const val PREF = "keyhaven_key_effect"
        const val NONE = "none"
        const val RIPPLE = "ripple"
        const val GLOW = "glow"
        const val POP = "pop"
        const val SPARKS = "sparks"
        const val DURATION_MS = 260f

        val STYLES = listOf(
            Style(NONE, R.string.effect_none),
            Style(RIPPLE, R.string.effect_ripple),
            Style(GLOW, R.string.effect_glow),
            Style(POP, R.string.effect_pop),
            Style(SPARKS, R.string.effect_sparks),
        )

        fun selected(prefs: SharedPreferences): String = prefs.getString(PREF, NONE) ?: NONE
    }
}
