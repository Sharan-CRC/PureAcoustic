package com.pureacoustic.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AcousticPalette {
    val Black = Color(0xFF000000)
    val Hairline = Color(0xFF1E1E1E)
    val SubtleBorder = Color(0xFF2E2E2E)
    val TextPrimary = Color(0xFFF5F5F5)
    val TextSecondary = Color(0xFFA3A3A3)
    val TextMuted = Color(0xFF636363)
    val Green = Color(0xFF4ADE80)
    val Cyan = Color(0xFF22D3EE)
    val Amber = Color(0xFFFBBF24)
    val Orange = Color(0xFFFB923C)
    val Red = Color(0xFFF87171)
}

private val PureDarkScheme = darkColorScheme(
    primary = AcousticPalette.Green,
    background = AcousticPalette.Black,
    surface = AcousticPalette.Black,
    onBackground = AcousticPalette.TextPrimary,
    onSurface = AcousticPalette.TextPrimary
)

@Composable
fun PureAcousticTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PureDarkScheme,
        content = content
    )
}
