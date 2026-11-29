package com.cuberchi.virtualbezel.bezel

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.cuberchi.virtualbezel.data.BezelSettings
import com.cuberchi.virtualbezel.data.ScrollMode
import kotlin.math.abs

/**
 * Turns rotation into scrolling.
 *
 * Analog model: every degree of rotation adds `gainDpPerDegree` dp to a travel accumulator. When
 * the finger lifts, the accumulated travel is injected as one proportional swipe, so a small turn
 * produces a small scroll and a big turn a big one.
 *
 * Why not inject while the finger is down? dispatchGesture() cancels any touch in progress —
 * including the touch that is driving the bezel — so the ring would stop after the first injection.
 * Node scroll actions are safe during a touch, so they are used as an opt-in live mode.
 */
class ScrollInjector(private val service: BezelAccessibilityService) {

    private val main = Handler(Looper.getMainLooper())

    private var dispatching = false
    private var touchActive = false
    private var nodeWorked = false
    private var pendingPx = 0f
    private var rotaryAccum = 0f

    private var cachedScrollable: AccessibilityNodeInfo? = null
    private var cachedAction = 0
    private var cachedAt = 0L

    /** Called for every angle delta while the finger is down. */
    fun onRotation(deltaDegrees: Float, settings: BezelSettings) {
        if (!touchActive) {
            touchActive = true
            nodeWorked = false
        }
        if (deltaDegrees == 0f) return

        if (settings.scrollMode == ScrollMode.ROTARY) {
            if (RotaryInjector.isGranted()) {
                // Small, frequent events feel smooth; some apps quantise each event, so the step
                // is tunable from diagnostics.
                rotaryAccum += deltaDegrees * settings.detentsPerDegree
                val step = settings.rotaryStep.coerceAtLeast(0f)
                if (rotaryAccum != 0f && (step == 0f || abs(rotaryAccum) >= step)) {
                    val detents = rotaryAccum
                    rotaryAccum = 0f
                    val sent = if (settings.useWheelForRotary) {
                        RotaryInjector.injectWheel(detents)
                    } else {
                        RotaryInjector.inject(detents)
                    }
                    if (sent) {
                        BezelDiagnostics.rotary()
                        BezelDiagnostics.scroll()
                    }
                }
                return
            }
            // Shizuku is not ready: fall through to the proportional swipe so the bezel still
            // does something useful.
        }

        val density = service.resources.displayMetrics.density
        pendingPx += deltaDegrees * settings.gainDpPerDegree * density

        if (settings.scrollMode == ScrollMode.GESTURE ||
            settings.scrollMode == ScrollMode.ROTARY
        ) {
            return
        }

        val stepPx = NODE_STEP_DP * density
        var guard = 0
        while (abs(pendingPx) >= stepPx && guard++ < 3) {
            val direction = if (pendingPx > 0f) 1 else -1
            if (tryNodeScroll(direction)) {
                pendingPx -= direction * stepPx
                nodeWorked = true
                BezelDiagnostics.scroll()
            } else {
                if (settings.scrollMode == ScrollMode.NODE) pendingPx = 0f
                break
            }
        }
    }

    /** Called when the finger leaves the bezel: a safe moment to inject a gesture. */
    fun flush(settings: BezelSettings) {
        touchActive = false
        if (settings.scrollMode == ScrollMode.NODE) {
            pendingPx = 0f
            return
        }
        if (settings.scrollMode == ScrollMode.ROTARY && RotaryInjector.isGranted()) {
            val rest = rotaryAccum
            rotaryAccum = 0f
            if (abs(rest) >= 0.005f) {
                val sent = if (settings.useWheelForRotary) {
                    RotaryInjector.injectWheel(rest)
                } else {
                    RotaryInjector.inject(rest)
                }
                if (sent) {
                    BezelDiagnostics.rotary()
                    BezelDiagnostics.scroll()
                }
            }
            pendingPx = 0f
            return
        }
        if (nodeWorked) {
            // The list already followed the rotation live; do not add a swipe on top of it.
            pendingPx = 0f
            return
        }
        if (dispatching) return

        val density = service.resources.displayMetrics.density
        val minPx = MIN_SWIPE_DP * density
        val travel = pendingPx
        if (abs(travel) < minPx) {
            pendingPx = 0f
            return
        }
        pendingPx = 0f
        dispatchSwipe(travel, settings)
    }

    // ---------------------------------------------------------------------------------------
    // Accessibility scroll actions (live mode)
    // ---------------------------------------------------------------------------------------

    private fun tryNodeScroll(direction: Int): Boolean {
        val now = android.os.SystemClock.uptimeMillis()

        val action = if (direction > 0) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }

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
    // Proportional swipe (only while no finger is on the screen)
    // ---------------------------------------------------------------------------------------

    private fun dispatchSwipe(travelPx: Float, settings: BezelSettings) {
        val density = service.resources.displayMetrics.density
        val metrics = service.resources.displayMetrics
        val maxPx = settings.swipeDistanceDp * density
        val distance = abs(travelPx).coerceAtMost(maxPx)
        val half = distance / 2f
        val centerX = metrics.widthPixels / 2f
        val centerY = metrics.heightPixels / 2f

        val path = Path()
        if (travelPx > 0f) {
            path.moveTo(centerX, centerY + half)
            path.lineTo(centerX, centerY - half)
        } else {
            path.moveTo(centerX, centerY - half)
            path.lineTo(centerX, centerY + half)
        }

        val duration = (distance / density * 1.8f).toLong().coerceIn(120L, 600L)
        dispatching = true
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
                        BezelDiagnostics.scroll()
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
        }
    }

    private fun finish(settings: BezelSettings?) {
        dispatching = false
        if (settings != null && !touchActive && pendingPx != 0f) {
            main.postDelayed({ flush(settings) }, PUMP_DELAY_MS)
        }
    }

    companion object {
        private const val TAG = "VirtualBezel"
        private const val TEST_SWIPE_DURATION_MS = 320L
        private const val PUMP_DELAY_MS = 24L
        private const val NODE_CACHE_MS = 2500L
        private const val NODE_STEP_DP = 40f
        private const val MIN_SWIPE_DP = 10f
        private const val MAX_NODES = 400
    }
}
