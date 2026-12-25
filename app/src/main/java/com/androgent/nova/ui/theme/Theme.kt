package com.androgent.nova.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NovaCyan = Color(0xFF00E5FF)
val NovaIndigo = Color(0xFF6366F1)
val NovaDeepBg = Color(0xFF070B14)
val NovaSurface = Color(0xFF101726)
val NovaSurfaceAlt = Color(0xFF182238)
val NovaEmerald = Color(0xFF10B981)
val NovaAmber = Color(0xFFF59E0B)

private val DarkPalette = darkColorScheme(
    primary = NovaCyan,
    onPrimary = Color(0xFF00141A),
    secondary = NovaIndigo,
    onSecondary = Color.White,
    background = NovaDeepBg,
    onBackground = Color(0xFFEAF2FF),
    surface = NovaSurface,
    onSurface = Color(0xFFEAF2FF),
    surfaceVariant = NovaSurfaceAlt,
    onSurfaceVariant = Color(0xFF9DB2D4)
)

private val LightPalette = lightColorScheme(
    primary = Color(0xFF007A8C),
    onPrimary = Color.White,
    secondary = NovaIndigo,
    onSecondary = Color.White,
    background = Color(0xFFF4F7FC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8EEF8),
    onSurfaceVariant = Color(0xFF475569)
)

@Composable
fun AndrogentTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkPalette else LightPalette,
        content = content
    )
}
