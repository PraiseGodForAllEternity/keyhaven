// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.touch

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TouchModelTest {
    private val key = "qwerty|port|full"
    private val p = 'p'.code

    @Test
    fun nothingAppliedUntilEnoughTaps() {
        val m = TouchModel()
        repeat(TouchModel.MIN_TAPS - 1) { m.record(key, p, -0.2f, 0.1f) }
        assertNull(m.offsetFor(key, p))
        m.record(key, p, -0.2f, 0.1f)
        assertNotNull(m.offsetFor(key, p))
    }

    @Test
    fun learnsAverageOffset() {
        val m = TouchModel()
        repeat(50) { i -> m.record(key, p, if (i % 2 == 0) -0.3f else -0.1f, 0.1f) }
        val o = m.offsetFor(key, p)!!
        assertEquals(-0.2f, o.dx, 1e-4f)
        assertEquals(0.1f, o.dy, 1e-4f)
        assertEquals(50f / (50 + TouchModel.PRIOR_TAPS), o.weight, 1e-6f)
    }

    @Test
    fun rejectsOutliers() {
        val m = TouchModel()
        assertFalse(m.record(key, p, 1.5f, 0f))
        assertFalse(m.record(key, p, 0f, -1.2f))
        assertFalse(m.record(key, p, Float.NaN, 0f))
        assertTrue(m.record(key, p, 0.5f, 0f))
        assertEquals(1, m.totalTaps())
    }

    @Test
    fun appliedOffsetIsCapped() {
        val m = TouchModel()
        repeat(100) { m.record(key, p, 0.8f, -0.8f) }
        val o = m.offsetFor(key, p)!!
        assertEquals(TouchModel.MAX_APPLIED_OFFSET, o.dx)
        assertEquals(-TouchModel.MAX_APPLIED_OFFSET, o.dy)
    }

    @Test
    fun blendStartsAtDefaultAndMovesTowardLearned() {
        assertEquals(0f to 0.04f, TouchModel.blend(0.04f, null))
        val half = TouchModel.Offset(dx = 0.2f, dy = 0.2f, weight = 0.5f)
        val (bx, by) = TouchModel.blend(0.04f, half)
        assertEquals(0.1f, bx, 1e-6f)
        assertEquals(0.12f, by, 1e-6f)
    }

    @Test
    fun keepsAdaptingAfterCap() {
        val m = TouchModel()
        repeat(TouchModel.COUNT_CAP) { m.record(key, p, 0f, 0f) }
        repeat(TouchModel.COUNT_CAP) { m.record(key, p, 0.3f, 0f) }
        // a moving average after the cap: most of the way to the new habit
        assertTrue(m.offsetFor(key, p)!!.dx > 0.15f)
    }

    @Test
    fun layoutsAndKeysAreSeparate() {
        val m = TouchModel()
        repeat(20) { m.record(key, p, 0.2f, 0f) }
        assertNull(m.offsetFor("qwerty|land|full", p))
        assertNull(m.offsetFor(key, 'q'.code))
    }

    @Test
    fun snapshotRestoreAndClear() {
        val m = TouchModel()
        repeat(20) { m.record(key, p, 0.2f, 0.1f) }
        val v = m.version
        val copy = TouchModel().apply { restore(m.snapshot()) }
        assertEquals(m.offsetFor(key, p), copy.offsetFor(key, p))
        m.publish()
        assertTrue(m.version > v)
        m.clear()
        assertNull(m.offsetFor(key, p))
        assertEquals(0, m.totalTaps())
    }
}
