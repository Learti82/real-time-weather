package com.realtimeweather.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Scheme = darkColorScheme(
    primary = Color(0xFF9CC3FF),
    onPrimary = Color(0xFF0B1E3F),
    primaryContainer = Color(0xFF27406B),
    onPrimaryContainer = Color(0xFFD8E5FF),
    secondary = Color(0xFFB9B4FF),
    background = Color(0xFF0E1830),
    onBackground = Color.White,
    surface = Color(0xFF15213D),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF24324F),
    onSurfaceVariant = Color(0xFFC6D0E6),
    surfaceContainer = Color(0xFF1A2745),
    surfaceContainerHigh = Color(0xFF213052),
    surfaceContainerHighest = Color(0xFF2A3A5E),
    outline = Color(0xFF6C7A97),
    error = Color(0xFFFFB4AB),
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
)

@Composable
fun WeatherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = AppTypography, content = content)
}
