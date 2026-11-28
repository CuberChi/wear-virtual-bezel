package com.cuberchi.virtualbezel.bezel

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.cuberchi.virtualbezel.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The service that owns the overlay. It does three things:
 *
 *  1. adds / removes the transparent bezel window,
 *  2. forwards rotation steps to [ScrollInjector],
 *  3. keeps the overlay hidden while the screen is off, the watch is locked, or (optionally)
 *     while this app itself is in the foreground.
 */
class BezelAccessibilityService : AccessibilityService() {

    private var controller: BezelOverlayController? = null
    private var haptics: Haptics? = null
    private var scope: CoroutineScope? = null
    private var screenReceiver: BroadcastReceiver? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (controller != null) return

        val store = SettingsStore.get(this)
        val h = Haptics(this)
        val injector = ScrollInjector(this)
        haptics = h

        controller = BezelOverlayController(
            service = this,
            store = store,
            haptics = h,
            onStep = { direction -> injector.scroll(direction, store.settings.value) },
        ).also { it.attach() }

        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch {
                store.settings.collect { settings -> controller?.onSettings(settings) }
            }
        }

        registerScreenReceiver()
        Log.i(TAG, "bezel service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        controller?.onForegroundPackage(pkg)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun registerScreenReceiver() {
        if (screenReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> controller?.onScreenOn(false)
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT ->
                        controller?.onScreenOn(true)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(receiver, filter)
            }
            screenReceiver = receiver
        }.onFailure { Log.w(TAG, "screen receiver not registered", it) }
    }

    private fun teardown() {
        screenReceiver?.let { receiver -> runCatching { unregisterReceiver(receiver) } }
        screenReceiver = null
        controller?.detach()
        controller = null
        scope?.cancel()
        scope = null
        haptics = null
    }

    companion object {
        private const val TAG = "VirtualBezel"
    }
}
