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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.cuberchi.virtualbezel.R
import com.cuberchi.virtualbezel.data.BezelSettings

@Composable
fun SettingsScreen(
    settings: BezelSettings,
    serviceEnabled: Boolean,
    onBack: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onEdit: (NumberKey) -> Unit,
    onScrollMode: () -> Unit,
    onUpdate: ((BezelSettings) -> BezelSettings) -> Unit,
    onReset: () -> Unit,
) {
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
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .height(30.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(BezelColors.SurfaceHigh)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphIcon(Glyph.ChevronLeft, size = 11.dp, color = BezelColors.TextPrimary)
                }
                RowSpace(8.dp)
                Text(
                    text = stringResource(R.string.settings_title),
                    color = BezelColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }

            if (!serviceEnabled) {
                SettingRow(
                    title = stringResource(R.string.status_disabled),
                    value = null,
                    onClick = onOpenAccessibility,
                    accent = true,
                    showChevron = false,
                )
                Text(
                    text = stringResource(R.string.service_off_hint),
                    color = BezelColors.TextSecondary,
                    fontSize = 7.sp,
                    lineHeight = 9.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }

            SectionLabel(stringResource(R.string.settings_look_section))
            SettingRow(
                title = stringResource(R.string.setting_sensitivity),
                value = stringResource(R.string.value_level, settings.sensitivity),
                onClick = { onEdit(NumberKey.SENSITIVITY) },
            )
            SettingRow(
                title = stringResource(R.string.setting_width),
                value = stringResource(R.string.value_dp, settings.bezelWidthDp),
                onClick = { onEdit(NumberKey.WIDTH) },
            )
            SettingRow(
                title = stringResource(R.string.setting_gap),
                value = stringResource(R.string.value_dp, settings.edgeGapDp),
                onClick = { onEdit(NumberKey.GAP) },
            )
            ToggleRow(
                title = stringResource(R.string.setting_haptics),
                checked = settings.hapticsEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(hapticsEnabled = value) } },
            )
            SettingRow(
                title = stringResource(R.string.setting_haptic_strength),
                value = stringResource(R.string.value_level, settings.hapticStrength),
                onClick = { onEdit(NumberKey.HAPTIC) },
            )
            SettingRow(
                title = stringResource(R.string.setting_haptic_duration),
                value = stringResource(R.string.value_ms, settings.hapticDurationMs),
                onClick = { onEdit(NumberKey.HAPTIC_MS) },
            )
            ToggleRow(
                title = stringResource(R.string.setting_visual),
                checked = settings.visualHint,
                onCheckedChange = { value -> onUpdate { it.copy(visualHint = value) } },
            )
            ToggleRow(
                title = stringResource(R.string.setting_reverse),
                checked = settings.reverseDirection,
                onCheckedChange = { value -> onUpdate { it.copy(reverseDirection = value) } },
            )

            SectionLabel(stringResource(R.string.settings_behavior_section))
            SettingRow(
                title = stringResource(R.string.setting_scroll_mode),
                value = scrollModeLabel(settings.scrollMode),
                onClick = onScrollMode,
            )
            SettingRow(
                title = stringResource(R.string.setting_swipe),
                value = stringResource(R.string.value_dp, settings.swipeDistanceDp),
                onClick = { onEdit(NumberKey.SWIPE) },
            )
            ToggleRow(
                title = stringResource(R.string.setting_hide_own_app),
                checked = settings.hideInOwnApp,
                onCheckedChange = { value -> onUpdate { it.copy(hideInOwnApp = value) } },
            )

            VSpace(4.dp)
            SettingRow(
                title = stringResource(R.string.diagnostics_title),
                value = null,
                onClick = onOpenDiagnostics,
            )

            VSpace(8.dp)
            SettingRow(
                title = stringResource(R.string.action_reset),
                value = null,
                onClick = {
                    onReset()
                    Toast.makeText(context, R.string.reset_done, Toast.LENGTH_SHORT).show()
                },
                danger = true,
                showChevron = false,
            )
            Text(
                text = "v1.0.0 · Wear OS 3+",
                color = BezelColors.TextSecondary.copy(alpha = 0.45f),
                fontSize = 6.5.sp,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun scrollModeLabel(mode: com.cuberchi.virtualbezel.data.ScrollMode): String = when (mode) {
    com.cuberchi.virtualbezel.data.ScrollMode.AUTO -> stringResource(R.string.scroll_mode_auto)
    com.cuberchi.virtualbezel.data.ScrollMode.NODE -> stringResource(R.string.scroll_mode_node)
    com.cuberchi.virtualbezel.data.ScrollMode.GESTURE -> stringResource(R.string.scroll_mode_gesture)
    com.cuberchi.virtualbezel.data.ScrollMode.ROTARY -> stringResource(R.string.scroll_mode_rotary)
}

