package com.cuberchi.virtualbezel.bezel

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import com.cuberchi.virtualbezel.R
import com.cuberchi.virtualbezel.data.BezelSettings
import com.cuberchi.virtualbezel.data.SettingsStore

/**
 * Owns the accessibility overlay window: decides when it should be visible, adds/removes it and
 * keeps it in sync with [SettingsStore].
 */
class BezelOverlayController(
    private val service: AccessibilityService,
    private val store: SettingsStore,
    private val haptics: Haptics,
    private val onStep: (Int) -> Unit,
) {
    private val windowManager =
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var view: BezelOverlayView? = null
    private var settings: BezelSettings = store.settings.value
    private var screenOn = true
    private var foregroundPackage: String? = null

    fun attach() = refresh()

    fun detach() = removeView()

    fun onSettings(next: BezelSettings) {
        val visibilityChanged = next.overlayEnabled != settings.overlayEnabled ||
            next.hideInOwnApp != settings.hideInOwnApp
        settings = next
        view?.applySettings(next)
        if (visibilityChanged) refresh()
    }

    fun onScreenOn(on: Boolean) {
        if (screenOn == on) return
        screenOn = on
        refresh()
    }

    fun onForegroundPackage(pkg: String) {
        if (foregroundPackage == pkg) return
        foregroundPackage = pkg
        if (settings.hideInOwnApp) refresh()
    }

    private fun shouldShow(): Boolean {
        if (!settings.overlayEnabled) return false
        if (!screenOn) return false
        if (settings.hideInOwnApp && foregroundPackage == service.packageName) return false
        if (isKeyguardLocked()) return false
        return true
    }

    private fun isKeyguardLocked(): Boolean {
        val km = service.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        return km?.isKeyguardLocked == true
    }

    private fun refresh() {
        if (shouldShow()) addView() else removeView()
    }

    private fun addView() {
        if (view != null) return

        val overlay = BezelOverlayView(
            context = service,
            settings = settings,
            haptics = haptics,
            onSteps = { steps ->
                val count = kotlin.math.abs(steps).coerceAtMost(4)
                if (count > 0) {
                    val direction = if (steps > 0) 1 else -1
                    repeat(count) { onStep(direction) }
                }
            },
            onTouchRegionBroken = { onTouchRegionBroken() },
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
            title = "VirtualBezelOverlay"
        }

        try {
            windowManager.addView(overlay, params)
            view = overlay
            Log.i(TAG, "overlay attached (${params.width}x${params.height})")
        } catch (t: Throwable) {
            Log.e(TAG, "unable to add overlay", t)
            view = null
        }
    }

    private fun removeView() {
        val current = view ?: return
        view = null
        runCatching { windowManager.removeViewImmediate(current) }
            .onFailure { Log.w(TAG, "unable to remove overlay", it) }
    }

    /**
     * The platform ignored our touchable region: the overlay is eating every touch. Turn itself
     * off so the watch stays usable, and tell the user why.
     */
    private fun onTouchRegionBroken() {
        Log.w(TAG, "touchable region not honoured, disabling overlay")
        removeView()
        haptics.bump()
        runCatching {
            Toast.makeText(service, R.string.overlay_blocked_toast, Toast.LENGTH_LONG).show()
        }
        store.update { it.copy(overlayEnabled = false) }
    }

    companion object {
        private const val TAG = "VirtualBezel"
    }
}
