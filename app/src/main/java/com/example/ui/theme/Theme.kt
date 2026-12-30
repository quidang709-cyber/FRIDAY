package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FridayColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = VoidBlack,
    primaryContainer = Color(0xFF0A2A43),
    onPrimaryContainer = NeonCyan,
    secondary = HoloViolet,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF201847),
    onSecondaryContainer = Color(0xFFDCD3FF),
    tertiary = ElectricBlue,
    onTertiary = TextPrimary,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = ObsidianBg,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF111A2E),
    onSurfaceVariant = TextSecondary,
    outline = Color(0x4438BDF8),
    outlineVariant = Color(0x22FFFFFF),
    error = StatusError,
    onError = VoidBlack,
    errorContainer = Color(0xFF3F1220),
    onErrorContainer = StatusError,
)

private val FridayShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FridayTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FridayColorScheme,
        typography = AppTypography,
        shapes = FridayShapes,
        content = content
    )
}
