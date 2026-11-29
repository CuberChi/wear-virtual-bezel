package com.cuberchi.virtualbezel.ui

import androidx.annotation.StringRes
import com.cuberchi.virtualbezel.R
import com.cuberchi.virtualbezel.data.BezelSettings

/** The numeric settings and their bounds, shared by the list and the editor screen. */
enum class NumberKey(
    @StringRes val titleRes: Int,
    @StringRes val unitRes: Int,
    @StringRes val hintRes: Int,
    val min: Int,
    val max: Int,
    val step: Int,
) {
    SENSITIVITY(
        titleRes = R.string.setting_sensitivity,
        unitRes = R.string.unit_level,
        hintRes = R.string.hint_sensitivity,
        min = BezelSettings.MIN_SENSITIVITY,
        max = BezelSettings.MAX_SENSITIVITY,
        step = 1,
    ),
    WIDTH(
        titleRes = R.string.setting_width,
        unitRes = R.string.unit_dp,
        hintRes = R.string.hint_width,
        min = BezelSettings.MIN_WIDTH_DP,
        max = BezelSettings.MAX_WIDTH_DP,
        step = BezelSettings.WIDTH_STEP_DP,
    ),
    GAP(
        titleRes = R.string.setting_gap,
        unitRes = R.string.unit_dp,
        hintRes = R.string.hint_gap,
        min = BezelSettings.MIN_GAP_DP,
        max = BezelSettings.MAX_GAP_DP,
        step = BezelSettings.GAP_STEP_DP,
    ),
    HAPTIC(
        titleRes = R.string.setting_haptic_strength,
        unitRes = R.string.unit_level,
        hintRes = R.string.hint_haptic,
        min = BezelSettings.MIN_HAPTIC,
        max = BezelSettings.MAX_HAPTIC,
        step = 1,
    ),
    HAPTIC_MS(
        titleRes = R.string.setting_haptic_duration,
        unitRes = R.string.unit_ms,
        hintRes = R.string.hint_haptic_duration,
        min = BezelSettings.MIN_HAPTIC_MS,
        max = BezelSettings.MAX_HAPTIC_MS,
        step = BezelSettings.HAPTIC_MS_STEP,
    ),
    SWIPE(
        titleRes = R.string.setting_swipe,
        unitRes = R.string.unit_dp,
        hintRes = R.string.hint_swipe,
        min = BezelSettings.MIN_SWIPE_DP,
        max = BezelSettings.MAX_SWIPE_DP,
        step = BezelSettings.SWIPE_STEP_DP,
    ),
    ;

    fun valueIn(settings: BezelSettings): Int = when (this) {
        SENSITIVITY -> settings.sensitivity
        WIDTH -> settings.bezelWidthDp
        GAP -> settings.edgeGapDp
        HAPTIC -> settings.hapticStrength
        HAPTIC_MS -> settings.hapticDurationMs
        SWIPE -> settings.swipeDistanceDp
    }

    fun withValue(settings: BezelSettings, value: Int): BezelSettings {
        val clamped = value.coerceIn(min, max)
        return when (this) {
            SENSITIVITY -> settings.copy(sensitivity = clamped)
            WIDTH -> settings.copy(bezelWidthDp = clamped)
            GAP -> settings.copy(edgeGapDp = clamped)
            HAPTIC -> settings.copy(hapticStrength = clamped)
            HAPTIC_MS -> settings.copy(hapticDurationMs = clamped)
            SWIPE -> settings.copy(swipeDistanceDp = clamped)
        }
    }
}
