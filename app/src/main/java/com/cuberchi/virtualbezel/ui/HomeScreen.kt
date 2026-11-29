package com.cuberchi.virtualbezel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.cuberchi.virtualbezel.R
import com.cuberchi.virtualbezel.data.BezelSettings

@Composable
fun HomeScreen(
    settings: BezelSettings,
    serviceEnabled: Boolean,
    regionFailed: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onEnableService: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    var level by remember { mutableIntStateOf(52) }

    val demoOnStep: (Int) -> Unit = { steps ->
        level = (level + steps * 3).coerceIn(0, 100)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BezelColors.Background),
    ) {
        InteractiveBezel(settings = settings, onStep = demoOnStep) {
            Column(
                modifier = Modifier.width(108.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.home_title),
                    color = BezelColors.TextSecondary,
                    fontSize = 8.sp,
                    letterSpacing = 2.sp,
                    maxLines = 1,
                )
                Text(
                    text = level.toString(),
                    color = BezelColors.Accent,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Light,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.home_demo_hint),
                    color = BezelColors.TextSecondary.copy(alpha = 0.6f),
                    fontSize = 7.sp,
                    maxLines = 1,
                )

                if (regionFailed) {
                    VSpace(4.dp)
                    Text(
                        text = stringResource(R.string.diag_region_fail),
                        color = BezelColors.Danger,
                        fontSize = 7.sp,
                        maxLines = 1,
                    )
                }

                VSpace(6.dp)

                val label: String
                val tint: Color
                when {
                    !serviceEnabled -> {
                        label = stringResource(R.string.status_disabled)
                        tint = BezelColors.Warm
                    }

                    regionFailed -> {
                        label = stringResource(R.string.status_region_failed)
                        tint = BezelColors.Danger
                    }

                    !settings.overlayEnabled -> {
                        label = stringResource(R.string.status_overlay_off)
                        tint = BezelColors.Warm
                    }

                    else -> {
                        label = stringResource(R.string.status_enabled)
                        tint = BezelColors.Accent
                    }
                }

                StatusChip(label = label, color = tint) {
                    when {
                        !serviceEnabled -> onEnableService()
                        regionFailed -> onOpenDiagnostics()
                        else -> onToggleOverlay(!settings.overlayEnabled)
                    }
                }

                VSpace(6.dp)
                BezelButton(
                    text = stringResource(R.string.action_settings),
                    onClick = onOpenSettings,
                    height = 26.dp,
                )
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(color, 4.dp)
        RowSpace(4.dp)
        Text(
            text = label,
            color = color,
            fontSize = 7.5.sp,
            maxLines = 1,
        )
    }
}
