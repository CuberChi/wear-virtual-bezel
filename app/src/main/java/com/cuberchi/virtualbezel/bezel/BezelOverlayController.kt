package com.cuberchi.virtualbezel.bezel

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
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
 *
 * The window is created NOT_TOUCHABLE and only becomes touchable once [TouchRegionBridge] has
 * successfully installed the annular touch region. That ordering makes it impossible for a device
 * that ignores internal insets to end up with an invisible window eating every touch.
 */
class BezelOverlayController(
    private val service: AccessibilityService,
    private val store: SettingsStore,
    private val haptics: Haptics,
    private val onStep: (Int) -> Unit,
) {
    private val windowManager =
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var view: BezelOverlayView? = null
    private var params: WindowManager.LayoutParams? = null
    private var settings: BezelSettings = store.settings.value
    private var screenOn = true
    private var foregroundPackage: String? = null

    /** If the region is not applied within this delay, something is off and we back out. */
    private val readyTimeout = Runnable { disableUnsupported() }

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
            onTouchRegionReady = { makeTouchable() },
            onTouchRegionBroken = { disableUnsupported() },
        )

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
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
            windowManager.addView(overlay, layoutParams)
            view = overlay
            params = layoutParams
            mainHandler.postDelayed(readyTimeout, READY_TIMEOUT_MS)
            Log.i(TAG, "overlay attached")
        } catch (t: Throwable) {
            Log.e(TAG, "unable to add overlay", t)
            view = null
            params = null
        }
    }

    /** Called once the system has applied our annular touchable region. */
    private fun makeTouchable() {
        val current = view ?: return
        val layoutParams = params ?: return
        mainHandler.removeCallbacks(readyTimeout)
        if (layoutParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE == 0) return
        layoutParams.flags =
            layoutParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager.updateViewLayout(current, layoutParams) }
            .onFailure { Log.w(TAG, "unable to make overlay touchable", it) }
    }

    private fun removeView() {
        val current = view ?: return
        mainHandler.removeCallbacks(readyTimeout)
        view = null
        params = null
        runCatching { windowManager.removeViewImmediate(current) }
            .onFailure { Log.w(TAG, "unable to remove overlay", it) }
    }

    /**
     * The platform ignored our touchable region (or the hidden API is unavailable). Turn the
     * overlay off so the watch stays usable, and tell the user why.
     */
    private fun disableUnsupported() {
        if (view == null) return
        Log.w(TAG, "touchable region unavailable, disabling overlay")
        mainHandler.removeCallbacks(readyTimeout)
        removeView()
        haptics.bump()
        runCatching {
            Toast.makeText(service, R.string.overlay_blocked_toast, Toast.LENGTH_LONG).show()
        }
        store.update { it.copy(overlayEnabled = false) }
    }

    companion object {
        private const val TAG = "VirtualBezel"
        private const val READY_TIMEOUT_MS = 2500L
    }
}
