package com.ank.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ANKColors = lightColorScheme(
    primary = Color(0xFF1769D2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEAFF),
    onPrimaryContainer = Color(0xFF12345C),
    secondary = Color(0xFF347CCF),
    onSecondary = Color.White,
    background = Color(0xFFF4F7FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFEAF1FA),
    onBackground = Color(0xFF17243A),
    onSurface = Color(0xFF17243A),
    onSurfaceVariant = Color(0xFF66758B),
    outline = Color(0xFFCAD6E6)
)

@Composable
fun ANKPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ANKColors, content = content)
}
