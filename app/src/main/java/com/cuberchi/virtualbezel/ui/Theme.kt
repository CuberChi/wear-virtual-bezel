package com.cuberchi.virtualbezel.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.MaterialTheme

/** Hand-tuned palette: OLED black, mint accent, warm indicator. */
object BezelColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF0E1214)
    val SurfaceHigh = Color(0xFF182024)
    val Outline = Color(0xFF2A3439)
    val Accent = Color(0xFF7FE7D3)
    val AccentSoft = Color(0x337FE7D3)
    val Warm = Color(0xFFF2C879)
    val TextPrimary = Color(0xFFEFF4F6)
    val TextSecondary = Color(0xFF93A0A8)
    val Danger = Color(0xFFFF8A80)
    val RingTrack = Color(0xFF111719)
}

@Composable
fun VirtualBezelTheme(content: @Composable () -> Unit) {
    MaterialTheme(content = content)
}
