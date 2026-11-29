package com.cuberchi.virtualbezel.bezel

import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Method

/**
 * Optional "true rotary" channel.
 *
 * Accessibility can inject *touch* gestures, but any injected gesture cancels a touch that is
 * already in progress — including the finger driving the bezel. Rotary events (ACTION_SCROLL with
 * AXIS_SCROLL) are not a touch stream, so they can be injected while the user keeps rotating and
 * Wear apps that support rotary (ScalingLazyColumn, TransformingLazyColumn, ...) scroll smoothly
 * and proportionally, exactly like a physical bezel.
 *
 * Injecting them needs INJECT_EVENTS, which only shell/root holds, so this goes through Shizuku.
 */
object RotaryInjector {

    private const val TAG = "VirtualBezel"
    private const val REQUEST_CODE = 0x5348

    private var inputManager: Any? = null
    private var injectMethod: Method? = null

    @Volatile
    private var broken = false

    fun isRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun isGranted(): Boolean {
        if (!isRunning()) return false
        return runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun requestPermission() {
        if (!isRunning()) return
        runCatching { Shizuku.requestPermission(REQUEST_CODE) }
            .onFailure { Log.w(TAG, "Shizuku permission request failed", it) }
    }

    /**
     * @param detents signed rotation in "detents" (1.0 = one notch of a physical bezel).
     * Fractional values are fine and give the app a smooth stream.
     */
    fun inject(detents: Float): Boolean = injectAxis(
        source = InputDevice.SOURCE_ROTARY_ENCODER,
        axis = MotionEvent.AXIS_SCROLL,
        value = detents,
    )

    /** Diagnostics helper: a classic mouse-wheel scroll, which Compose lists also understand. */
    fun injectWheel(units: Float): Boolean = injectAxis(
        source = InputDevice.SOURCE_MOUSE,
        axis = MotionEvent.AXIS_VSCROLL,
        value = units,
    )

    private fun injectAxis(source: Int, axis: Int, value: Float): Boolean {
        if (broken || !isGranted()) return false
        if (!ensureInputManager()) return false

        val (cx, cy) = screenCenter()
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(
            now,
            now,
            MotionEvent.ACTION_SCROLL,
            1,
            arrayOf(
                MotionEvent.PointerProperties().apply {
                    id = 0
                    toolType = MotionEvent.TOOL_TYPE_UNKNOWN
                },
            ),
            arrayOf(
                MotionEvent.PointerCoords().apply {
                    x = cx
                    y = cy
                    setAxisValue(axis, value)
                },
            ),
            0,
            0,
            1f,
            1f,
            0,
            0,
            source,
            0,
        )
        return try {
            val accepted = injectMethod?.invoke(inputManager, event, 0) as? Boolean ?: false
            if (!accepted) Log.w(TAG, "scroll event rejected (axis=$axis)")
            accepted
        } catch (t: Throwable) {
            Log.w(TAG, "scroll injection failed", t)
            broken = true
            false
        } finally {
            event.recycle()
        }
    }

    private fun screenCenter(): Pair<Float, Float> {
        val metrics = Resources.getSystem().displayMetrics
        return metrics.widthPixels / 2f to metrics.heightPixels / 2f
    }

    private fun ensureInputManager(): Boolean {
        if (inputManager != null && injectMethod != null) return true
        return try {
            val binder: IBinder = SystemServiceHelper.getSystemService("input") ?: return false
            val stub = Class.forName("android.hardware.input.IInputManager\$Stub")
            val asInterface = stub.getMethod("asInterface", IBinder::class.java)
            val manager = asInterface.invoke(null, ShizukuBinderWrapper(binder)) ?: return false
            val method = manager.javaClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType,
            )
            inputManager = manager
            injectMethod = method
            true
        } catch (t: Throwable) {
            Log.w(TAG, "IInputManager is not reachable on this build", t)
            broken = true
            false
        }
    }
}
