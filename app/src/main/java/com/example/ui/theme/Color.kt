package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Signature Obsidian Black & Royal Violet Palette for GENTLE MUSIC
val ObsidianBlack = Color(0xFF07050A)
val VoidSurface = Color(0xFF100C17)
val CardSurface = Color(0xFF181224)
val CardSurfaceHigh = Color(0xFF231A35)
val GlassBorder = Color(0xFF2E2247)

val RoyalViolet = Color(0xFFA855F7)
val ElectricPurple = Color(0xFF8B5CF6)
val SoftLavender = Color(0xFFD8B4FE)
val DeepPlum = Color(0xFF3B1564)
val MagentaPulse = Color(0xFFD946EF)
val CyanAccent = Color(0xFF38BDF8)
val GoldPremium = Color(0xFFF59E0B)
val EmeraldLive = Color(0xFF22C55E)
val RoseAlert = Color(0xFFF43F5E)

val PureWhite = Color(0xFFFFFFFF)
val SoftWhite = Color(0xFFE9E4F5)
val MutedGray = Color(0xFFA599BA)
val SubtleGray = Color(0xFF6E6285)

// Light Theme Daylight Lavender Palette
val LightCanvas = Color(0xFFF7F4FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEDE6F8)
val LightPrimary = Color(0xFF7C3AED)
val LightOnSurface = Color(0xFF150E22)
val LightMuted = Color(0xFF5D5073)

// Gentle Themes Accent Variants
val IndigoAccent = Color(0xFF6366F1)
val IndigoContainer = Color(0xFF1E1B4B)
val RoseAccent = Color(0xFFEC4899)
val RoseContainer = Color(0xFF4A1032)
val EmeraldAccent = Color(0xFF10B981)
val EmeraldContainer = Color(0xFF0C3B2E)

fun parseColorHex(hex: String?, fallback: Color = RoyalViolet): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        val clean = hex.trim().removePrefix("#")
        val parsed = if (clean.length == 6) {
            ("FF$clean").toLong(16)
        } else {
            clean.toLong(16)
        }
        Color(parsed)
    } catch (_: Exception) {
        fallback
    }
}
