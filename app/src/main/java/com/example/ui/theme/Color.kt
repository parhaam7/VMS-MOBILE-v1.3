package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Ultra-Minimal Floating-Glass Obsidian Palette (VMS Mobile Spec)
object VmsColors {
    val BgCanvas = Color(0xFF0A0A0D)
    val BgElevated = Color(0xFF141418)
    val BgSurface = Color(0xFF18181E)
    val BgGlass = Color(0xCC18181E)       // 80% frosted obsidian glass
    val BgGlassStrong = Color(0xEB15151B) // 92% solid-glass sheet surface
    val BgGlassPill = Color(0xBD18181E)   // 74% floating header pill
    val BgSubtle = Color(0x0FFFFFFF)      // 6% subtle white fill
    val BgSubtleHover = Color(0x18FFFFFF) // 9.5% subtle interactive fill

    val BorderRim = Color(0x21FFFFFF)     // 13% liquid-glass rim
    val BorderStrong = Color(0x38FFFFFF)  // 22% highlighted rim
    val Hairline = Color(0x14FFFFFF)      // 8% borderless divider

    val InkPrimary = Color(0xFFF5F5F7)
    val InkSecondary = Color(0x9EF5F5F7)  // 62%
    val InkTertiary = Color(0x61F5F5F7)   // 38%

    val BrandCrimson = Color(0xFFEF3A47)
    val BrandCrimsonDeep = Color(0xFFB81E2B)
    val AccentSoft = Color(0x29EF3A47)    // 16%
    val AccentInk = Color(0xFFFF8E96)

    val LiveEmerald = Color(0xFF34D399)
    val LiveEmeraldInk = Color(0xFF6EE7B7)
    val LiveEmeraldSoft = Color(0x2434D399)

    val WarnAmber = Color(0xFFFBBF24)
    val WarnAmberSoft = Color(0x24FBBF24)

    val InfoSky = Color(0xFF60A5FA)
    val InfoSkyInk = Color(0xFF7DD3FC)
    val InfoSkySoft = Color(0x2460A5FA)

    // 7 VMS 2.6 AI Engine semantic colors
    val EngineFace = Color(0xFFFF6F71)
    val EngineVehicle = Color(0xFFE8A54B)
    val EngineObject = Color(0xFF9AA7FF)
    val EnginePpe = Color(0xFFC58BFF)
    val EngineArea = Color(0xFFFF9FC2)
    val EngineCount = Color(0xFFB8C4CE)
    val EngineFire = Color(0xFFEE7A45)
}
