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
 * Delivers one bezel "step" to the app in the foreground, either by invoking the accessibility
 * scroll action on the scrollable node, or by injecting a short swipe gesture.
 *
 * Swipes are serialised: only one gesture is in flight at a time and extra steps are queued (up to
 * a small cap) so a fast flick cannot flood the target app with dozens of gestures.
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
        val mode = settings.scrollMode
        if (mode != ScrollMode.GESTURE) {
            val now = SystemClock.uptimeMillis()
            if (now - lastNodeActionAt >= NODE_ACTION_INTERVAL_MS) {
                lastNodeActionAt = now
                if (tryNodeScroll(direction)) return
            } else if (mode == ScrollMode.NODE) {
                return
            }
            if (mode == ScrollMode.NODE) return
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

        val direction = if (pending > 0) 1 else -1
        pending -= direction
        dispatching = true

        val metrics = service.resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val centerY = metrics.heightPixels / 2f
        val distance = (settings.swipeDistanceDp * metrics.density)
            .coerceAtMost(metrics.heightPixels * 0.3f)
        val half = distance / 2f

        val path = Path()
        if (direction > 0) {
            path.moveTo(centerX, centerY + half)
            path.lineTo(centerX, centerY - half)
        } else {
            path.moveTo(centerX, centerY - half)
            path.lineTo(centerX, centerY + half)
        }

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, SWIPE_DURATION_MS))
            .build()

        val accepted = try {
            service.dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) = finish(settings)
                    override fun onCancelled(gestureDescription: GestureDescription?) = finish(settings)
                },
                null,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "dispatchGesture failed", t)
            false
        }

        if (!accepted) {
            dispatching = false
            pending = 0
        }
    }

    private fun finish(settings: BezelSettings) {
        dispatching = false
        main.postDelayed({ pump(settings) }, PUMP_DELAY_MS)
    }

    val queuedSteps: Int get() = abs(pending)

    companion object {
        private const val TAG = "VirtualBezel"
        private const val SWIPE_DURATION_MS = 110L
        private const val PUMP_DELAY_MS = 24L
        private const val NODE_ACTION_INTERVAL_MS = 32L
        private const val MAX_PENDING = 3
        private const val MAX_NODES = 400
    }
}
