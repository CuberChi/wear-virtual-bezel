package com.cuberchi.virtualbezel.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for [BezelSettings]. Backed by SharedPreferences so the accessibility
 * service and the UI (same process, different lifecycle) always see the same values, with a
 * [StateFlow] on top so both can react live.
 */
class SettingsStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<BezelSettings> = _settings.asStateFlow()

    // Keep a strong reference: SharedPreferences only holds listeners weakly.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = read()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun update(transform: (BezelSettings) -> BezelSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putBoolean(KEY_ENABLED, next.overlayEnabled)
            .putInt(KEY_SENSITIVITY, next.sensitivity)
            .putInt(KEY_WIDTH, next.bezelWidthDp)
            .putInt(KEY_GAP, next.edgeGapDp)
            .putBoolean(KEY_REVERSE, next.reverseDirection)
            .putBoolean(KEY_HAPTICS, next.hapticsEnabled)
            .putBoolean(KEY_VISUAL, next.visualHint)
            .putString(KEY_SCROLL_MODE, next.scrollMode.name)
            .putInt(KEY_SWIPE, next.swipeDistanceDp)
            .putBoolean(KEY_HIDE_OWN_APP, next.hideInOwnApp)
            .apply()
        // Publish immediately; the listener would do it a few milliseconds later anyway.
        _settings.value = next
    }

    fun reset() = update { BezelSettings.Default }

    private fun read(): BezelSettings {
        val d = BezelSettings.Default
        return BezelSettings(
            overlayEnabled = prefs.getBoolean(KEY_ENABLED, d.overlayEnabled),
            sensitivity = prefs.getInt(KEY_SENSITIVITY, d.sensitivity)
                .coerceIn(BezelSettings.MIN_SENSITIVITY, BezelSettings.MAX_SENSITIVITY),
            bezelWidthDp = prefs.getInt(KEY_WIDTH, d.bezelWidthDp)
                .coerceIn(BezelSettings.MIN_WIDTH_DP, BezelSettings.MAX_WIDTH_DP),
            edgeGapDp = prefs.getInt(KEY_GAP, d.edgeGapDp)
                .coerceIn(BezelSettings.MIN_GAP_DP, BezelSettings.MAX_GAP_DP),
            reverseDirection = prefs.getBoolean(KEY_REVERSE, d.reverseDirection),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, d.hapticsEnabled),
            visualHint = prefs.getBoolean(KEY_VISUAL, d.visualHint),
            scrollMode = parseMode(prefs.getString(KEY_SCROLL_MODE, d.scrollMode.name)),
            swipeDistanceDp = prefs.getInt(KEY_SWIPE, d.swipeDistanceDp)
                .coerceIn(BezelSettings.MIN_SWIPE_DP, BezelSettings.MAX_SWIPE_DP),
            hideInOwnApp = prefs.getBoolean(KEY_HIDE_OWN_APP, d.hideInOwnApp),
        )
    }

    private fun parseMode(name: String?): ScrollMode =
        ScrollMode.entries.firstOrNull { it.name == name } ?: ScrollMode.GESTURE

    companion object {
        private const val PREFS_NAME = "virtual_bezel_settings"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_SENSITIVITY = "sensitivity"
        private const val KEY_WIDTH = "width_dp"
        private const val KEY_GAP = "gap_dp"
        private const val KEY_REVERSE = "reverse"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_VISUAL = "visual"
        private const val KEY_SCROLL_MODE = "scroll_mode"
        private const val KEY_SWIPE = "swipe_dp"
        private const val KEY_HIDE_OWN_APP = "hide_own_app"

        @Volatile
        private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore =
            instance ?: synchronized(this) {
                instance ?: SettingsStore(context).also { instance = it }
            }
    }
}
