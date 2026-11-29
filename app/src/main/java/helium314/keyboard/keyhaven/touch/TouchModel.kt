// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.touch

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.min

/**
 * Keyhaven personal touch model (milestone M3).
 *
 * Learns where *you* actually hit each key. For every letter of a word you commit, it records how
 * far the tap landed from the center of the key you meant, as a fraction of the key's width and
 * height. The typing engine then treats that spot as the key's center ("sweet spot").
 *
 * Privacy: only per-key averages and counts are kept. No letters, words or text are stored.
 *
 * This class is pure logic (no Android), so it can be unit tested.
 */
class TouchModel {
    @Serializable
    data class KeyStats(var count: Int = 0, var meanDx: Float = 0f, var meanDy: Float = 0f)

    /** Learned offset to apply to a key, already weighted by how much data there is. */
    data class Offset(val dx: Float, val dy: Float, val weight: Float)

    /** model key (layout + orientation) -> code point (lower case) -> stats */
    private val models = HashMap<String, HashMap<Int, KeyStats>>()

    /** Increments whenever learned data is published to the typing engine. */
    @Volatile var version = 0
        private set

    /**
     * Adds one tap. [dx] and [dy] are the tap's distance from the intended key's center, divided
     * by the key's width and height (so 0.5 means half a key to the right / below).
     * Returns false if the tap was rejected as an outlier.
     */
    @Synchronized
    fun record(modelKey: String, codePoint: Int, dx: Float, dy: Float): Boolean {
        if (dx.isNaN() || dy.isNaN() || abs(dx) > MAX_ACCEPTED_OFFSET || abs(dy) > MAX_ACCEPTED_OFFSET) return false
        val stats = models.getOrPut(modelKey) { HashMap() }.getOrPut(codePoint) { KeyStats() }
        // running mean that turns into a moving average after COUNT_CAP taps, so the model keeps adapting
        val n = min(stats.count + 1, COUNT_CAP)
        stats.meanDx += (dx - stats.meanDx) / n
        stats.meanDy += (dy - stats.meanDy) / n
        stats.count = min(stats.count + 1, COUNT_CAP)
        return true
    }

    /** Learned offset for a key, or null when nothing has been learned for it yet. */
    @Synchronized
    fun offsetFor(modelKey: String, codePoint: Int): Offset? {
        val stats = models[modelKey]?.get(codePoint) ?: return null
        if (stats.count < MIN_TAPS) return null
        val weight = stats.count.toFloat() / (stats.count + PRIOR_TAPS)
        return Offset(
            dx = stats.meanDx.coerceIn(-MAX_APPLIED_OFFSET, MAX_APPLIED_OFFSET),
            dy = stats.meanDy.coerceIn(-MAX_APPLIED_OFFSET, MAX_APPLIED_OFFSET),
            weight = weight,
        )
    }

    /** Call after a batch of records to let the typing engine pick up the new data. */
    fun publish() { version++ }

    @Synchronized
    fun totalTaps(): Int = models.values.sumOf { m -> m.values.sumOf { it.count } }

    @Synchronized
    fun clear() { models.clear(); version++ }

    @Synchronized
    fun snapshot(): Map<String, Map<Int, KeyStats>> = models.mapValues { (_, m) -> m.mapValues { it.value.copy() } }

    @Synchronized
    fun restore(data: Map<String, Map<Int, KeyStats>>) {
        models.clear()
        data.forEach { (k, m) -> models[k] = HashMap(m.mapValues { it.value.copy() }) }
        version++
    }

    companion object {
        /** Taps further than this (in key sizes) from the intended key are ignored. */
        const val MAX_ACCEPTED_OFFSET = 0.9f
        /** The applied offset never moves a sweet spot more than this far (in key sizes). */
        const val MAX_APPLIED_OFFSET = 0.35f
        /** Below this many taps on a key, nothing is applied. */
        const val MIN_TAPS = 8
        /** How strongly the default center is trusted: at PRIOR_TAPS taps, learned data gets half the say. */
        const val PRIOR_TAPS = 25
        const val COUNT_CAP = 400

        /**
         * Combines the default sweet spot correction with the learned one.
         * [defaultDy] is the built-in vertical correction (as a fraction of key height); x has none.
         * Returns the (dx, dy) to apply, as fractions of key width and height.
         */
        fun blend(defaultDy: Float, learned: Offset?): Pair<Float, Float> {
            if (learned == null) return 0f to defaultDy
            val w = learned.weight
            return (learned.dx * w) to (defaultDy * (1 - w) + learned.dy * w)
        }
    }
}
