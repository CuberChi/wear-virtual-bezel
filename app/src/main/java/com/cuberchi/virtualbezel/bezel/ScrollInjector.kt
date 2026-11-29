package com.cuberchi.virtualbezel.bezel

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.cuberchi.virtualbezel.data.BezelSettings
import com.cuberchi.virtualbezel.data.ScrollMode
import kotlin.math.abs

/**
 * Delivers bezel steps to the app in the foreground, either by invoking the accessibility scroll
 * action on the scrollable node, or by injecting a swipe gesture.
 *
 * Swipes are serialised: only one gesture is in flight at a time and extra steps are queued (up to
 * a small cap). A burst of steps is merged into a single longer swipe, which is what makes Wear's
 * snapping lists actually move instead of snapping back.
 */
class ScrollInjector(private val service: BezelAccessibilityService) {

    private val main = Handler(Looper.getMainLooper())

    private var dispatching = false
    private var pending = 0
    private var lastNodeActionAt = 0L

    fun scroll(direction: Int, settings: BezelSettings) {
        if (direction == 0) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatch(direction, settings)
        } else {
            main.post { dispatch(direction, settings) }
        }
    }

    private fun dispatch(direction: Int, settings: BezelSettings) {
        if (settings.scrollMode != ScrollMode.GESTURE) {
            val now = SystemClock.uptimeMillis()
            if (now - lastNodeActionAt >= NODE_ACTION_INTERVAL_MS) {
                lastNodeActionAt = now
                val nodeResult = tryNodeScroll(direction)
                if (nodeResult) {
                    BezelDiagnostics.node(ok = true)
                    return
                }
                BezelDiagnostics.node(ok = false)
                if (settings.scrollMode == ScrollMode.NODE) return
            } else if (settings.scrollMode == ScrollMode.NODE) {
                return
            }
        }
        enqueueSwipe(direction, settings)
    }

    // ---------------------------------------------------------------------------------------
    // Accessibility scroll actions
    // ---------------------------------------------------------------------------------------

    private fun tryNodeScroll(direction: Int): Boolean {
        val root = try {
            service.rootInActiveWindow
        } catch (t: Throwable) {
            Log.w(TAG, "rootInActiveWindow failed", t)
            null
        } ?: return false

        val action = if (direction > 0) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }

        val target = findScrollable(root, action) ?: return false
        return try {
            target.performAction(action)
        } catch (t: Throwable) {
            Log.w(TAG, "performAction failed", t)
            false
        }
    }

    private fun findScrollable(root: AccessibilityNodeInfo, action: Int): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var guard = 0
        while (queue.isNotEmpty() && guard++ < MAX_NODES) {
            val node = queue.removeFirst()
            if (node.isScrollable && (node.actions and action) != 0) return node
            for (i in 0 until node.childCount) {
                val child = try {
                    node.getChild(i)
                } catch (t: Throwable) {
                    null
                }
                if (child != null) queue.addLast(child)
            }
        }
        return null
    }

    // ---------------------------------------------------------------------------------------
    // Swipe gestures
    // ---------------------------------------------------------------------------------------

    private fun enqueueSwipe(direction: Int, settings: BezelSettings) {
        pending = (pending + direction).coerceIn(-MAX_PENDING, MAX_PENDING)
        if (!dispatching && pending != 0) pump(settings)
    }

    private fun pump(settings: BezelSettings) {
        if (dispatching || pending == 0) return

        val steps = if (pending > 0) {
            minOf(pending, MAX_STEPS_PER_SWIPE)
        } else {
            -minOf(-pending, MAX_STEPS_PER_SWIPE)
        }
        pending -= steps
        val magnitude = abs(steps)
        dispatching = true

        val metrics = service.resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val centerY = metrics.heightPixels / 2f
        val distance = (settings.swipeDistanceDp * metrics.density * magnitude)
            .coerceAtMost(metrics.heightPixels * 0.5f)
        val half = distance / 2f

        val path = Path()
        if (steps > 0) {
            path.moveTo(centerX, centerY + half)
            path.lineTo(centerX, centerY - half)
        } else {
            path.moveTo(centerX, centerY - half)
            path.lineTo(centerX, centerY + half)
        }

        val duration = SWIPE_DURATION_MS + (magnitude - 1) * 40L
        dispatch(path, duration)
    }

    /** One long, slow swipe used by the diagnostics screen to prove that injection works. */
    fun testSwipe() {
        main.post {
            if (dispatching) {
                Log.i(TAG, "test swipe skipped, gesture in flight")
                return@post
            }
            val metrics = service.resources.displayMetrics
            val centerX = metrics.widthPixels / 2f
            val centerY = metrics.heightPixels / 2f
            val half = metrics.heightPixels * 0.18f
            val path = Path().apply {
                moveTo(centerX, centerY + half)
                lineTo(centerX, centerY - half)
            }
            dispatching = true
            dispatch(path, TEST_SWIPE_DURATION_MS)
        }
    }

    private fun dispatch(path: Path, durationMs: Long) {
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()

        val accepted = try {
            service.dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        BezelDiagnostics.gestureCompleted()
                        finish()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        Log.w(TAG, "gesture cancelled")
                        finish()
                    }
                },
                null,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "dispatchGesture failed", t)
            BezelDiagnostics.error("dispatchGesture: ${t.javaClass.simpleName}")
            false
        }

        if (accepted) {
            BezelDiagnostics.gestureDispatched()
            Log.i(TAG, "gesture dispatched (${durationMs}ms)")
        } else {
            BezelDiagnostics.gestureRejected()
            Log.w(TAG, "gesture rejected")
            dispatching = false
            pending = 0
        }
    }

    private fun finish() {
        dispatching = false
        val settings = service.currentSettings()
        main.postDelayed({ pump(settings) }, PUMP_DELAY_MS)
    }

    companion object {
        private const val TAG = "VirtualBezel"
        private const val SWIPE_DURATION_MS = 150L
        private const val TEST_SWIPE_DURATION_MS = 320L
        private const val PUMP_DELAY_MS = 24L
        private const val NODE_ACTION_INTERVAL_MS = 32L
        private const val MAX_PENDING = 3
        private const val MAX_STEPS_PER_SWIPE = 2
        private const val MAX_NODES = 400
    }
}
