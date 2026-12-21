package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light & Dark Theme Color Presets (0 = Royal Violet, 1 = Black & White Monochrome, 2 = Ocean Blue, 3 = Emerald, 4 = Crimson Rose, 5 = Amber Gold)
enum class ChatgramThemePreset(
    val index: Int,
    val label: String,
    val swatchLight: Color,
    val swatchDark: Color
) {
    ROYAL_VIOLET(0, "Royal Violet", Color(0xFF7C3AED), Color(0xFFA855F7)),
    MONOCHROME(1, "Black & White", Color(0xFF111111), Color(0xFFFFFFFF)),
    OCEAN_BLUE(2, "Ocean Blue", Color(0xFF2563EB), Color(0xFF38BDF8)),
    EMERALD_JADE(3, "Emerald", Color(0xFF059669), Color(0xFF34D399)),
    CRIMSON_ROSE(4, "Rose Velvet", Color(0xFFE11D48), Color(0xFFFB7185)),
    AMBER_GOLD(5, "Crown Gold", Color(0xFFD97706), Color(0xFFFBBF24));

    companion object {
        fun fromIndex(index: Int): ChatgramThemePreset =
            entries.firstOrNull { it.index == index } ?: ROYAL_VIOLET
    }
}

// Royal Obsidian & Neon Violet Light Palette
val RoyalVioletPrimary = Color(0xFF7C3AED)
val OnRoyalViolet = Color(0xFFFFFFFF)
val RoyalVioletContainer = Color(0xFFEDE9FE)
val OnRoyalVioletContainer = Color(0xFF2E1065)

val CrownGoldSecondary = Color(0xFFD97706)
val OnCrownGold = Color(0xFFFFFFFF)
val CrownGoldContainer = Color(0xFFFEF3C7)
val OnCrownGoldContainer = Color(0xFF451A03)

val NeonMagentaTertiary = Color(0xFFDB2777)
val OnNeonMagenta = Color(0xFFFFFFFF)
val NeonMagentaContainer = Color(0xFFFCE7F3)
val OnNeonMagentaContainer = Color(0xFF500724)

val LightBackground = Color(0xFFFFFFFF)
val OnLightBackground = Color(0xFF111118)
val LightSurface = Color(0xFFF9F8FC)
val LightSurfaceVariant = Color(0xFFEEEAF8)
val OnLightSurfaceVariant = Color(0xFF524E6A)
val LightOutline = Color(0xFFD0CBE3)
val LightOutlineVariant = Color(0xFFE6E2F3)

// Royal Obsidian Dark Palette (Signature Chatgram Theme)
val DarkVioletPrimary = Color(0xFFA855F7)
val DarkOnVioletPrimary = Color(0xFF1E053D)
val DarkVioletContainer = Color(0xFF3B0764)
val DarkOnVioletContainer = Color(0xFFF3E8FF)

val DarkGoldSecondary = Color(0xFFFBBF24)
val DarkOnGoldSecondary = Color(0xFF3E2200)
val DarkGoldContainer = Color(0xFF451A03)
val DarkOnGoldContainer = Color(0xFFFEF3C7)

val DarkMagentaTertiary = Color(0xFFF472B6)
val DarkOnMagentaTertiary = Color(0xFF4D0726)
val DarkMagentaContainer = Color(0xFF831843)
val DarkOnMagentaContainer = Color(0xFFFCE7F3)

val DarkBackground = Color(0xFF05050A)
val OnDarkBackground = Color(0xFFF5F3FF)
val DarkSurface = Color(0xFF0E0E18)
val DarkSurfaceVariant = Color(0xFF1B1A2E)
val OnDarkSurfaceVariant = Color(0xFFA6A0C2)
val DarkOutline = Color(0xFF322F4E)
val DarkOutlineVariant = Color(0xFF1F1D33)

val OnlineGreen = Color(0xFF22C55E)
val ErrorRed = Color(0xFFDC2626)
val DarkErrorRed = Color(0xFFF87171)

// Accent gradients for avatars
val AccentPalette = listOf(
    Color(0xFF9333EA) to Color(0xFFEC4899),
    Color(0xFF7C3AED) to Color(0xFF3B82F6),
    Color(0xFFF59E0B) to Color(0xFFEF4444),
    Color(0xFF0D9488) to Color(0xFF34D399),
    Color(0xFF4F46E5) to Color(0xFF06B6D4),
    Color(0xFFDB2777) to Color(0xFFF97316),
    Color(0xFF6D28D9) to Color(0xFFA855F7),
    Color(0xFF059669) to Color(0xFF0EA5E9),
)
