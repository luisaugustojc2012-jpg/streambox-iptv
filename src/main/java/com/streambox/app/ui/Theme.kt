package com.streambox.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0B0B0F)
val Accent = Color(0xFFE11D2E)
val CardColor = Color(0xFF1B1B22)
val Muted = Color(0xFFB3B3BD)

@Composable
fun StreamBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            background = Bg,
            onBackground = Color.White,
            surface = CardColor,
            onSurface = Color.White
        ),
        content = content
    )
}
