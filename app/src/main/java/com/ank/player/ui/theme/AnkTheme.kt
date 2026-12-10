package com.ank.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ANKColors = darkColorScheme(
    primary = Color(0xFF42D9FF),
    onPrimary = Color(0xFF04131A),
    secondary = Color(0xFF8A7CFF),
    background = Color(0xFF080B13),
    surface = Color(0xFF111725),
    surfaceVariant = Color(0xFF1A2434),
    onBackground = Color(0xFFF3F7FC),
    onSurface = Color(0xFFF3F7FC),
    onSurfaceVariant = Color(0xFFA5B1C2)
)

@Composable
fun ANKPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ANKColors,
        content = content
    )
}
