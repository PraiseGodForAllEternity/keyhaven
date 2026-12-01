// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.os.PowerManager
import android.os.SystemClock
import android.view.Choreographer
import helium314.keyboard.keyhaven.feel.KeyEffects
import helium314.keyboard.latin.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Moving backgrounds for themes: snow, stars, rain, bubbles, fireflies, flowing colors, petals, northern lights,
 * digital rain, embers, hearts and waves.
 *
 * [draw] paints one frame for a time in milliseconds, so the same code drives the keyboard
 * (through [AnimatedBackground]) and the previews in settings. Particles have depth: near ones are bigger,
 * brighter and faster than far ones, which makes the motion feel deep and calm. Soft light comes from one
 * small pre-made glow picture, and gradients are made once per size, so a frame creates nothing new.
 */
class ThemeAnimation(private val kind: String, private val color: Int, private val bg: Int, private val bg2: Int) {
    /** [z] is depth, 0 far away to 1 close */
    private class Particle(val x: Float, val y: Float, val z: Float, val phase: Float, val r: Float)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val rect = RectF()
    private var particles: List<Particle> = emptyList()
    private var width = 0
    private var height = 0
    private var bandShaders: List<Shader> = emptyList()
    private val tints = HashMap<Int, PorterDuffColorFilter>()

    private fun setup(w: Int, h: Int) {
        if (w == width && h == height && (particles.isNotEmpty() || count() == 0)) return
        width = w; height = h
        val rnd = Random(kind.hashCode())
        particles = List(count()) {
            Particle(rnd.nextFloat() * w, rnd.nextFloat() * h, rnd.nextFloat(), rnd.nextFloat() * 2 * PI.toFloat(), rnd.nextFloat())
        }
        bandShaders = when (kind) {
            AURORA -> List(3) { band ->
                val baseY = h * (0.22f + band * 0.17f)
                val c = if (band == 1) hueShift(color, 50f) else if (band == 2) hueShift(color, -30f) else color
                LinearGradient(0f, baseY - h * 0.1f, 0f, baseY + h * 0.38f,
                    intArrayOf(withAlpha(c, 0), withAlpha(c, 120), withAlpha(c, 0)), floatArrayOf(0f, 0.25f, 1f), Shader.TileMode.CLAMP)
            }
            else -> emptyList()
        }
    }

    private fun count() = when (kind) {
        SNOW -> 70; STARS -> 80; RAIN -> 80; BUBBLES -> 22; FIREFLIES -> 28
        SAKURA -> 30; MATRIX -> 34; EMBERS -> 46; HEARTS -> 18; FLOW -> 0
        GALAXY -> 140; LEAVES -> 22; STORM -> 90; GRID -> 0; BALLOONS -> 14; else -> 0
    }

    private fun tint(c: Int) = tints.getOrPut(c or 0xFF000000.toInt()) { PorterDuffColorFilter(c or 0xFF000000.toInt(), PorterDuff.Mode.SRC_IN) }

    /** a soft round light */
    private fun light(canvas: Canvas, x: Float, y: Float, radius: Float, c: Int, alpha: Int) {
        if (radius <= 0f || alpha <= 0) return
        spritePaint.colorFilter = tint(c)
        spritePaint.alpha = alpha.coerceIn(0, 255)
        rect.set(x - radius, y - radius, x + radius, y + radius)
        canvas.drawBitmap(KeyEffects.glowSprite, null, rect, spritePaint)
    }

    /** wraps [v] into 0..[range] */
    private fun wrap(v: Float, range: Float) = ((v % range) + range) % range

    /** Paints the moving layer (not the base background) at [timeMs]; [density] scales sizes. */
    fun draw(canvas: Canvas, w: Int, h: Int, timeMs: Long, density: Float) {
        if (w <= 0 || h <= 0) return
        setup(w, h)
        val t = timeMs / 1000f
        paint.style = Paint.Style.FILL
        when (kind) {
            SNOW -> particles.forEach { p ->
                // near flakes fall faster and look soft and big, far ones are small sharp dots
                val speed = (14 + 34 * p.z) * density
                val y = wrap(p.y + t * speed, h + 20 * density) - 10 * density
                val x = wrap(p.x + sin(t * (0.5f + 0.5f * p.r) + p.phase) * (8 + 14 * p.z) * density, w.toFloat())
                val size = (0.9f + 2.6f * p.z) * density
                if (p.z > 0.65f) light(canvas, x, y, size * 2.4f, 0xFFFFFFFF.toInt(), (120 + 100 * p.z).toInt())
                else {
                    paint.color = withAlpha(0xFFFFFFFF.toInt(), (110 + 120 * p.z).toInt())
                    canvas.drawCircle(x, y, size, paint)
                }
            }
            STARS -> {
                particles.forEach { p ->
                    val s = sin(t * (0.4f + 0.9f * p.r) + p.phase)
                    val twinkle = 0.35f + 0.65f * s * s
                    val size = (0.5f + 1.3f * p.z) * density
                    paint.color = withAlpha(0xFFFFFFFF.toInt(), (255 * twinkle * (0.5f + 0.5f * p.z)).toInt())
                    canvas.drawCircle(p.x, p.y, size, paint)
                    // the brightest stars get a soft halo and a little four-point sparkle
                    if (p.z > 0.88f) {
                        light(canvas, p.x, p.y, size * 5f, color, (90 * twinkle).toInt())
                        paint.strokeWidth = 0.8f * density
                        paint.alpha = (200 * twinkle).toInt()
                        val len = size * 4f * twinkle
                        canvas.drawLine(p.x - len, p.y, p.x + len, p.y, paint)
                        canvas.drawLine(p.x, p.y - len, p.x, p.y + len, paint)
                    }
                }
                shootingStar(canvas, w, h, t, density)
            }
            RAIN -> {
                paint.strokeCap = Paint.Cap.ROUND
                particles.forEach { p ->
                    val len = (8 + 16 * p.z) * density
                    val speed = (260 + 420 * p.z) * density
                    val y = wrap(p.y + t * speed, h + len) - len
                    val x = wrap(p.x + y * 0.1f, w.toFloat())
                    paint.strokeWidth = (0.7f + 1.1f * p.z) * density
                    paint.color = withAlpha(color, (50 + 130 * p.z).toInt())
                    canvas.drawLine(x, y, x - len * 0.1f, y + len, paint)
                    // close drops splash at the bottom
                    if (p.z > 0.7f) {
                        val cycle = (h + len) / speed
                        val since = wrap(t + (p.y + len) / speed - (h / speed), cycle)
                        if (since < 0.35f) {
                            val k = since / 0.35f
                            paint.style = Paint.Style.STROKE
                            paint.strokeWidth = 1f * density
                            paint.alpha = (120 * (1 - k)).toInt()
                            rect.set(x - 7 * density * k, h - 4 * density - 2 * density * k, x + 7 * density * k, h - 4 * density + 2 * density * k)
                            canvas.drawOval(rect, paint)
                            paint.style = Paint.Style.FILL
                        }
                    }
                }
                paint.strokeCap = Paint.Cap.BUTT
            }
            BUBBLES -> particles.forEach { p ->
                val r = (5 + 15 * p.z) * density
                val y = h + r - wrap(p.y + t * (14 + 28 * p.z) * density, h + 2 * r)
                val x = p.x + sin(t * (0.8f + 0.6f * p.r) + p.phase) * (5 + 6 * p.z) * density
                // gentle wobble, like real bubbles
                val wob = 1f + 0.06f * sin(t * 3f + p.phase)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = (0.8f + 0.9f * p.z) * density
                paint.color = withAlpha(0xFFFFFFFF.toInt(), (70 + 110 * p.z).toInt())
                rect.set(x - r * wob, y - r / wob, x + r * wob, y + r / wob)
                canvas.drawOval(rect, paint)
                paint.style = Paint.Style.FILL
                paint.color = withAlpha(0xFFFFFFFF.toInt(), (60 + 90 * p.z).toInt())
                canvas.drawCircle(x - r * 0.38f, y - r * 0.38f, r * 0.2f, paint)
            }
            FIREFLIES -> particles.forEach { p ->
                val x = p.x + sin(t * (0.25f + 0.25f * p.r) + p.phase) * 34 * density + sin(t * 0.9f + p.phase * 2) * 6 * density
                val y = p.y + cos(t * (0.2f + 0.2f * p.r) + p.phase * 1.7f) * 22 * density
                val s = sin(t * (0.8f + 0.8f * p.r) + p.phase)
                val glow = 0.15f + 0.85f * s * s * s * s // mostly dim, then a slow bright pulse
                val r = (2.5f + 3.5f * p.z) * density
                light(canvas, x, y, r * 4f, color, (210 * glow).toInt())
                light(canvas, x, y, r * 1.2f, 0xFFFFFFFF.toInt(), (230 * glow).toInt())
            }
            FLOW -> {
                // big soft blobs of color drifting slowly, like a lava lamp
                for (i in 0 until 4) {
                    val c = when (i) { 0 -> color; 1 -> bg2; 2 -> hueShift(color, 40f); else -> mix(bg2, color, 0.5f) }
                    val x = w * (0.5f + 0.42f * sin(t * (0.11f + i * 0.03f) + i * 1.9f))
                    val y = h * (0.5f + 0.38f * cos(t * (0.09f + i * 0.025f) + i * 2.6f))
                    light(canvas, x, y, max(w, h) * (0.32f + 0.06f * sin(t * 0.3f + i)), c, 150)
                }
            }
            SAKURA -> particles.forEach { p ->
                // petals drifting down on the breeze, turning and flipping
                val y = wrap(p.y + t * (16 + 26 * p.z) * density, h + 24 * density) - 12 * density
                val x = wrap(p.x + sin(t * 0.7f + p.phase) * (14 + 16 * p.z) * density + t * (6 + 10 * p.z) * density, w.toFloat())
                val s = (2.6f + 3.6f * p.z) * density
                paint.color = withAlpha(color, (120 + 120 * p.z).toInt())
                canvas.save()
                canvas.translate(x, y)
                canvas.rotate((t * (40 + 50 * p.r) + p.phase * 57f) % 360f)
                canvas.scale(0.35f + 0.65f * abs(cos(t * (1.2f + p.r) + p.phase)), 1f)
                path.reset()
                path.moveTo(0f, -s)
                path.cubicTo(s * 0.9f, -s * 0.6f, s * 0.7f, s * 0.7f, 0f, s)
                path.cubicTo(-s * 0.7f, s * 0.7f, -s * 0.9f, -s * 0.6f, 0f, -s)
                canvas.drawPath(path, paint)
                canvas.restore()
            }
            AURORA -> {
                // curtains of light waving slowly across the sky, gently brightening and dimming
                bandShaders.forEachIndexed { band, shader ->
                    path.reset()
                    val baseY = h * (0.22f + band * 0.17f)
                    val amp = h * 0.07f
                    val speed = 0.25f + band * 0.1f
                    path.moveTo(0f, baseY)
                    var x = 0f
                    val step = w / 28f
                    while (x <= w + step) {
                        val k = x / w
                        path.lineTo(x, baseY + sin(k * 5f + t * speed + band) * amp + sin(k * 11f - t * speed * 1.7f) * amp * 0.3f)
                        x += step
                    }
                    path.lineTo(w.toFloat(), baseY + h * 0.4f)
                    path.lineTo(0f, baseY + h * 0.4f)
                    path.close()
                    paint.shader = shader
                    paint.alpha = (170 + 85 * sin(t * 0.4f + band * 2f)).toInt()
                    canvas.drawPath(path, paint)
                }
                paint.shader = null
                paint.alpha = 255
            }
            MATRIX -> {
                // columns of falling characters, brightest at the front; kept faint so the keys stay easy to read
                paint.textSize = 12 * density
                paint.typeface = android.graphics.Typeface.MONOSPACE
                val step = 13 * density
                particles.forEachIndexed { i, p ->
                    val x = (i + 0.5f) * w / particles.size
                    val head = wrap(p.y + t * (60 + 80 * p.z) * density, h + step * 12)
                    for (k in 0 until 10) {
                        val y = head - k * step
                        if (y < -step || y > h + step) continue
                        val ch = MATRIX_CHARS[abs((t * 6).toInt() * (k + 1) + i * 7 + k) % MATRIX_CHARS.length]
                        paint.color = if (k == 0) withAlpha(0xFFFFFFFF.toInt(), (140 + 80 * p.z).toInt())
                            else withAlpha(color, ((150 - k * 14) * (0.5f + 0.5f * p.z)).toInt())
                        canvas.drawText(ch.toString(), x, y, paint)
                    }
                }
                paint.typeface = null
            }
            EMBERS -> particles.forEach { p ->
                // glowing sparks rising from a fire below, flickering and cooling as they go
                val travel = h + 20 * density
                val y = h + 10 * density - wrap(p.y + t * (24 + 40 * p.z) * density, travel)
                val x = p.x + sin(t * (1.0f + p.r) + p.phase) * (6 + 10 * p.z) * density
                val life = ((h - y) / travel).coerceIn(0f, 1f)
                val flicker = 0.75f + 0.25f * sin(t * 13f + p.phase * 5f)
                val r = (1.2f + 2.4f * p.z) * density
                val c = mix(0xFFFFE08A.toInt(), color, life)
                light(canvas, x, y, r * 4f, c, (220 * (1 - life) * flicker).toInt())
            }
            HEARTS -> particles.forEach { p ->
                // hearts floating up and swaying, softly glowing
                val s = (4f + 7f * p.z) * density
                val y = h + s - wrap(p.y + t * (12 + 22 * p.z) * density, h + 2 * s)
                val x = p.x + sin(t * 0.9f + p.phase) * (6 + 8 * p.z) * density
                val beat = 1f + 0.06f * sin(t * 4f + p.phase).let { it * it * it }
                light(canvas, x, y, s * 2.4f, color, (50 + 50 * p.z).toInt())
                paint.color = withAlpha(color, (110 + 120 * p.z).toInt())
                val q = s * beat
                path.reset()
                path.moveTo(x, y + q)
                path.cubicTo(x - q * 1.6f, y - q * 0.2f, x - q * 0.7f, y - q * 1.4f, x, y - q * 0.45f)
                path.cubicTo(x + q * 0.7f, y - q * 1.4f, x + q * 1.6f, y - q * 0.2f, x, y + q)
                canvas.drawPath(path, paint)
            }
            GALAXY -> {
                // a slowly turning spiral of stars around a soft glowing core
                val cx = w * 0.5f; val cy = h * 0.5f
                light(canvas, cx, cy, max(w, h) * 0.45f, color, 70)
                light(canvas, cx, cy, max(w, h) * 0.2f, hueShift(color, 40f), 90)
                particles.forEach { p ->
                    val arm = if (p.phase > PI.toFloat()) PI.toFloat() else 0f
                    val r = (0.08f + 0.9f * p.r) * max(w, h) * 0.55f
                    val ang = arm + p.r * 5.5f + t * (0.08f + 0.12f * (1 - p.r)) + p.z * 0.6f
                    val x = cx + cos(ang) * r
                    val y = cy + sin(ang) * r * 0.55f
                    val tw = 0.5f + 0.5f * sin(t * (1f + p.z) + p.phase * 3f)
                    paint.color = withAlpha(if (p.z > 0.8f) hueShift(color, 30f) else 0xFFFFFFFF.toInt(), (90 + 150 * tw * (0.4f + 0.6f * p.z)).toInt())
                    canvas.drawCircle(x, y, (0.5f + 1.4f * p.z) * density, paint)
                }
            }
            LEAVES -> particles.forEach { p ->
                // autumn leaves tumbling down and swinging side to side
                val y = wrap(p.y + t * (18 + 26 * p.z) * density, h + 30 * density) - 15 * density
                val swing = sin(t * (0.8f + 0.4f * p.r) + p.phase)
                val x = wrap(p.x + swing * (16 + 18 * p.z) * density, w.toFloat())
                val s = (4f + 4f * p.z) * density
                val c = when ((p.phase * 10).toInt() % 3) { 0 -> 0xFFE76F2D.toInt(); 1 -> 0xFFD9A23B.toInt(); else -> 0xFFB5442C.toInt() }
                paint.color = withAlpha(c, (160 + 90 * p.z).toInt())
                canvas.save()
                canvas.translate(x, y)
                canvas.rotate(swing * 50f + p.phase * 57f)
                canvas.scale(0.45f + 0.55f * abs(cos(t * 1.4f + p.phase)), 1f)
                path.reset()
                path.moveTo(0f, -s)
                path.quadTo(s * 0.9f, -s * 0.2f, 0f, s)
                path.quadTo(-s * 0.9f, -s * 0.2f, 0f, -s)
                canvas.drawPath(path, paint)
                paint.color = withAlpha(0xFF5B3A1A.toInt(), 120)
                paint.strokeWidth = 0.8f * density
                canvas.drawLine(0f, -s * 0.8f, 0f, s * 1.2f, paint)
                canvas.restore()
            }
            STORM -> {
                // rain with lightning every few seconds that lights up the sky
                paint.strokeCap = Paint.Cap.ROUND
                particles.forEach { p ->
                    val len = (10 + 16 * p.z) * density
                    val y = wrap(p.y + t * (420 + 380 * p.z) * density, h + len) - len
                    val x = wrap(p.x + y * 0.22f, w.toFloat())
                    paint.strokeWidth = (0.7f + 1f * p.z) * density
                    paint.color = withAlpha(0xFFCFD8E3.toInt(), (40 + 110 * p.z).toInt())
                    canvas.drawLine(x, y, x - len * 0.22f, y + len, paint)
                }
                paint.strokeCap = Paint.Cap.BUTT
                val period = 5.5f
                val cycle = t % period
                if (cycle < 0.35f) {
                    // two quick flashes and a jagged bolt
                    val flash = if (cycle < 0.08f || (cycle in 0.16f..0.24f)) 1f else 0.25f
                    paint.color = withAlpha(0xFFFFFFFF.toInt(), (70 * flash).toInt())
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                    val rnd = Random((t / period).toInt() * 13 + 5)
                    var x = w * (0.2f + 0.6f * rnd.nextFloat()); var y = 0f
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2f * density
                    paint.color = withAlpha(color, (255 * flash).toInt())
                    path.reset(); path.moveTo(x, y)
                    while (y < h * 0.8f) { x += (rnd.nextFloat() - 0.5f) * 30 * density; y += h * 0.1f; path.lineTo(x, y) }
                    canvas.drawPath(path, paint)
                    paint.style = Paint.Style.FILL
                }
            }
            GRID -> {
                // a retro sunset and a glowing grid racing toward you
                val horizon = h * 0.42f
                light(canvas, w * 0.5f, horizon, w * 0.22f, hueShift(color, -40f), 200)
                paint.strokeWidth = 1.2f * density
                paint.color = withAlpha(color, 150)
                canvas.drawLine(0f, horizon, w.toFloat(), horizon, paint)
                // lines running to the horizon
                for (i in -8..8) {
                    val bx = w * 0.5f + i * w * 0.16f
                    canvas.drawLine(w * 0.5f + i * w * 0.02f, horizon, bx, h.toFloat(), paint)
                }
                // lines rushing closer, spaced wider near the bottom
                val move = (t * 0.6f) % 1f
                for (k in 0 until 9) {
                    val d = (k + move) / 9f
                    val y = horizon + (h - horizon) * d * d
                    paint.color = withAlpha(color, (60 + 160 * d).toInt())
                    canvas.drawLine(0f, y, w.toFloat(), y, paint)
                }
            }
            BALLOONS -> particles.forEach { p ->
                // balloons floating up, bobbing, each on a string
                val r = (7 + 8 * p.z) * density
                val y = h + r * 3 - wrap(p.y + t * (16 + 18 * p.z) * density, h + r * 6)
                val x = p.x + sin(t * 0.9f + p.phase) * 8 * density
                val c = BALLOON_COLORS[(p.phase * 10).toInt() % BALLOON_COLORS.size]
                paint.strokeWidth = 0.8f * density
                paint.color = withAlpha(0xFFFFFFFF.toInt(), 110)
                canvas.drawLine(x, y + r * 1.15f, x + sin(t * 2f + p.phase) * 3 * density, y + r * 3f, paint)
                paint.color = withAlpha(c, (170 + 70 * p.z).toInt())
                rect.set(x - r, y - r * 1.15f, x + r, y + r * 1.15f)
                canvas.drawOval(rect, paint)
                paint.color = withAlpha(0xFFFFFFFF.toInt(), 110)
                canvas.drawCircle(x - r * 0.35f, y - r * 0.45f, r * 0.22f, paint)
            }
            WAVES -> {
                // layers of waves rolling along the bottom, the front one with a light crest
                for (layer in 0 until 3) {
                    path.reset()
                    val baseY = h * (0.55f + layer * 0.14f)
                    val amp = (4f + layer * 2.5f) * density
                    val speed = 0.5f + layer * 0.3f
                    val dir = if (layer % 2 == 0) 1 else -1
                    path.moveTo(0f, h.toFloat())
                    var x = 0f
                    val step = w / 36f
                    while (x <= w + step) {
                        val k = x / w * (3f + layer) * PI.toFloat()
                        path.lineTo(x, baseY + sin(k + t * speed * dir) * amp + sin(k * 2.3f - t * speed * 0.7f) * amp * 0.25f)
                        x += step
                    }
                    path.lineTo(w.toFloat(), h.toFloat())
                    path.close()
                    paint.color = withAlpha(if (layer == 1) hueShift(color, -25f) else color, 45 + layer * 25)
                    canvas.drawPath(path, paint)
                    if (layer == 2) {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = 1.2f * density
                        paint.color = withAlpha(0xFFFFFFFF.toInt(), 70)
                        canvas.drawPath(path, paint)
                        paint.style = Paint.Style.FILL
                    }
                }
            }
        }
    }

    /** now and then a shooting star with a glowing head and a fading tail */
    private fun shootingStar(canvas: Canvas, w: Int, h: Int, t: Float, density: Float) {
        val period = 7f
        val index = (t / period).toInt()
        val cycle = (t % period) / period
        if (cycle > 0.14f) return
        val rnd = Random(index * 31 + 7)
        val k = cycle / 0.14f
        val e = 1 - (1 - k) * (1 - k)
        val startX = w * (0.05f + 0.5f * rnd.nextFloat())
        val startY = h * (0.05f + 0.3f * rnd.nextFloat())
        val dx = w * 0.45f
        val dy = h * 0.3f
        val sx = startX + dx * e
        val sy = startY + dy * e
        val len = 50 * density
        val fadeOut = if (k > 0.7f) (1 - k) / 0.3f else 1f
        paint.strokeWidth = 1.8f * density
        paint.strokeCap = Paint.Cap.ROUND
        val norm = len / kotlin.math.hypot(dx, dy)
        paint.shader = LinearGradient(sx, sy, sx - dx * norm, sy - dy * norm,
            withAlpha(0xFFFFFFFF.toInt(), (230 * fadeOut).toInt()), 0, Shader.TileMode.CLAMP)
        canvas.drawLine(sx, sy, sx - dx * norm, sy - dy * norm, paint)
        paint.shader = null
        paint.strokeCap = Paint.Cap.BUTT
        light(canvas, sx, sy, 6 * density, color, (230 * fadeOut).toInt())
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
        const val GALAXY = "galaxy"
        const val LEAVES = "leaves"
        const val STORM = "storm"
        const val GRID = "grid"
        const val BALLOONS = "balloons"
        private val BALLOON_COLORS = intArrayOf(0xFFFF5C8A.toInt(), 0xFFFFC145.toInt(), 0xFF4DD4FF.toInt(), 0xFF8B7CFF.toInt(), 0xFF5EE38F.toInt())
        private const val MATRIX_CHARS = "01アイウエオカキクケコサシスセソ<>{}=+*#"

        val KINDS = listOf(NONE to R.string.anim_none, SNOW to R.string.anim_snow, STARS to R.string.anim_stars,
            RAIN to R.string.anim_rain, BUBBLES to R.string.anim_bubbles, FIREFLIES to R.string.anim_fireflies,
            FLOW to R.string.anim_flow, SAKURA to R.string.anim_sakura, AURORA to R.string.anim_aurora,
            MATRIX to R.string.anim_matrix, EMBERS to R.string.anim_embers, HEARTS to R.string.anim_hearts, WAVES to R.string.anim_waves,
            GALAXY to R.string.anim_galaxy, LEAVES to R.string.anim_leaves, STORM to R.string.anim_storm, GRID to R.string.anim_grid,
            BALLOONS to R.string.anim_balloons)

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
 * Frames follow the screen's own refresh, so motion is even and smooth. It only runs while the keyboard
 * is showing, and stands still in battery saver mode.
 */
class AnimatedBackground(context: Context, private val base: Drawable?, private val baseColor: Int,
                         private val animation: ThemeAnimation) : Drawable(), Animatable, Choreographer.FrameCallback {
    private val density = context.resources.displayMetrics.density
    private val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val start = SystemClock.uptimeMillis()
    private var running = false
    private var frameQueued = false
    private var frozenAt = 0L

    override fun draw(canvas: Canvas) {
        if (base != null) { base.bounds = bounds; base.draw(canvas) } else canvas.drawColor(baseColor)
        val saver = power?.isPowerSaveMode == true
        val time = if (saver) frozenAt else (SystemClock.uptimeMillis() - start).also { frozenAt = it }
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        animation.draw(canvas, bounds.width(), bounds.height(), time, density)
        canvas.restore()
        if (running && !saver && !frameQueued) {
            frameQueued = true
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        frameQueued = false
        if (running) invalidateSelf()
    }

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
        if (frameQueued) { Choreographer.getInstance().removeFrameCallback(this); frameQueued = false }
    }

    override fun isRunning() = running
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
