package com.cuberchi.virtualbezel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.cuberchi.virtualbezel.bezel.BezelGeometry
import com.cuberchi.virtualbezel.bezel.RotationTracker
import com.cuberchi.virtualbezel.data.BezelSettings
import kotlin.math.cos
import kotlin.math.sin

/**
 * The in-app, fully working preview of the bezel. It uses exactly the same geometry and
 * [RotationTracker] as the system overlay, so what you feel here is what the overlay will do.
 */
@Composable
fun InteractiveBezel(
    settings: BezelSettings,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    var touching by remember { mutableStateOf(false) }
    var startAngle by remember { mutableFloatStateOf(0f) }
    var fingerAngle by remember { mutableFloatStateOf(0f) }
    val tracker = remember { RotationTracker() }
    val haptics = LocalHapticFeedback.current
    val currentOnStep by rememberUpdatedState(onStep)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(
                settings.bezelWidthDp,
                settings.edgeGapDp,
                settings.degreesPerStep,
                settings.reverseDirection,
                settings.hapticsEnabled,
            ) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val geo = BezelGeometry(
                        width = size.width,
                        height = size.height,
                        bezelWidthPx = settings.bezelWidthDp.dp.toPx(),
                        edgeGapPx = settings.edgeGapDp.dp.toPx(),
                        touchPaddingPx = 8.dp.toPx(),
                    )
                    if (!geo.contains(down.position.x, down.position.y)) return@awaitEachGesture

                    startAngle = geo.angleOf(down.position.x, down.position.y)
                    fingerAngle = startAngle
                    tracker.start(startAngle)
                    touching = true

                    var finished = false
                    while (!finished) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || change.changedToUpIgnoreConsumed()) {
                            finished = true
                        } else {
                            fingerAngle = geo.angleOf(change.position.x, change.position.y)
                            val steps = tracker.update(fingerAngle, settings.degreesPerStep)
                            if (steps != 0) {
                                currentOnStep(if (settings.reverseDirection) -steps else steps)
                                if (settings.hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            change.consume()
                        }
                    }
                    touching = false
                    tracker.stop()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val gap = settings.edgeGapDp.dp.toPx()
            val band = settings.bezelWidthDp.dp.toPx()
            val outer = minOf(size.width, size.height) / 2f - gap
            val inner = (outer - band).coerceAtLeast(outer * 0.42f)
            val mid = (outer + inner) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val ringWidth = outer - inner

            drawCircle(
                color = BezelColors.RingTrack,
                radius = mid,
                center = center,
                style = Stroke(ringWidth),
            )
            drawCircle(
                color = BezelColors.Outline.copy(alpha = 0.55f),
                radius = outer,
                center = center,
                style = Stroke(1.dp.toPx()),
            )
            drawCircle(
                color = BezelColors.Outline.copy(alpha = 0.3f),
                radius = inner,
                center = center,
                style = Stroke(1.dp.toPx()),
            )

            val tickCount = 72
            for (i in 0 until tickCount) {
                val major = i % 6 == 0
                rotate(i * 360f / tickCount, center) {
                    val r1 = outer - 3.dp.toPx()
                    val r2 = outer - (if (major) 9.dp.toPx() else 6.dp.toPx())
                    drawLine(
                        color = if (major) {
                            BezelColors.Accent.copy(alpha = 0.55f)
                        } else {
                            BezelColors.TextSecondary.copy(alpha = 0.22f)
                        },
                        start = Offset(center.x, center.y - r1),
                        end = Offset(center.x, center.y - r2),
                        strokeWidth = if (major) 1.4.dp.toPx() else 0.9.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            if (touching) {
                var sweep = fingerAngle - startAngle
                while (sweep > 180f) sweep -= 360f
                while (sweep < -180f) sweep += 360f

                drawArc(
                    color = BezelColors.Accent.copy(alpha = 0.16f),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - mid, center.y - mid),
                    size = Size(mid * 2, mid * 2),
                    style = Stroke(ringWidth * 0.92f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = BezelColors.Accent.copy(alpha = 0.9f),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - mid, center.y - mid),
                    size = Size(mid * 2, mid * 2),
                    style = Stroke(ringWidth * 0.16f, cap = StrokeCap.Round),
                )

                val rad = Math.toRadians(fingerAngle.toDouble())
                val knob = Offset(
                    center.x + mid * cos(rad).toFloat(),
                    center.y + mid * sin(rad).toFloat(),
                )
                drawCircle(
                    color = BezelColors.Warm.copy(alpha = 0.18f),
                    radius = ringWidth * 0.42f,
                    center = knob,
                )
                drawCircle(
                    color = BezelColors.Warm,
                    radius = ringWidth * 0.12f + 1.5.dp.toPx(),
                    center = knob,
                )
            }
        }
        content()
    }
}
