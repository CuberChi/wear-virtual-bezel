package com.cuberchi.virtualbezel.bezel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RotationTrackerTest {

    @Test
    fun `no step before the threshold is reached`() {
        val tracker = RotationTracker()
        tracker.start(0f)
        assertEquals(0, tracker.update(9f, 20f))
        assertEquals(0, tracker.update(18f, 20f))
    }

    @Test
    fun `emits one step per threshold and keeps the remainder`() {
        val tracker = RotationTracker()
        tracker.start(0f)
        assertEquals(0, tracker.update(10f, 20f))
        assertEquals(1, tracker.update(20f, 20f))
        assertEquals(0, tracker.update(30f, 20f))
        assertEquals(1, tracker.update(40f, 20f))
        assertEquals(20f, tracker.totalDegrees, 0.001f)
    }

    @Test
    fun `multiple steps are reported at once`() {
        val tracker = RotationTracker()
        tracker.start(0f)
        assertEquals(2, tracker.update(45f, 20f))
        assertEquals(5f, tracker.residualDegrees, 0.001f)
    }

    @Test
    fun `counter clockwise rotation gives negative steps`() {
        val tracker = RotationTracker()
        tracker.start(0f)
        assertEquals(-1, tracker.update(-25f, 20f))
        assertEquals(-1, tracker.update(-45f, 20f))
    }

    @Test
    fun `crossing the plus minus 180 degree seam does not invert the direction`() {
        val tracker = RotationTracker()
        tracker.start(170f)
        assertEquals(0, tracker.update(-175f, 20f))
        assertEquals(1, tracker.update(-170f, 20f))
        assertEquals(20f, tracker.totalDegrees, 0.001f)
    }

    @Test
    fun `stop resets the tracker`() {
        val tracker = RotationTracker()
        tracker.start(10f)
        tracker.update(30f, 20f)
        tracker.stop()
        assertFalse(tracker.isTracking)
        assertEquals(0f, tracker.totalDegrees, 0.001f)
        tracker.start(100f)
        assertTrue(tracker.isTracking)
        assertEquals(0, tracker.update(100f, 20f))
    }
}
