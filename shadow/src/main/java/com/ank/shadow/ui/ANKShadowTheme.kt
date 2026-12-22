package com.ank.shadow.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val AnkInk = Color(0xFF182B50)
internal val AnkBlue = Color(0xFF245BDB)
internal val AnkRed = Color(0xFFD83B45)
internal val AnkCanvas = Color(0xFFF3F5F8)
internal val AnkMuted = Color(0xFF69758A)
internal val AnkPaleBlue = Color(0xFFEAF0FF)

@Composable
fun ANKShadowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = AnkBlue,
            onPrimary = Color.White,
            secondary = AnkRed,
            onSecondary = Color.White,
            background = Color.White,
            onBackground = AnkInk,
            surface = Color.White,
            onSurface = AnkInk,
            surfaceVariant = AnkCanvas,
            onSurfaceVariant = AnkMuted
        ),
        content = content
    )
}
