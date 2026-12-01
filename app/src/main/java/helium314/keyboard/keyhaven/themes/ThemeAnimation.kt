// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.os.PowerManager
import android.os.SystemClock
import helium314.keyboard.latin.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Moving backgrounds for themes: snow, stars, rain, bubbles, fireflies, flowing colors, petals, northern lights,
 * digital rain, embers, hearts and waves.
 * [draw] paints one frame for a time in milliseconds, so the same code drives the keyboard
 * (through [AnimatedBackground]) and the previews in settings.
 */
class ThemeAnimation(private val kind: String, private val color: Int, private val bg: Int, private val bg2: Int) {
    private class Particle(var x: Float, var y: Float, val size: Float, val speed: Float, val phase: Float)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = android.graphics.Path()
    private var particles: List<Particle> = emptyList()
    private var width = 0
    private var height = 0

    private fun setup(w: Int, h: Int) {
        if (w == width && h == height && particles.isNotEmpty()) return
        width = w; height = h
        val rnd = Random(kind.hashCode())
        val count = when (kind) { SNOW -> 60; STARS -> 70; RAIN -> 70; BUBBLES -> 22; FIREFLIES -> 26
            SAKURA -> 28; MATRIX -> 34; EMBERS -> 40; HEARTS -> 18; else -> 0 }
        particles = List(count) {
            Particle(rnd.nextFloat() * w, rnd.nextFloat() * h, 0.4f + rnd.nextFloat() * 0.6f,
                0.5f + rnd.nextFloat() * 0.5f, rnd.nextFloat() * 2 * PI.toFloat())
        }
    }

    /** Paints the moving layer (not the base background) at [timeMs]; [density] scales sizes. */
    fun draw(canvas: Canvas, w: Int, h: Int, timeMs: Long, density: Float) {
        if (w <= 0 || h <= 0) return
        setup(w, h)
        val t = timeMs / 1000f
        when (kind) {
            SNOW -> particles.forEach { p ->
                val y = (p.y + t * 28 * density * p.speed) % (h + 10 * density) - 5 * density
                val x = (p.x + sin(t * 0.8f + p.phase) * 14 * density + w) % w
                paint.color = withAlpha(0xFFFFFFFF.toInt(), (140 + 115 * p.size).toInt())
                canvas.drawCircle(x, y, (1.2f + 2.4f * p.size) * density, paint)
            }
            STARS -> {
                particles.forEach { p ->
                    val twinkle = 0.35f + 0.65f * abs(sin(t * (0.6f + p.speed) + p.phase))
                    paint.color = withAlpha(0xFFFFFFFF.toInt(), (255 * twinkle).toInt())
                    canvas.drawCircle(p.x, p.y, (0.6f + 1.4f * p.size) * density, paint)
                }
                // a shooting star every 6 seconds
                val cycle = (t % 6f) / 6f
                if (cycle < 0.18f) {
                    val k = cycle / 0.18f
                    val sx = w * (0.15f + 0.7f * k)
                    val sy = h * (0.1f + 0.35f * k)
                    val len = 40 * density
                    paint.strokeWidth = 2 * density
                    paint.shader = LinearGradient(sx, sy, sx - len, sy - len * 0.5f,
                        withAlpha(color, (255 * (1 - k)).toInt()), 0, Shader.TileMode.CLAMP)
                    canvas.drawLine(sx, sy, sx - len, sy - len * 0.5f, paint)
                    paint.shader = null
                }
            }
            RAIN -> {
                paint.strokeWidth = 1.3f * density
                particles.forEach { p ->
                    val len = (10 + 10 * p.size) * density
                    val y = (p.y + t * 420 * density * p.speed) % (h + len) - len
                    val x = (p.x + y * 0.12f) % w
                    paint.color = withAlpha(color, (90 + 90 * p.size).toInt())
                    canvas.drawLine(x, y, x - len * 0.12f, y + len, paint)
                }
            }
            BUBBLES -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f * density
                particles.forEach { p ->
                    val r = (6 + 14 * p.size) * density
                    val y = h + r - ((p.y + t * 30 * density * p.speed) % (h + 2 * r))
                    val x = p.x + sin(t * 1.2f + p.phase) * 8 * density
                    paint.color = withAlpha(0xFFFFFFFF.toInt(), 150)
                    canvas.drawCircle(x, y, r, paint)
                    // shine
                    paint.style = Paint.Style.FILL
                    paint.color = withAlpha(0xFFFFFFFF.toInt(), 120)
                    canvas.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.22f, paint)
                    paint.style = Paint.Style.STROKE
                }
                paint.style = Paint.Style.FILL
            }
            FIREFLIES -> particles.forEach { p ->
                val x = p.x + sin(t * 0.5f * p.speed + p.phase) * 30 * density
                val y = p.y + cos(t * 0.4f * p.speed + p.phase * 1.7f) * 20 * density
                val glow = 0.3f + 0.7f * abs(sin(t * 1.3f * p.speed + p.phase))
                val r = (3 + 4 * p.size) * density
                paint.shader = RadialGradient(x, y, r * 2.5f, intArrayOf(withAlpha(color, (230 * glow).toInt()), 0),
                    null, Shader.TileMode.CLAMP)
                canvas.drawCircle(x, y, r * 2.5f, paint)
                paint.shader = null
            }
            FLOW -> {
                // colors slowly sliding across, like a lava lamp
                val shift = (sin(t * 0.25f) * 0.5f + 0.5f)
                val angle = t * 0.15f
                val cx = w / 2f + cos(angle) * w * 0.6f
                val cy = h / 2f + sin(angle) * h * 0.6f
                paint.shader = LinearGradient(cx, cy, w - cx, h - cy,
                    intArrayOf(bg, mix(bg2, color, shift * 0.5f), bg2), null, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                paint.shader = null
            }
            SAKURA -> particles.forEach { p ->
                // petals drifting down and turning
                val y = (p.y + t * 34 * density * p.speed) % (h + 20 * density) - 10 * density
                val x = (p.x + sin(t * 0.9f + p.phase) * 22 * density + t * 10 * density + w) % w
                val s = (3f + 3f * p.size) * density
                paint.color = withAlpha(color, (170 + 70 * p.size).toInt())
                canvas.save()
                canvas.rotate((t * 70 * p.speed + p.phase * 57f) % 360f, x, y)
                canvas.drawOval(x - s, y - s * 0.55f, x + s, y + s * 0.55f, paint)
                canvas.restore()
            }
            AURORA -> {
                // soft bands of light waving slowly across the sky
                paint.style = Paint.Style.FILL
                for (band in 0 until 3) {
                    path.reset()
                    val baseY = h * (0.25f + band * 0.18f)
                    val amp = h * 0.08f
                    path.moveTo(0f, baseY)
                    var x = 0f
                    while (x <= w) {
                        path.lineTo(x, baseY + sin(x / w * 6f + t * (0.5f + band * 0.2f) + band) * amp)
                        x += w / 24f
                    }
                    path.lineTo(w.toFloat(), baseY + h * 0.3f)
                    path.lineTo(0f, baseY + h * 0.3f)
                    path.close()
                    val c = if (band == 1) hueShift(color, 50f) else color
                    paint.shader = LinearGradient(0f, baseY - amp, 0f, baseY + h * 0.3f,
                        intArrayOf(withAlpha(c, 110), withAlpha(c, 0)), null, Shader.TileMode.CLAMP)
                    canvas.drawPath(path, paint)
                }
                paint.shader = null
            }
            MATRIX -> {
                // columns of falling characters, brightest at the front
                paint.textSize = 12 * density
                paint.typeface = android.graphics.Typeface.MONOSPACE
                val step = 13 * density
                particles.forEachIndexed { i, p ->
                    val x = (i + 0.5f) * w / particles.size
                    val head = (p.y + t * 90 * density * p.speed) % (h + step * 12)
                    for (k in 0 until 10) {
                        val y = head - k * step
                        if (y < -step || y > h + step) continue
                        val ch = MATRIX_CHARS[((t * 8).toInt() * (k + 1) + i * 7 + k) % MATRIX_CHARS.length]
                        paint.color = if (k == 0) withAlpha(0xFFFFFFFF.toInt(), 230) else withAlpha(color, 220 - k * 20)
                        canvas.drawText(ch.toString(), x, y, paint)
                    }
                }
                paint.typeface = null
            }
            EMBERS -> particles.forEach { p ->
                // glowing sparks rising from a fire below
                val travel = h + 20 * density
                val y = h + 10 * density - ((p.y + t * 45 * density * p.speed) % travel)
                val x = p.x + sin(t * 1.5f * p.speed + p.phase) * 12 * density
                val life = 1f - (h - y) / travel
                val r = (1.2f + 2.2f * p.size) * density
                paint.shader = RadialGradient(x, y, r * 3f, intArrayOf(withAlpha(color, (240 * life).toInt().coerceAtLeast(0)), 0),
                    null, Shader.TileMode.CLAMP)
                canvas.drawCircle(x, y, r * 3f, paint)
                paint.shader = null
            }
            HEARTS -> particles.forEach { p ->
                // hearts floating up and swaying
                val s = (5f + 6f * p.size) * density
                val y = h + s - ((p.y + t * 26 * density * p.speed) % (h + 2 * s))
                val x = p.x + sin(t * 1.1f + p.phase) * 10 * density
                paint.color = withAlpha(color, (120 + 100 * p.size).toInt())
                path.reset()
                path.moveTo(x, y + s)
                path.cubicTo(x - s * 1.6f, y - s * 0.2f, x - s * 0.7f, y - s * 1.4f, x, y - s * 0.45f)
                path.cubicTo(x + s * 0.7f, y - s * 1.4f, x + s * 1.6f, y - s * 0.2f, x, y + s)
                canvas.drawPath(path, paint)
            }
            WAVES -> {
                // layers of waves rolling along the bottom
                paint.style = Paint.Style.FILL
                for (layer in 0 until 3) {
                    path.reset()
                    val baseY = h * (0.55f + layer * 0.14f)
                    val amp = (5f + layer * 2f) * density
                    val speed = 0.8f + layer * 0.4f
                    path.moveTo(0f, h.toFloat())
                    var x = 0f
                    while (x <= w) {
                        path.lineTo(x, baseY + sin(x / w * (4f + layer) * PI.toFloat() + t * speed * (if (layer % 2 == 0) 1 else -1)) * amp)
                        x += w / 32f
                    }
                    path.lineTo(w.toFloat(), h.toFloat())
                    path.close()
                    paint.color = withAlpha(if (layer == 1) hueShift(color, -25f) else color, 50 + layer * 25)
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    companion object {
        const val NONE = "none"
        const val SNOW = "snow"
        const val STARS = "stars"
        const val RAIN = "rain"
        const val BUBBLES = "bubbles"
        const val FIREFLIES = "fireflies"
        const val FLOW = "flow"
        const val SAKURA = "sakura"
        const val AURORA = "aurora"
        const val MATRIX = "matrix"
        const val EMBERS = "embers"
        const val HEARTS = "hearts"
        const val WAVES = "waves"
        private const val MATRIX_CHARS = "01アイウエオカキクケコサシスセソ<>{}=+*#"

        val KINDS = listOf(NONE to R.string.anim_none, SNOW to R.string.anim_snow, STARS to R.string.anim_stars,
            RAIN to R.string.anim_rain, BUBBLES to R.string.anim_bubbles, FIREFLIES to R.string.anim_fireflies,
            FLOW to R.string.anim_flow, SAKURA to R.string.anim_sakura, AURORA to R.string.anim_aurora,
            MATRIX to R.string.anim_matrix, EMBERS to R.string.anim_embers, HEARTS to R.string.anim_hearts, WAVES to R.string.anim_waves)

        /** the same color with its hue turned by [degrees], for a second matching shade */
        fun hueShift(color: Int, degrees: Float): Int {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(color, hsv)
            hsv[0] = (hsv[0] + degrees + 360f) % 360f
            return android.graphics.Color.HSVToColor(hsv)
        }

        fun withAlpha(color: Int, alpha: Int) = (alpha.coerceIn(0, 255) shl 24) or (color and 0xFFFFFF)

        fun mix(a: Int, b: Int, f: Float): Int {
            fun ch(c: Int, s: Int) = (c shr s) and 0xFF
            fun m(s: Int) = (ch(a, s) + (ch(b, s) - ch(a, s)) * f).toInt()
            return (0xFF shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
        }
    }
}

/**
 * Keyboard background that animates: the theme's normal background with a [ThemeAnimation] on top.
 * Runs at about 30 frames a second while visible, and stands still in battery saver mode.
 */
class AnimatedBackground(context: Context, private val base: Drawable?, private val baseColor: Int,
                         private val animation: ThemeAnimation) : Drawable(), Animatable, Runnable {
    private val density = context.resources.displayMetrics.density
    private val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val start = SystemClock.uptimeMillis()
    private var running = false
    private var frozenAt = 0L

    override fun draw(canvas: Canvas) {
        if (base != null) { base.bounds = bounds; base.draw(canvas) } else canvas.drawColor(baseColor)
        val saver = power?.isPowerSaveMode == true
        val time = if (saver) frozenAt else (SystemClock.uptimeMillis() - start).also { frozenAt = it }
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        animation.draw(canvas, bounds.width(), bounds.height(), time, density)
        canvas.restore()
        if (running && !saver) scheduleSelf(this, SystemClock.uptimeMillis() + FRAME_MS)
    }

    override fun run() = invalidateSelf()

    override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        val changed = super.setVisible(visible, restart)
        if (visible) start() else stop()
        return changed
    }

    override fun start() {
        if (running) return
        running = true
        invalidateSelf()
    }

    override fun stop() {
        running = false
        unscheduleSelf(this)
    }

    override fun isRunning() = running
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE

    companion object { const val FRAME_MS = 33L }
}
