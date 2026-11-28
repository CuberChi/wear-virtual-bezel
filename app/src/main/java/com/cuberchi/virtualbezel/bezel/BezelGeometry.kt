package com.cuberchi.virtualbezel.bezel

import android.graphics.Rect
import android.graphics.Region
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure geometry of the bezel ring. The touch band is a little thicker than the painted band so
 * that it is comfortable to hit, while [contains] still excludes the centre of the screen.
 */
class BezelGeometry(
    val width: Int,
    val height: Int,
    bezelWidthPx: Float,
    edgeGapPx: Float,
    touchPaddingPx: Float,
) {
    val centerX: Float = width / 2f
    val centerY: Float = height / 2f

    val outerRadius: Float = (minOf(width, height) / 2f - edgeGapPx).coerceAtLeast(32f)
    val innerRadius: Float = (outerRadius - bezelWidthPx).coerceAtLeast(outerRadius * 0.42f)

    val bandWidth: Float = outerRadius - innerRadius
    val bandCenterRadius: Float = (outerRadius + innerRadius) / 2f

    private val touchInnerRadius: Float = (innerRadius - touchPaddingPx).coerceAtLeast(0f)

    fun distanceToCenter(x: Float, y: Float): Float {
        val dx = x - centerX
        val dy = y - centerY
        return sqrt(dx * dx + dy * dy)
    }

    /** True when a *new* touch starts on the bezel (the centre always belongs to the app below). */
    fun contains(x: Float, y: Float): Boolean {
        val d = distanceToCenter(x, y)
        return d in touchInnerRadius..outerRadius
    }

    /** Screen angle of a point in degrees, 0° = 3 o'clock, positive = clockwise. */
    fun angleOf(x: Float, y: Float): Float =
        Math.toDegrees(
            atan2((y - centerY).toDouble(), (x - centerX).toDouble()),
        ).toFloat()

    /**
     * Annulus approximated with thin radial wedges, as a [Region] for
     * [android.view.ViewTreeObserver.InternalInsetsInfo.touchableRegion]. Everything outside this
     * region falls through to the app underneath.
     */
    fun buildTouchRegion(): Region {
        val region = Region()
        val steps = 160
        val twoPi = (2 * PI).toFloat()
        for (i in 0 until steps) {
            val a0 = i * twoPi / steps
            val a1 = (i + 1) * twoPi / steps
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)

            val ox0 = centerX + outerRadius * c0
            val oy0 = centerY + outerRadius * s0
            val ox1 = centerX + outerRadius * c1
            val oy1 = centerY + outerRadius * s1
            val ix0 = centerX + touchInnerRadius * c0
            val iy0 = centerY + touchInnerRadius * s0
            val ix1 = centerX + touchInnerRadius * c1
            val iy1 = centerY + touchInnerRadius * s1

            val left = minOf(minOf(ox0, ox1), minOf(ix0, ix1))
            val top = minOf(minOf(oy0, oy1), minOf(iy0, iy1))
            val right = maxOf(maxOf(ox0, ox1), maxOf(ix0, ix1))
            val bottom = maxOf(maxOf(oy0, oy1), maxOf(iy0, iy1))

            region.union(
                Rect(
                    floor(left).toInt(),
                    floor(top).toInt(),
                    (right + 1f).toInt(),
                    (bottom + 1f).toInt(),
                ),
            )
        }
        return region
    }
}
