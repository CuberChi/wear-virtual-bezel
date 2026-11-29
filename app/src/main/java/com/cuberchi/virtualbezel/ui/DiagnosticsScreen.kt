package com.cuberchi.virtualbezel.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.cuberchi.virtualbezel.R
import com.cuberchi.virtualbezel.bezel.BezelAccessibilityService
import com.cuberchi.virtualbezel.bezel.BezelDiagnostics
import com.cuberchi.virtualbezel.bezel.DiagnosticState
import com.cuberchi.virtualbezel.bezel.RotaryInjector
import com.cuberchi.virtualbezel.data.BezelSettings

@Composable
fun DiagnosticsScreen(
    settings: BezelSettings,
    onBack: () -> Unit,
    onUpdate: ((BezelSettings) -> BezelSettings) -> Unit,
) {
    val state by BezelDiagnostics.state.collectAsState()
    val context = LocalContext.current
    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BezelColors.Background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 44.dp),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(BezelColors.SurfaceHigh)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphIcon(Glyph.ChevronLeft, size = 10.dp, color = BezelColors.TextPrimary)
                }
                RowSpace(7.dp)
                Text(
                    text = stringResource(R.string.diagnostics_title),
                    color = BezelColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }

            DiagnosticRow(
                label = stringResource(R.string.diag_service),
                value = stringResource(
                    if (state.serviceConnected) R.string.diag_connected
                    else R.string.diag_disconnected,
                ),
                ok = state.serviceConnected,
            )
            DiagnosticRow(
                label = stringResource(R.string.diag_overlay),
                value = stringResource(
                    if (state.overlayAttached) R.string.diag_attached
                    else R.string.diag_not_attached,
                ),
                ok = state.overlayAttached,
            )
            DiagnosticRow(
                label = stringResource(R.string.diag_region),
                value = stringResource(
                    when {
                        state.regionFailed -> R.string.diag_region_fail
                        state.regionApplied -> R.string.diag_region_ok
                        else -> R.string.diag_region_wait
                    },
                ),
                ok = state.regionApplied && !state.regionFailed,
                bad = state.regionFailed,
            )
            DiagnosticRow(
                label = stringResource(R.string.diag_touch),
                value = "${state.touchCount} / ${state.stepCount}",
                ok = state.stepCount > 0,
            )
            DiagnosticRow(
                label = stringResource(R.string.diag_gesture),
                value = "${state.gestureAccepted} / ${state.gestureCompleted} / ${state.gestureRejected}",
                ok = state.gestureCompleted > 0,
            )
            DiagnosticRow(
                label = stringResource(R.string.diag_node),
                value = "${state.nodeOk} / ${state.nodeFail}",
                ok = state.nodeOk > 0,
            )

            val shizukuRunning = RotaryInjector.isRunning()
            val shizukuGranted = RotaryInjector.isGranted()
            DiagnosticRow(
                label = stringResource(R.string.diag_shizuku),
                value = stringResource(
                    when {
                        shizukuGranted -> R.string.diag_shizuku_ok
                        shizukuRunning -> R.string.diag_shizuku_unauth
                        else -> R.string.diag_shizuku_off
                    },
                ),
                ok = shizukuGranted,
                bad = shizukuRunning && !shizukuGranted,
            )
            DiagnosticRow(
                label = stringResource(R.string.diag_rotary),
                value = state.rotaryCount.toString(),
                ok = state.rotaryCount > 0,
            )

            val error = state.lastError
            if (error != null) {
                Text(
                    text = stringResource(R.string.diag_last_error, error),
                    color = BezelColors.Danger,
                    fontSize = 7.sp,
                    lineHeight = 9.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                )
            }

            VSpace(6.dp)
            BezelButton(
                text = stringResource(R.string.diag_test_inject),
                onClick = {
                    val service = BezelAccessibilityService.instance
                    if (service == null) {
                        Toast.makeText(
                            context,
                            R.string.diag_inject_unavailable,
                            Toast.LENGTH_SHORT,
                        ).show()
                    } else {
                        service.testInjection()
                        Toast.makeText(context, R.string.diag_inject_sent, Toast.LENGTH_SHORT)
                            .show()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(28.dp),
                container = BezelColors.AccentSoft,
                contentColor = BezelColors.Accent,
            )
            VSpace(4.dp)
            Row(modifier = Modifier.fillMaxWidth()) {
                BezelButton(
                    text = stringResource(R.string.diag_test_rotary),
                    onClick = {
                        val ok = RotaryInjector.inject(1f)
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.diag_test_result,
                                context.getString(
                                    if (ok) R.string.diag_test_ok else R.string.diag_test_rejected,
                                ),
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    modifier = Modifier.weight(1f).height(26.dp),
                )
                RowSpace(6.dp)
                BezelButton(
                    text = stringResource(R.string.diag_test_wheel),
                    onClick = {
                        val ok = RotaryInjector.injectWheel(1f)
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.diag_test_result,
                                context.getString(
                                    if (ok) R.string.diag_test_ok else R.string.diag_test_rejected,
                                ),
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    modifier = Modifier.weight(1f).height(26.dp),
                )
            }
            VSpace(4.dp)
            BezelButton(
                text = stringResource(R.string.diag_shizuku_request),
                onClick = {
                    if (!shizukuRunning) {
                        Toast.makeText(
                            context,
                            R.string.diag_shizuku_missing,
                            Toast.LENGTH_SHORT,
                        ).show()
                    } else {
                        RotaryInjector.requestPermission()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(26.dp),
            )
            VSpace(4.dp)
            BezelButton(
                text = stringResource(R.string.diag_retry),
                onClick = {
                    BezelAccessibilityService.instance?.retryOverlay()
                    Toast.makeText(context, R.string.diag_retry_done, Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth().height(26.dp),
            )

            VSpace(4.dp)
            ToggleRow(
                title = stringResource(R.string.diag_always_ring),
                checked = settings.alwaysShowRing,
                onCheckedChange = { value -> onUpdate { it.copy(alwaysShowRing = value) } },
            )
            ToggleRow(
                title = stringResource(R.string.diag_show_in_app),
                checked = !settings.hideInOwnApp,
                onCheckedChange = { value -> onUpdate { it.copy(hideInOwnApp = !value) } },
            )

            Text(
                text = stringResource(R.string.diag_gap_presets),
                color = BezelColors.TextSecondary,
                fontSize = 7.5.sp,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 3.dp),
            )
            Row(modifier = Modifier.padding(start = 4.dp)) {
                listOf(8, 16, 24, 32).forEach { gap ->
                    GapPreset(
                        gap = gap,
                        selected = settings.edgeGapDp == gap,
                        onClick = { onUpdate { it.copy(edgeGapDp = gap) } },
                    )
                    RowSpace(6.dp)
                }
            }
            Text(
                text = stringResource(R.string.diag_rotary_step),
                color = BezelColors.TextSecondary,
                fontSize = 7.5.sp,
                modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 3.dp),
            )
            Row(modifier = Modifier.padding(start = 4.dp)) {
                listOf(0.02f, 0.08f, 0.15f, 0.35f).forEach { step ->
                    StepPreset(
                        step = step,
                        selected = kotlin.math.abs(settings.rotaryStep - step) < 0.001f,
                        onClick = { onUpdate { it.copy(rotaryStep = step) } },
                    )
                    RowSpace(6.dp)
                }
            }
            ToggleRow(
                title = stringResource(R.string.diag_use_wheel),
                checked = settings.useWheelForRotary,
                onCheckedChange = { value -> onUpdate { it.copy(useWheelForRotary = value) } },
            )
            Text(
                text = stringResource(R.string.diag_gap_hint),
                color = BezelColors.TextSecondary,
                fontSize = 6.5.sp,
                lineHeight = 8.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            )

            VSpace(4.dp)
            BezelButton(
                text = stringResource(R.string.diag_reset),
                onClick = { BezelDiagnostics.resetCounters() },
                modifier = Modifier.fillMaxWidth().height(24.dp),
                container = BezelColors.Surface,
            )
        }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
    ok: Boolean,
    bad: Boolean = false,
) {
    val color = when {
        bad -> BezelColors.Danger
        ok -> BezelColors.Accent
        else -> BezelColors.TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(color, 3.dp)
        RowSpace(5.dp)
        Text(
            text = label,
            color = BezelColors.TextSecondary,
            fontSize = 7.5.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            color = color,
            fontSize = 7.5.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun GapPreset(gap: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(22.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) BezelColors.AccentSoft else BezelColors.SurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$gap",
            color = if (selected) BezelColors.Accent else BezelColors.TextSecondary,
            fontSize = 7.5.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun StepPreset(step: Float, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(22.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) BezelColors.AccentSoft else BezelColors.SurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = String.format(java.util.Locale.US, "%.2f", step),
            color = if (selected) BezelColors.Accent else BezelColors.TextSecondary,
            fontSize = 7.5.sp,
            maxLines = 1,
        )
    }
}

