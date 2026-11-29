package com.cuberchi.virtualbezel.bezel

/**
 * Turns a stream of touch angles into discrete scroll steps while dealing with the 180° / -180°
 * wrap-around. Kept free of Android types so it can be unit tested (and reused by the Compose
 * preview and the overlay view).
 */
class RotationTracker {

    private var lastAngle: Float = Float.NaN

    /** Signed rotation accumulated since [start], for drawing the arc. */
    var totalDegrees: Float = 0f
        private set

    /** Rotation not yet converted into a step, in (-degreesPerStep, degreesPerStep). */
    var residualDegrees: Float = 0f
        private set

    fun start(angleDegrees: Float) {
        lastAngle = angleDegrees
        totalDegrees = 0f
        residualDegrees = 0f
    }

    fun stop() {
        lastAngle = Float.NaN
        totalDegrees = 0f
        residualDegrees = 0f
    }

    val isTracking: Boolean get() = !lastAngle.isNaN()

    /**
     * Analog variant used by the system overlay: returns the signed angle change since the last
     * call (degrees, wrap-around handled) instead of quantising it into steps.
     */
    fun deltaDegrees(angleDegrees: Float): Float {
        if (lastAngle.isNaN()) {
            lastAngle = angleDegrees
            return 0f
        }
        var delta = angleDegrees - lastAngle
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        if (delta.isNaN()) return 0f
        lastAngle = angleDegrees
        totalDegrees += delta
        return delta
    }

    /**
     * Feed a new finger angle. Returns the number of whole steps crossed since the previous call
     * (negative when rotating counter-clockwise, zero when no step boundary was crossed).
     */
    fun update(angleDegrees: Float, degreesPerStep: Float): Int {
        if (lastAngle.isNaN()) {
            lastAngle = angleDegrees
            return 0
        }
        var delta = angleDegrees - lastAngle
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        if (delta.isNaN()) return 0

        lastAngle = angleDegrees
        totalDegrees += delta
        residualDegrees += delta

        val steps = (residualDegrees / degreesPerStep).toInt()
        if (steps != 0) {
            residualDegrees -= steps * degreesPerStep
        }
        return steps
    }
}
