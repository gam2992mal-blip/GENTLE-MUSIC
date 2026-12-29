package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class GentleThemePreset(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val primaryHex: String,
    val secondaryHex: String,
) {
    ROYAL_VIOLET("royal_violet", "بنفسجي ملكي", "Royal Violet", "#A855F7", "#8B5CF6"),
    CYBER_INDIGO("cyber_indigo", "نيلي فضائي", "Cyber Indigo", "#6366F1", "#818CF8"),
    MAGENTA_PULSE("magenta_pulse", "وردي ليلي", "Magenta Pulse", "#EC4899", "#D946EF"),
    EMERALD_NOIR("emerald_noir", "زمردي داكن", "Emerald Noir", "#10B981", "#34D399");

    companion object {
        fun fromId(id: String?): GentleThemePreset =
            entries.firstOrNull { it.id == id } ?: ROYAL_VIOLET
    }
}

private val GentleShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GentleMusicTheme(
    darkTheme: Boolean = true,
    preset: GentleThemePreset = GentleThemePreset.ROYAL_VIOLET,
    isArabic: Boolean = true,
    content: @Composable () -> Unit,
) {
    val primaryColor = parseColorHex(preset.primaryHex, RoyalViolet)
    val secondaryColor = parseColorHex(preset.secondaryHex, ElectricPurple)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = PureWhite,
            primaryContainer = DeepPlum,
            onPrimaryContainer = SoftLavender,
            secondary = secondaryColor,
            onSecondary = PureWhite,
            secondaryContainer = CardSurfaceHigh,
            onSecondaryContainer = SoftWhite,
            tertiary = MagentaPulse,
            onTertiary = PureWhite,
            background = ObsidianBlack,
            onBackground = PureWhite,
            surface = VoidSurface,
            onSurface = PureWhite,
            surfaceVariant = CardSurface,
            onSurfaceVariant = MutedGray,
            surfaceContainerLowest = ObsidianBlack,
            surfaceContainerLow = VoidSurface,
            surfaceContainer = CardSurface,
            surfaceContainerHigh = CardSurfaceHigh,
            surfaceContainerHighest = Color(0xFF2B2042),
            outline = GlassBorder,
            outlineVariant = Color(0xFF201733),
            error = RoseAlert,
            onError = PureWhite,
        )
    } else {
        lightColorScheme(
            primary = if (preset == GentleThemePreset.ROYAL_VIOLET) LightPrimary else primaryColor,
            onPrimary = PureWhite,
            primaryContainer = Color(0xFFEDE9FE),
            onPrimaryContainer = Color(0xFF3B0764),
            secondary = secondaryColor,
            onSecondary = PureWhite,
            secondaryContainer = LightSurfaceVariant,
            onSecondaryContainer = LightOnSurface,
            tertiary = MagentaPulse,
            background = LightCanvas,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightMuted,
            surfaceContainerLow = LightSurface,
            surfaceContainer = Color(0xFFF3EEFA),
            surfaceContainerHigh = LightSurfaceVariant,
            outline = Color(0xFFD6C8EE),
            outlineVariant = Color(0xFFE7DEF5),
            error = RoseAlert,
            onError = PureWhite,
        )
    }

    val direction = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = GentleShapes,
            content = content,
        )
    }
}
