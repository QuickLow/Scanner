package com.sharpscan.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Biru cerah: kontras teks putih paling aman dan tidak mengganggu warna hasil scan.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E6FF),
    onPrimaryContainer = Color(0xFF001A41),
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF111417),
    surface = Color(0xFFF7F9FC),
    onSurface = Color(0xFF111417),
    surfaceVariant = Color(0xFFE7EBF0),
    onSurfaceVariant = Color(0xFF44474C),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF00325B),
    primaryContainer = Color(0xFF0F3E6E),
    onPrimaryContainer = Color(0xFFD8E6FF),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE6EAF0),
    surface = Color(0xFF101418),
    onSurface = Color(0xFFE6EAF0),
    surfaceVariant = Color(0xFF262B31),
    onSurfaceVariant = Color(0xFFC3C7CF),
)

@Composable
fun SharpScanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
