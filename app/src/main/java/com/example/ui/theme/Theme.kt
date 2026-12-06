package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VmsDarkColorScheme = darkColorScheme(
    primary = VmsColors.BrandCrimson,
    onPrimary = Color.White,
    primaryContainer = VmsColors.AccentSoft,
    onPrimaryContainer = VmsColors.AccentInk,
    secondary = VmsColors.LiveEmerald,
    onSecondary = VmsColors.BgCanvas,
    secondaryContainer = VmsColors.LiveEmeraldSoft,
    onSecondaryContainer = VmsColors.LiveEmeraldInk,
    tertiary = VmsColors.InfoSky,
    onTertiary = VmsColors.BgCanvas,
    tertiaryContainer = VmsColors.InfoSkySoft,
    onTertiaryContainer = VmsColors.InfoSkyInk,
    background = VmsColors.BgCanvas,
    onBackground = VmsColors.InkPrimary,
    surface = VmsColors.BgElevated,
    onSurface = VmsColors.InkPrimary,
    surfaceVariant = VmsColors.BgSurface,
    onSurfaceVariant = VmsColors.InkSecondary,
    outline = VmsColors.BorderRim,
    outlineVariant = VmsColors.Hairline,
    error = VmsColors.BrandCrimson,
    onError = Color.White
)

private val VmsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VmsMobileTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VmsDarkColorScheme,
        typography = VmsTypography,
        shapes = VmsShapes,
        content = content
    )
}
