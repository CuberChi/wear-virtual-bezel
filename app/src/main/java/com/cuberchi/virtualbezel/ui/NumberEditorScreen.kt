package com.cuberchi.virtualbezel.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.cuberchi.virtualbezel.R

@Composable
fun NumberEditorScreen(
    title: String,
    unit: String,
    hint: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    onValueChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BezelColors.Background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.width(112.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                color = BezelColors.TextSecondary,
                fontSize = 8.sp,
                letterSpacing = 1.5.sp,
                maxLines = 1,
            )
            Row {
                Text(
                    text = value.toString(),
                    color = BezelColors.Accent,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Light,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = unit,
                    color = BezelColors.TextSecondary,
                    fontSize = 8.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .alignByBaseline()
                        .padding(start = 3.dp, bottom = 5.dp),
                )
            }
            VSpace(6.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CircleActionButton(
                    glyph = Glyph.Minus,
                    enabled = value > min,
                    onClick = { onValueChange((value - step).coerceAtLeast(min)) },
                )
                CircleActionButton(
                    glyph = Glyph.Plus,
                    enabled = value < max,
                    onClick = { onValueChange((value + step).coerceAtMost(max)) },
                )
            }
            VSpace(8.dp)
            Text(
                text = hint,
                color = BezelColors.TextSecondary,
                fontSize = 7.sp,
                lineHeight = 9.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(108.dp),
            )
            VSpace(7.dp)
            BezelButton(
                text = stringResource(R.string.action_done),
                onClick = onBack,
                height = 26.dp,
            )
        }
    }
}
