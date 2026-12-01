package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LayarTvColorScheme = darkColorScheme(
    primary = CinemaCrimson,
    onPrimary = TextPrimary,
    primaryContainer = CinemaCrimsonBright,
    onPrimaryContainer = TextPrimary,
    secondary = CinemaGold,
    onSecondary = CinemaObsidian,
    secondaryContainer = CinemaSurfaceElevated,
    onSecondaryContainer = CinemaGoldSoft,
    tertiary = CinemaEmerald,
    background = CinemaObsidian,
    onBackground = TextPrimary,
    surface = CinemaSurface,
    onSurface = TextPrimary,
    surfaceVariant = CinemaSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CinemaCardBorder,
    outlineVariant = TextMuted
)

val LayarTvShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LayarTvTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LayarTvColorScheme,
        typography = LayarTvTypography,
        shapes = LayarTvShapes,
        content = content
    )
}
