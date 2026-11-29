package com.cuberchi.virtualbezel.bezel

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Region
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.cuberchi.virtualbezel.data.BezelSettings
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Full-screen, mostly invisible overlay.
 *
 * Only the annular bezel band is touchable (see [TouchRegionBridge] below); every touch in the
 * middle of the screen is passed through to the app underneath. The window is added with
 * FLAG_NOT_TOUCHABLE and only made touchable after the system has applied our region, so a device
 * that ignores the region cannot end up with a dead screen.
 */
class BezelOverlayView(
    context: Context,
    private var settings: BezelSettings,
    private val haptics: Haptics,
    private val onRotation: (Float) -> Unit,
    private val onGestureEnd: () -> Unit,
    private val onTouchDown: () -> Unit,
    private val onTouchRegionReady: () -> Unit,
    private val onTouchRegionBroken: () -> Unit,
) : View(context) {

    private val density: Float = resources.displayMetrics.density

    private var geometry: BezelGeometry? = null
    private var touchRegion: Region? = null
    private val tracker = RotationTracker()

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var startAngle = 0f
    private var fingerAngle = 0f
    private var touching = false
    private var lastTouchAt = 0L
    private var hapticAccum = 0f
    private var lastTickAt = 0L

    private val accent = Color.rgb(0x7F, 0xE7, 0xD3)
    private val warm = Color.rgb(0xF2, 0xC8, 0x79)

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val hairlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val bridge = TouchRegionBridge(
        view = this,
        regionProvider = { touchRegion },
        onApplied = { post { onTouchRegionReady() } },
    )

    init {
        isClickable = false
        isFocusable = false
        setWillNotDraw(false)
    }

    fun applySettings(next: BezelSettings) {
        if (next == settings) return
        settings = next
        rebuild()
        requestLayout()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        rebuild()
        if (!bridge.attach()) {
            post { onTouchRegionBroken() }
        }
    }

    override fun onDetachedFromWindow() {
        bridge.detach()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuild()
    }

    private fun rebuild() {
        if (width == 0 || height == 0) return
        val geo = BezelGeometry(
            width = width,
            height = height,
            bezelWidthPx = settings.bezelWidthDp * density,
            edgeGapPx = settings.edgeGapDp * density,
            touchPaddingPx = TOUCH_PADDING_DP * density,
        )
        geometry = geo
        touchRegion = geo.buildTouchRegion()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val geo = geometry ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.x
                val y = event.y
                if (!geo.contains(x, y)) {
                    // The touchable region should have excluded this point. If we still receive it,
                    // the platform ignored the region and the overlay would swallow the whole
                    // screen: bail out immediately instead of making the watch unusable.
                    val d = geo.distanceToCenter(x, y)
                    val nearBand = d >= geo.innerRadius - 24f * density &&
                        d <= geo.outerRadius + 24f * density
                    if (!nearBand) onTouchRegionBroken()
                    return true
                }
                activePointerId = event.getPointerId(0)
                startAngle = geo.angleOf(x, y)
                fingerAngle = startAngle
                tracker.start(startAngle)
                touching = true
                hapticAccum = 0f
                lastTickAt = 0L
                lastTouchAt = SystemClock.uptimeMillis()
                onTouchDown()
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!touching) return true
                val index = event.findPointerIndex(activePointerId)
                if (index < 0) return true
                val x = event.getX(index)
                val y = event.getY(index)
                fingerAngle = geo.angleOf(x, y)

                val delta = tracker.deltaDegrees(fingerAngle)
                if (delta != 0f) {
                    onRotation(if (settings.reverseDirection) -delta else delta)
                    if (settings.hapticsEnabled) {
                        hapticAccum += abs(delta)
                        val now = SystemClock.uptimeMillis()
                        if (hapticAccum >= HAPTIC_TICK_DEG && now - lastTickAt >= HAPTIC_MIN_INTERVAL_MS) {
                            hapticAccum = 0f
                            lastTickAt = now
                            haptics.tick(
                                settings.hapticStrength * 25,
                                settings.hapticDurationMs,
                            )
                        }
                    }
                }
                lastTouchAt = SystemClock.uptimeMillis()
                invalidate()
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(event.actionIndex)
                if (id == activePointerId) endGesture()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                endGesture()
                return true
            }
        }
        return true
    }

    private fun endGesture() {
        if (touching) {
            touching = false
            tracker.stop()
            lastTouchAt = SystemClock.uptimeMillis()
            invalidate()
            onGestureEnd()
        }
        activePointerId = MotionEvent.INVALID_POINTER_ID
    }

    override fun onDraw(canvas: Canvas) {
        val geo = geometry ?: return
        val always = settings.alwaysShowRing
        if (!settings.visualHint && !always) return

        val now = SystemClock.uptimeMillis()
        val alpha = when {
            touching -> 1f
            always -> 0.38f
            else -> (1f - (now - lastTouchAt) / FADE_OUT_MS).coerceIn(0f, 1f)
        }
        if (alpha <= 0.01f) return
        if (!touching && !always) postInvalidateDelayed(48L)

        val a = (alpha * 255f).toInt().coerceIn(0, 255)
        val cx = geo.centerX
        val cy = geo.centerY
        val mid = geo.bandCenterRadius

        // Glass band.
        trackPaint.color = Color.argb((a * 0.08f).toInt(), 255, 255, 255)
        trackPaint.strokeWidth = geo.bandWidth
        canvas.drawCircle(cx, cy, mid, trackPaint)

        // Hairlines on both edges of the band.
        hairlinePaint.strokeWidth = 1f * density
        hairlinePaint.color = Color.argb((a * 0.22f).toInt(), 0x7F, 0xE7, 0xD3)
        canvas.drawCircle(cx, cy, geo.outerRadius - 1f, hairlinePaint)
        hairlinePaint.color = Color.argb((a * 0.08f).toInt(), 255, 255, 255)
        canvas.drawCircle(cx, cy, geo.innerRadius + 1f, hairlinePaint)

        if (!touching) return

        // Tick marks only while the finger is down, so the bezel stays invisible at rest.
        tickPaint.color = Color.argb((a * 0.28f).toInt(), 255, 255, 255)
        tickPaint.strokeWidth = 1.2f * density
        val r1 = geo.outerRadius - 3f * density
        val r2 = geo.outerRadius - 7f * density
        var deg = 0
        while (deg < 360) {
            val rad = Math.toRadians(deg.toDouble())
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            canvas.drawLine(cx + c * r1, cy + s * r1, cx + c * r2, cy + s * r2, tickPaint)
            deg += 6
        }

        // Sweep from where the finger went down to where it is now.
        var sweep = fingerAngle - startAngle
        while (sweep > 180f) sweep -= 360f
        while (sweep < -180f) sweep += 360f
        val rect = RectF(cx - mid, cy - mid, cx + mid, cy + mid)

        sweepPaint.strokeWidth = geo.bandWidth * 0.9f
        sweepPaint.color = Color.argb((a * 0.18f).toInt(), 0x7F, 0xE7, 0xD3)
        canvas.drawArc(rect, startAngle, sweep, false, sweepPaint)

        sweepPaint.strokeWidth = geo.bandWidth * 0.2f
        sweepPaint.color = Color.argb((a * 0.85f).toInt(), 0x7F, 0xE7, 0xD3)
        canvas.drawArc(rect, startAngle, sweep, false, sweepPaint)

        // Finger knob.
        val rad = Math.toRadians(fingerAngle.toDouble())
        val kx = cx + mid * cos(rad).toFloat()
        val ky = cy + mid * sin(rad).toFloat()
        glowPaint.color = Color.argb((a * 0.18f).toInt(), 0xF2, 0xC8, 0x79)
        canvas.drawCircle(kx, ky, geo.bandWidth * 0.45f, glowPaint)
        knobPaint.color = Color.argb(a, 0xF2, 0xC8, 0x79)
        canvas.drawCircle(kx, ky, geo.bandWidth * 0.14f + 2f * density, knobPaint)
    }

    /** Distance from the centre, used by tests and the fallback check above. */
    fun distanceToCenter(x: Float, y: Float): Float {
        val geo = geometry ?: return sqrt(x * x + y * y)
        return geo.distanceToCenter(x, y)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    companion object {
        private const val TOUCH_PADDING_DP = 2f
        private const val FADE_OUT_MS = 260f
        private const val HAPTIC_TICK_DEG = 10f
        private const val HAPTIC_MIN_INTERVAL_MS = 60L
    }
}
