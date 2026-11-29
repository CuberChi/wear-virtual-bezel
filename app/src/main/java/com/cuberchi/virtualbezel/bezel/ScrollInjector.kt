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
 * Delivers bezel steps to the app in the foreground.
 *
 * Important: while the user's finger is on the bezel we must NOT call dispatchGesture(). A
 * dispatched gesture cancels any touch in progress — including the very touch that is driving the
 * bezel — which made the ring stop after a single step and the injected swipe get discarded.
 *
 * So:
 *  - during the rotation we only use accessibility scroll actions (safe during a touch),
 *  - if those are unavailable, steps are accumulated and one longer swipe is injected after the
 *    finger lifts, which is a safe moment for dispatchGesture().
 */
class ScrollInjector(private val service: BezelAccessibilityService) {

    private val main = Handler(Looper.getMainLooper())

    private var dispatching = false
    private var pending = 0
    private var cachedScrollable: AccessibilityNodeInfo? = null
    private var cachedAction = 0
    private var cachedAt = 0L

    /** Called for every rotation step while the finger is down. */
    fun onRotationSteps(steps: Int, settings: BezelSettings) {
        if (steps == 0) return
        val direction = if (steps > 0) 1 else -1
        val count = abs(steps)

        if (settings.scrollMode == ScrollMode.NODE) {
            var ok = false
            repeat(count) { if (tryNodeScroll(direction)) ok = true }
            BezelDiagnostics.node(ok)
            return
        }

        if (settings.scrollMode == ScrollMode.AUTO) {
            val first = tryNodeScroll(direction)
            if (first) {
                var ok = true
                repeat(count - 1) { if (!tryNodeScroll(direction)) ok = false }
                BezelDiagnostics.node(ok)
                return
            }
            BezelDiagnostics.node(false)
        }

        pending = (pending + direction * count).coerceIn(-MAX_PENDING, MAX_PENDING)
        Log.i(TAG, "queued $steps steps (pending=$pending)")
    }

    /** Called when the finger leaves the bezel; a safe moment to inject a swipe. */
    fun flush(settings: BezelSettings) {
        if (pending == 0) return
        main.postDelayed({ pump(settings) }, FLUSH_DELAY_MS)
    }

    // ---------------------------------------------------------------------------------------
    // Accessibility scroll actions
    // ---------------------------------------------------------------------------------------

    private fun tryNodeScroll(direction: Int): Boolean {
        val now = SystemClock.uptimeMillis()

        val action = if (direction > 0) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }

        // Walking the node tree is expensive (one IPC per child); reuse the last scrollable node
        // for a short while and only re-scan when the action fails.
        val cached = cachedScrollable
        if (cached != null && cachedAction == action && now - cachedAt < NODE_CACHE_MS) {
            if (perform(cached, action)) return true
            cachedScrollable = null
        }

        val root = try {
            service.rootInActiveWindow
        } catch (t: Throwable) {
            Log.w(TAG, "rootInActiveWindow failed", t)
            null
        } ?: return false

        val target = findScrollable(root, action) ?: return false
        cachedScrollable = target
        cachedAction = action
        cachedAt = now
        return perform(target, action)
    }

    private fun perform(node: AccessibilityNodeInfo, action: Int): Boolean = try {
        node.performAction(action)
    } catch (t: Throwable) {
        Log.w(TAG, "performAction failed", t)
        false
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
    // Swipe gestures (only ever called while no finger is on the screen)
    // ---------------------------------------------------------------------------------------

    private fun pump(settings: BezelSettings) {
        if (dispatching || pending == 0) return

        val steps = pending
        pending = 0
        val magnitude = abs(steps)
        dispatching = true

        val metrics = service.resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val centerY = metrics.heightPixels / 2f
        val distance = (settings.swipeDistanceDp * metrics.density * magnitude)
            .coerceAtLeast(metrics.heightPixels * 0.10f)
            .coerceAtMost(metrics.heightPixels * 0.55f)
        val half = distance / 2f

        val path = Path()
        if (steps > 0) {
            path.moveTo(centerX, centerY + half)
            path.lineTo(centerX, centerY - half)
        } else {
            path.moveTo(centerX, centerY - half)
            path.lineTo(centerX, centerY + half)
        }

        val duration = (150L + 30L * (magnitude - 1)).coerceAtMost(450L)
        dispatch(path, duration, settings)
    }

    /** One long, slow swipe used by the diagnostics screen to prove that injection works. */
    fun testSwipe() {
        if (dispatching) {
            Log.i(TAG, "test swipe skipped, gesture in flight")
            return
        }
        dispatching = true
        val metrics = service.resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val centerY = metrics.heightPixels / 2f
        val half = metrics.heightPixels * 0.18f
        val path = Path().apply {
            moveTo(centerX, centerY + half)
            lineTo(centerX, centerY - half)
        }
        dispatch(path, TEST_SWIPE_DURATION_MS, null)
    }

    private fun dispatch(path: Path, durationMs: Long, settings: BezelSettings?) {
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()

        val accepted = try {
            service.dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        BezelDiagnostics.gestureCompleted()
                        finish(settings)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        Log.w(TAG, "gesture cancelled")
                        finish(settings)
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

    private fun finish(settings: BezelSettings?) {
        dispatching = false
        if (settings != null && pending != 0) {
            main.postDelayed({ pump(settings) }, PUMP_DELAY_MS)
        }
    }

    companion object {
        private const val TAG = "VirtualBezel"
        private const val TEST_SWIPE_DURATION_MS = 320L
        private const val FLUSH_DELAY_MS = 48L
        private const val PUMP_DELAY_MS = 24L
        private const val NODE_CACHE_MS = 2500L
        private const val MAX_PENDING = 8
        private const val MAX_NODES = 400
    }
}
