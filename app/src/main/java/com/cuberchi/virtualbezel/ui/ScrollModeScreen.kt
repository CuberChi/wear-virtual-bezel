package com.cuberchi.virtualbezel.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.cuberchi.virtualbezel.R
import com.cuberchi.virtualbezel.data.ScrollMode

@Composable
fun ScrollModeScreen(
    current: ScrollMode,
    onSelect: (ScrollMode) -> Unit,
    onBack: () -> Unit,
) {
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
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.setting_scroll_mode),
                color = BezelColors.TextSecondary,
                fontSize = 8.sp,
                letterSpacing = 1.5.sp,
                maxLines = 1,
            )
            VSpace(6.dp)
            ScrollMode.entries.forEach { mode ->
                ModeRow(mode = mode, selected = mode == current) { onSelect(mode) }
            }
        }
    }
}

@Composable
private fun ModeRow(
    mode: ScrollMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = modeTitle(mode),
                color = if (selected) BezelColors.Accent else BezelColors.TextPrimary,
                fontSize = 9.sp,
                maxLines = 1,
            )
            Text(
                text = modeDescription(mode),
                color = BezelColors.TextSecondary,
                fontSize = 6.5.sp,
                lineHeight = 8.sp,
                maxLines = 2,
            )
        }
        if (selected) {
            RowSpace(4.dp)
            GlyphIcon(Glyph.Check, size = 10.dp, color = BezelColors.Accent)
        }
    }
}

@Composable
private fun modeTitle(mode: ScrollMode): String = when (mode) {
    ScrollMode.AUTO -> stringResource(R.string.scroll_mode_auto)
    ScrollMode.NODE -> stringResource(R.string.scroll_mode_node)
    ScrollMode.GESTURE -> stringResource(R.string.scroll_mode_gesture)
    ScrollMode.ROTARY -> stringResource(R.string.scroll_mode_rotary)
}

@Composable
private fun modeDescription(mode: ScrollMode): String = when (mode) {
    ScrollMode.AUTO -> stringResource(R.string.scroll_mode_auto_desc)
    ScrollMode.NODE -> stringResource(R.string.scroll_mode_node_desc)
    ScrollMode.GESTURE -> stringResource(R.string.scroll_mode_gesture_desc)
    ScrollMode.ROTARY -> stringResource(R.string.scroll_mode_rotary_desc)
}
