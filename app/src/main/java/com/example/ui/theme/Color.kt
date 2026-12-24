package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Light & Dark Theme Color Presets (0..9)
enum class ChatgramThemePreset(
    val index: Int,
    val label: String,
    val swatchLight: Color,
    val swatchDark: Color,
    val accentLight: Color,
    val accentDark: Color
) {
    ROYAL_VIOLET(0, "Royal Violet", Color(0xFF7C3AED), Color(0xFFA855F7), Color(0xFFDB2777), Color(0xFFF472B6)),
    MONOCHROME(1, "Black & White", Color(0xFF111111), Color(0xFFFFFFFF), Color(0xFF52525B), Color(0xFFA1A1AA)),
    OCEAN_BLUE(2, "Ocean Blue", Color(0xFF2563EB), Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF818CF8)),
    EMERALD_JADE(3, "Emerald", Color(0xFF059669), Color(0xFF34D399), Color(0xFF0D9488), Color(0xFF2DD4BF)),
    CRIMSON_ROSE(4, "Rose Velvet", Color(0xFFE11D48), Color(0xFFFB7185), Color(0xFFDB2777), Color(0xFFF472B6)),
    AMBER_GOLD(5, "Crown Gold", Color(0xFFD97706), Color(0xFFFBBF24), Color(0xFFEA580C), Color(0xFFFB923C)),
    SUNSET_CORAL(6, "Sunset Coral", Color(0xFFEA580C), Color(0xFFFB923C), Color(0xFFE11D48), Color(0xFFFDA4AF)),
    CYBER_MINT(7, "Cyber Mint", Color(0xFF0891B2), Color(0xFF22D3EE), Color(0xFF10B981), Color(0xFF6EE7B7)),
    MIDNIGHT_INDIGO(8, "Midnight Indigo", Color(0xFF4338CA), Color(0xFF818CF8), Color(0xFF7C3AED), Color(0xFFC084FC)),
    CRIMSON_NEON(9, "Crimson Neon", Color(0xFFDC2626), Color(0xFFF87171), Color(0xFFC026D3), Color(0xFFE879F9));

    companion object {
        fun fromIndex(index: Int): ChatgramThemePreset =
            entries.firstOrNull { it.index == index } ?: ROYAL_VIOLET
    }
}

enum class ChatgramSurfaceStyle(
    val index: Int,
    val label: String,
    val subtitle: String
) {
    NEON_GLASS(0, "Neon Glass", "Translucent glass & neon borders"),
    SOFT_MATTE(1, "Soft Matte", "Smooth tonal cards & calm glow"),
    MINIMAL_CLEAN(2, "Minimal", "Crisp flat surfaces & thin lines"),
    VIBRANT_AURORA(3, "Vibrant", "Rich dual-glow & vivid cards");

    companion object {
        fun fromIndex(index: Int): ChatgramSurfaceStyle =
            entries.firstOrNull { it.index == index } ?: NEON_GLASS
    }
}

enum class ChatBubbleStyle(
    val index: Int,
    val label: String
) {
    CLASSIC_TAIL(0, "Classic"),
    SOFT_PILL(1, "Soft Pill"),
    CRISP_MODERN(2, "Crisp"),
    GLASS_OUTLINE(3, "Glass");

    companion object {
        fun fromIndex(index: Int): ChatBubbleStyle =
            entries.firstOrNull { it.index == index } ?: CLASSIC_TAIL
    }
}

fun adaptiveReadTickColor(
    bubbleColor: Color,
    onBubbleColor: Color,
    isGlassOutline: Boolean = false
): Color {
    if (isGlassOutline) {
        return if (bubbleColor.luminance() > 0.55f) Color(0xFF0284C7) else Color(0xFF38BDF8)
    }
    val lum = bubbleColor.luminance()
    val isCyanLike = bubbleColor.blue > 0.65f && bubbleColor.green > 0.55f && bubbleColor.red < 0.45f
    if (isCyanLike) {
        return if (lum > 0.35f) Color(0xFF082F49) else Color(0xFFFEF08A)
    }
    if (lum > 0.45f) {
        return Color(0xFF0284C7)
    }
    val isBlueish = bubbleColor.blue > 0.6f && bubbleColor.red < 0.35f
    return if (isBlueish) Color(0xFFBAE6FD) else Color(0xFF38BDF8)
}

fun adaptiveListReadTickColor(isDarkTheme: Boolean): Color =
    if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0284C7)

fun blendTowardsBase(accent: Color, base: Color = Color(0xFF07070F), accentRatio: Float = 0.14f): Color {
    val t = accentRatio.coerceIn(0f, 1f)
    return Color(
        red = base.red * (1f - t) + accent.red * t,
        green = base.green * (1f - t) + accent.green * t,
        blue = base.blue * (1f - t) + accent.blue * t,
        alpha = 1f
    )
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

// Royal Obsidian Dark Palette (Signature Chato Theme)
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
val OnErrorLight = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFEE2E2)
val OnLightErrorContainer = Color(0xFF7F1D1D)

val DarkErrorRed = Color(0xFFF87171)
val OnErrorDark = Color(0xFF450A0A)
val DarkErrorContainer = Color(0xFF7F1D1D)
val OnDarkErrorContainer = Color(0xFFFEE2E2)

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
