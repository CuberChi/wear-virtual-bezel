package com.cuberchi.virtualbezel.data

/**
 * How a single scroll is delivered to the app in the foreground.
 */
enum class ScrollMode {
    /** Live node actions when available, otherwise the proportional swipe on release. */
    AUTO,

    /** Live accessibility scroll actions while rotating (stepped, works only where supported). */
    NODE,

    /** Only inject one proportional swipe after the finger lifts (smoothest, most compatible). */
    GESTURE,

    /**
     * Inject real rotary events through Shizuku. Not a touch stream, so the finger keeps driving
     * the bezel while the app scrolls smoothly — this is the only true "live + analog" path.
     */
    ROTARY,
}

/**
 * Everything the user can tune. Immutable, persisted by [SettingsStore] and observed by both the
 * Compose UI and the accessibility service, so a change applies live without restarting anything.
 */
data class BezelSettings(
    val overlayEnabled: Boolean = true,

    /** 1..10. Higher = more scroll distance for the same rotation (analog gain). */
    val sensitivity: Int = 6,

    /** Radial thickness of the touch ring, in dp. Can go down to 4 dp. */
    val bezelWidthDp: Int = 20,

    /** Distance between the touch ring and the screen edge, in dp. */
    val edgeGapDp: Int = 0,

    /** 1..10, vibration amplitude for the short per-tick feedback. */
    val hapticStrength: Int = 8,

    /** Length of one tick pulse in ms. */
    val hapticDurationMs: Int = 25,

    /** Invert the rotation direction. */
    val reverseDirection: Boolean = false,

    /** Tick haptics while rotating. */
    val hapticsEnabled: Boolean = true,

    /** Draw the (very subtle) ring while touching. */
    val visualHint: Boolean = true,

    /** Keep the ring faintly visible at all times (useful while calibrating). */
    val alwaysShowRing: Boolean = false,

    val scrollMode: ScrollMode = ScrollMode.AUTO,

    /** Upper bound for one injected swipe, in dp. */
    val swipeDistanceDp: Int = 160,

    /**
     * How many rotary detents are accumulated before one event is injected. 0 = send on every
     * touch sample (dense, smoothest); larger values are needed by apps that quantise each event.
     */
    val rotaryStep: Float = 0f,

    /** Use mouse-wheel events instead of rotary events in the live Shizuku mode. */
    val useWheelForRotary: Boolean = false,

    /** Hide the overlay while this app itself is in the foreground. */
    val hideInOwnApp: Boolean = true,
) {
    /**
     * Analog gain: dp of list travel per degree of bezel rotation.
     * 0.35 dp/° at sensitivity 1, 2.33 dp/° at 10 (a 90° turn moves 31–210 dp).
     */
    val gainDpPerDegree: Float
        get() = 0.35f +
            (sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY) - MIN_SENSITIVITY) * 0.22f

    /** Only used by the in-app demo ring, which still steps for clarity. */
    val degreesPerStep: Float
        get() = 40f - (sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY) - MIN_SENSITIVITY) * 3.5f

    /** Rotary units per degree, used by the Shizuku live mode (1.0 = one bezel detent). */
    val detentsPerDegree: Float
        get() = (1f / 15f) * (sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY) / 6f)

    /** 88..250 out of 255: deliberately loud at the low end because ERM motors feel weak. */
    val hapticAmplitude: Int
        get() = (70 + hapticStrength.coerceIn(MIN_HAPTIC, MAX_HAPTIC) * 18).coerceIn(1, 255)

    companion object {
        const val MIN_SENSITIVITY = 1
        const val MAX_SENSITIVITY = 10

        const val MIN_WIDTH_DP = 4
        const val MAX_WIDTH_DP = 64
        const val WIDTH_STEP_DP = 2

        const val MIN_GAP_DP = 0
        const val MAX_GAP_DP = 40
        const val GAP_STEP_DP = 2

        const val MIN_SWIPE_DP = 24
        const val MAX_SWIPE_DP = 240
        const val SWIPE_STEP_DP = 8

        const val MIN_HAPTIC = 1
        const val MAX_HAPTIC = 10

        const val MIN_HAPTIC_MS = 10
        const val MAX_HAPTIC_MS = 60
        const val HAPTIC_MS_STEP = 5

        const val MIN_ROTARY_STEP = 0f
        const val MAX_ROTARY_STEP = 0.5f

        val Default = BezelSettings()
    }
}
