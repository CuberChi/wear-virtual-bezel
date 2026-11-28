package com.cuberchi.virtualbezel.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text

enum class Glyph { Plus, Minus, ChevronRight, ChevronLeft, Check }

/**
 * Minimal vector glyphs drawn with Canvas, so the app does not need an icon dependency and the
 * strokes stay crisp at watch sizes.
 */
@Composable
fun GlyphIcon(
    glyph: Glyph,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.7.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            Glyph.Plus -> {
                drawLine(color, Offset(w * 0.22f, h / 2f), Offset(w * 0.78f, h / 2f), sw, StrokeCap.Round)
                drawLine(color, Offset(w / 2f, h * 0.22f), Offset(w / 2f, h * 0.78f), sw, StrokeCap.Round)
            }

            Glyph.Minus -> {
                drawLine(color, Offset(w * 0.22f, h / 2f), Offset(w * 0.78f, h / 2f), sw, StrokeCap.Round)
            }

            Glyph.ChevronRight -> {
                val path = Path().apply {
                    moveTo(w * 0.38f, h * 0.24f)
                    lineTo(w * 0.64f, h * 0.5f)
                    lineTo(w * 0.38f, h * 0.76f)
                }
                drawPath(path, color, style = stroke)
            }

            Glyph.ChevronLeft -> {
                val path = Path().apply {
                    moveTo(w * 0.62f, h * 0.24f)
                    lineTo(w * 0.36f, h * 0.5f)
                    lineTo(w * 0.62f, h * 0.76f)
                }
                drawPath(path, color, style = stroke)
            }

            Glyph.Check -> {
                val path = Path().apply {
                    moveTo(w * 0.2f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.72f)
                    lineTo(w * 0.8f, h * 0.3f)
                }
                drawPath(path, color, style = stroke)
            }
        }
    }
}

@Composable
fun BezelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = BezelColors.SurfaceHigh,
    contentColor: Color = BezelColors.TextPrimary,
    height: Dp = 30.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(if (pressed) container.copy(alpha = 0.65f) else container)
            .border(1.dp, BezelColors.Outline, RoundedCornerShape(50))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun CircleActionButton(
    glyph: Glyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 44.dp,
) {
    val tint = if (enabled) BezelColors.Accent else BezelColors.TextSecondary.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(BezelColors.SurfaceHigh)
            .border(1.dp, if (enabled) BezelColors.Outline else BezelColors.Outline.copy(alpha = 0.4f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, size = size * 0.45f, color = tint)
    }
}

@Composable
fun SettingRow(
    title: String,
    value: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    showChevron: Boolean = true,
    danger: Boolean = false,
) {
    val titleColor = when {
        danger -> BezelColors.Danger
        accent -> BezelColors.Accent
        else -> BezelColors.TextPrimary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = 11.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (value != null) {
            Text(
                text = value,
                color = if (accent) BezelColors.Accent else BezelColors.TextSecondary,
                fontSize = 9.5.sp,
                maxLines = 1,
            )
            Spacer(Modifier.width(3.dp))
        }
        if (showChevron) {
            GlyphIcon(
                glyph = Glyph.ChevronRight,
                size = 9.dp,
                color = BezelColors.TextSecondary.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = BezelColors.TextPrimary,
            fontSize = 11.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        SwitchIndicator(checked)
    }
}

@Composable
private fun SwitchIndicator(checked: Boolean) {
    val offset by animateDpAsState(
        targetValue = if (checked) 13.dp else 0.dp,
        animationSpec = tween(durationMillis = 140),
        label = "switchThumb",
    )
    Box(
        modifier = Modifier
            .size(width = 29.dp, height = 17.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (checked) BezelColors.Accent else BezelColors.SurfaceHigh)
            .border(
                1.dp,
                if (checked) BezelColors.Accent else BezelColors.Outline,
                RoundedCornerShape(9.dp),
            )
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = offset)
                .size(13.dp)
                .clip(CircleShape)
                .background(if (checked) Color(0xFF06120F) else BezelColors.TextSecondary),
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = BezelColors.TextSecondary,
        fontSize = 7.5.sp,
        letterSpacing = 1.sp,
        maxLines = 1,
        modifier = modifier.fillMaxWidth().padding(start = 8.dp, top = 10.dp, bottom = 2.dp),
    )
}

@Composable
fun Dot(color: Color, size: Dp = 4.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun VSpace(height: Dp) {
    Spacer(Modifier.height(height))
}

@Composable
fun RowSpace(width: Dp) {
    Spacer(Modifier.width(width))
}

@Composable
fun CenteredRow(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}
