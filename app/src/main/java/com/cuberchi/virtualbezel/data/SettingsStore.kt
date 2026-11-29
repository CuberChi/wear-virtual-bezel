package com.cuberchi.virtualbezel.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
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
        migrate()
    }

    fun update(transform: (BezelSettings) -> BezelSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putBoolean(KEY_ENABLED, next.overlayEnabled)
            .putInt(KEY_SENSITIVITY, next.sensitivity)
            .putInt(KEY_WIDTH, next.bezelWidthDp)
            .putInt(KEY_GAP, next.edgeGapDp)
            .putInt(KEY_HAPTIC, next.hapticStrength)
            .putInt(KEY_HAPTIC_MS, next.hapticDurationMs)
            .putBoolean(KEY_REVERSE, next.reverseDirection)
            .putBoolean(KEY_HAPTICS, next.hapticsEnabled)
            .putBoolean(KEY_VISUAL, next.visualHint)
            .putBoolean(KEY_ALWAYS_RING, next.alwaysShowRing)
            .putString(KEY_SCROLL_MODE, next.scrollMode.name)
            .putInt(KEY_SWIPE, next.swipeDistanceDp)
            .putFloat(KEY_ROTARY_STEP, next.rotaryStep)
            .putBoolean(KEY_USE_WHEEL, next.useWheelForRotary)
            .putBoolean(KEY_HIDE_OWN_APP, next.hideInOwnApp)
            .putInt(KEY_VERSION, VERSION)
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
            hapticStrength = prefs.getInt(KEY_HAPTIC, d.hapticStrength)
                .coerceIn(BezelSettings.MIN_HAPTIC, BezelSettings.MAX_HAPTIC),
            hapticDurationMs = prefs.getInt(KEY_HAPTIC_MS, d.hapticDurationMs)
                .coerceIn(BezelSettings.MIN_HAPTIC_MS, BezelSettings.MAX_HAPTIC_MS),
            reverseDirection = prefs.getBoolean(KEY_REVERSE, d.reverseDirection),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, d.hapticsEnabled),
            visualHint = prefs.getBoolean(KEY_VISUAL, d.visualHint),
            alwaysShowRing = prefs.getBoolean(KEY_ALWAYS_RING, d.alwaysShowRing),
            scrollMode = parseMode(prefs.getString(KEY_SCROLL_MODE, d.scrollMode.name)),
            swipeDistanceDp = prefs.getInt(KEY_SWIPE, d.swipeDistanceDp)
                .coerceIn(BezelSettings.MIN_SWIPE_DP, BezelSettings.MAX_SWIPE_DP),
            rotaryStep = prefs.getFloat(KEY_ROTARY_STEP, d.rotaryStep)
                .coerceIn(BezelSettings.MIN_ROTARY_STEP, BezelSettings.MAX_ROTARY_STEP),
            useWheelForRotary = prefs.getBoolean(KEY_USE_WHEEL, d.useWheelForRotary),
            hideInOwnApp = prefs.getBoolean(KEY_HIDE_OWN_APP, d.hideInOwnApp),
        )
    }

    /**
     * v1 shipped with a 6 dp edge gap and a 32 dp swipe; v2 raised them to 16 / 44. v3 makes the
     * ring hug the screen edge and thins the touch band down to the visible 20 dp.
     */
    private fun migrate() {
        val version = prefs.getInt(KEY_VERSION, 1)
        if (version >= VERSION) return
        val editor = prefs.edit()
        if (version < 2) {
            editor.putInt(
                KEY_SWIPE,
                prefs.getInt(KEY_SWIPE, BezelSettings.Default.swipeDistanceDp)
                    .coerceAtLeast(44),
            )
        }
        if (version < 3) {
            editor.putInt(KEY_GAP, 0)
            editor.putInt(
                KEY_WIDTH,
                prefs.getInt(KEY_WIDTH, BezelSettings.Default.bezelWidthDp).coerceAtMost(20),
            )
            // The old default (pure gesture) cannot scroll while a finger is on the screen; node
            // actions can, so move untouched installs to AUTO.
            if (prefs.getString(KEY_SCROLL_MODE, null) == ScrollMode.GESTURE.name) {
                editor.putString(KEY_SCROLL_MODE, ScrollMode.AUTO.name)
            }
        }
        if (version < 4) {
            editor.putInt(
                KEY_WIDTH,
                prefs.getInt(KEY_WIDTH, BezelSettings.Default.bezelWidthDp)
                    .coerceIn(BezelSettings.MIN_WIDTH_DP, BezelSettings.MAX_WIDTH_DP),
            )
            editor.putInt(
                KEY_SWIPE,
                BezelSettings.Default.swipeDistanceDp,
            )
            editor.putInt(
                KEY_HAPTIC,
                prefs.getInt(KEY_HAPTIC, BezelSettings.Default.hapticStrength)
                    .coerceIn(BezelSettings.MIN_HAPTIC, BezelSettings.MAX_HAPTIC),
            )
        }
        if (version < 5) {
            // Prefer the live path: node scroll actions while rotating where the app supports
            // them, proportional swipe on release everywhere else.
            editor.putString(KEY_SCROLL_MODE, ScrollMode.AUTO.name)
        }
        if (version < 6) {
            // Haptics felt weak on real watches: raise the floor and default pulse length.
            editor.putInt(KEY_HAPTIC, maxOf(prefs.getInt(KEY_HAPTIC, 8), 8))
            editor.putInt(KEY_HAPTIC_MS, maxOf(prefs.getInt(KEY_HAPTIC_MS, 25), 25))
        }
        if (version < 7) {
            // Smoothest setting: one event per touch sample instead of one per accumulated step.
            editor.putFloat(KEY_ROTARY_STEP, 0f)
        }
        editor.putInt(KEY_VERSION, VERSION).apply()
        Log.i("VirtualBezel", "settings migrated to v$VERSION")
    }

    private fun parseMode(name: String?): ScrollMode =
        ScrollMode.entries.firstOrNull { it.name == name } ?: ScrollMode.AUTO

    companion object {
        private const val PREFS_NAME = "virtual_bezel_settings"
        private const val VERSION = 7
        private const val KEY_VERSION = "settings_version"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_SENSITIVITY = "sensitivity"
        private const val KEY_WIDTH = "width_dp"
        private const val KEY_GAP = "gap_dp"
        private const val KEY_HAPTIC = "haptic_strength"
        private const val KEY_HAPTIC_MS = "haptic_duration_ms"
        private const val KEY_REVERSE = "reverse"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_VISUAL = "visual"
        private const val KEY_ALWAYS_RING = "always_ring"
        private const val KEY_SCROLL_MODE = "scroll_mode"
        private const val KEY_SWIPE = "swipe_dp"
        private const val KEY_ROTARY_STEP = "rotary_step"
        private const val KEY_USE_WHEEL = "use_wheel"
        private const val KEY_HIDE_OWN_APP = "hide_own_app"

        @Volatile
        private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore =
            instance ?: synchronized(this) {
                instance ?: SettingsStore(context).also { instance = it }
            }
    }
}
