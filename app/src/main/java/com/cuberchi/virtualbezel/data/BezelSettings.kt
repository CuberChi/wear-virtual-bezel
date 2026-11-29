package com.cuberchi.virtualbezel.data

/**
 * How a single bezel "step" is delivered to the app in the foreground.
 */
enum class ScrollMode {
    /** Try the accessibility scroll action, fall back to a synthetic swipe. */
    AUTO,

    /** Only use accessibility scroll actions (ACTION_SCROLL_FORWARD / BACKWARD). */
    NODE,

    /** Only inject a swipe gesture with dispatchGesture(). */
    GESTURE,
}

/**
 * Everything the user can tune. Immutable, persisted by [SettingsStore] and observed by both the
 * Compose UI and the accessibility service, so a change applies live without restarting anything.
 */
data class BezelSettings(
    val overlayEnabled: Boolean = true,

    /** 1..10, higher = more sensitive (= smaller angle per step). */
    val sensitivity: Int = 6,

    /** Radial thickness of the touch ring, in dp. */
    val bezelWidthDp: Int = 24,

    /**
     * Distance between the touch ring and the screen edge, in dp. Kept well away from the edge by
     * default because Wear OS reserves the outermost strip for the system back gesture, which can
     * steal edge touches before they ever reach the overlay.
     */
    val edgeGapDp: Int = 16,

    /** Invert the rotation direction. */
    val reverseDirection: Boolean = false,

    /** Tick haptics on every step. */
    val hapticsEnabled: Boolean = true,

    /** Draw the (very subtle) ring while touching. */
    val visualHint: Boolean = true,

    /** Keep the ring faintly visible at all times (useful while calibrating). */
    val alwaysShowRing: Boolean = false,

    val scrollMode: ScrollMode = ScrollMode.GESTURE,

    /** Length of the injected swipe, in dp. */
    val swipeDistanceDp: Int = 44,

    /** Hide the overlay while this app itself is in the foreground. */
    val hideInOwnApp: Boolean = true,
) {
    /** Degrees of rotation needed for one scroll step. 40° at sensitivity 1, 8.5° at 10. */
    val degreesPerStep: Float
        get() = 40f - (sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY) - MIN_SENSITIVITY) * 3.5f

    companion object {
        const val MIN_SENSITIVITY = 1
        const val MAX_SENSITIVITY = 10

        const val MIN_WIDTH_DP = 16
        const val MAX_WIDTH_DP = 48
        const val WIDTH_STEP_DP = 2

        const val MIN_GAP_DP = 0
        const val MAX_GAP_DP = 40
        const val GAP_STEP_DP = 2

        const val MIN_SWIPE_DP = 16
        const val MAX_SWIPE_DP = 80
        const val SWIPE_STEP_DP = 4

        val Default = BezelSettings()
    }
}
