package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun darkSchemeForPreset(preset: ChatgramThemePreset): ColorScheme = when (preset) {
    ChatgramThemePreset.ROYAL_VIOLET -> darkColorScheme(
        primary = DarkVioletPrimary,
        onPrimary = DarkOnVioletPrimary,
        primaryContainer = DarkVioletContainer,
        onPrimaryContainer = DarkOnVioletContainer,
        secondary = DarkGoldSecondary,
        onSecondary = DarkOnGoldSecondary,
        secondaryContainer = DarkGoldContainer,
        onSecondaryContainer = DarkOnGoldContainer,
        tertiary = DarkMagentaTertiary,
        onTertiary = DarkOnMagentaTertiary,
        tertiaryContainer = DarkMagentaContainer,
        onTertiaryContainer = DarkOnMagentaContainer,
        background = DarkBackground,
        onBackground = OnDarkBackground,
        surface = DarkSurface,
        onSurface = OnDarkBackground,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = OnDarkSurfaceVariant,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        error = DarkErrorRed
    )
    ChatgramThemePreset.MONOCHROME -> darkColorScheme(
        primary = Color(0xFFFFFFFF),
        onPrimary = Color(0xFF000000),
        primaryContainer = Color(0xFF262626),
        onPrimaryContainer = Color(0xFFFFFFFF),
        secondary = Color(0xFFD4D4D8),
        onSecondary = Color(0xFF09090B),
        secondaryContainer = Color(0xFF27272A),
        onSecondaryContainer = Color(0xFFF4F4F5),
        tertiary = Color(0xFFA1A1AA),
        onTertiary = Color(0xFF09090B),
        background = Color(0xFF000000),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF0D0D10),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF1C1C22),
        onSurfaceVariant = Color(0xFFA1A1AA),
        outline = Color(0xFF3F3F46),
        outlineVariant = Color(0xFF27272A),
        error = DarkErrorRed
    )
    ChatgramThemePreset.OCEAN_BLUE -> darkColorScheme(
        primary = Color(0xFF38BDF8),
        onPrimary = Color(0xFF082F49),
        primaryContainer = Color(0xFF0C4A6E),
        onPrimaryContainer = Color(0xFFE0F2FE),
        secondary = Color(0xFF818CF8),
        onSecondary = Color(0xFF1E1B4B),
        secondaryContainer = Color(0xFF312E81),
        onSecondaryContainer = Color(0xFFE0E7FF),
        background = Color(0xFF040914),
        onBackground = Color(0xFFF0F9FF),
        surface = Color(0xFF0B1324),
        onSurface = Color(0xFFF0F9FF),
        surfaceVariant = Color(0xFF15213A),
        onSurfaceVariant = Color(0xFF94A3B8),
        outline = Color(0xFF293B5F),
        outlineVariant = Color(0xFF1B2944),
        error = DarkErrorRed
    )
    ChatgramThemePreset.EMERALD_JADE -> darkColorScheme(
        primary = Color(0xFF34D399),
        onPrimary = Color(0xFF022C22),
        primaryContainer = Color(0xFF065F46),
        onPrimaryContainer = Color(0xFFD1FAE5),
        secondary = Color(0xFF2DD4BF),
        onSecondary = Color(0xFF042F2E),
        secondaryContainer = Color(0xFF115E59),
        onSecondaryContainer = Color(0xFFCCFBF1),
        background = Color(0xFF030D09),
        onBackground = Color(0xFFECFDF5),
        surface = Color(0xFF091913),
        onSurface = Color(0xFFECFDF5),
        surfaceVariant = Color(0xFF122820),
        onSurfaceVariant = Color(0xFF86EFAC),
        outline = Color(0xFF1F4537),
        outlineVariant = Color(0xFF142E24),
        error = DarkErrorRed
    )
    ChatgramThemePreset.CRIMSON_ROSE -> darkColorScheme(
        primary = Color(0xFFFB7185),
        onPrimary = Color(0xFF4C0519),
        primaryContainer = Color(0xFF881337),
        onPrimaryContainer = Color(0xFFFFE4E6),
        secondary = Color(0xFFF472B6),
        onSecondary = Color(0xFF500724),
        secondaryContainer = Color(0xFF831843),
        onSecondaryContainer = Color(0xFFFCE7F3),
        background = Color(0xFF0D0408),
        onBackground = Color(0xFFFFF1F2),
        surface = Color(0xFF170A10),
        onSurface = Color(0xFFFFF1F2),
        surfaceVariant = Color(0xFF28121B),
        onSurfaceVariant = Color(0xFFFDA4AF),
        outline = Color(0xFF4C1D2E),
        outlineVariant = Color(0xFF31121E),
        error = DarkErrorRed
    )
    ChatgramThemePreset.AMBER_GOLD -> darkColorScheme(
        primary = Color(0xFFFBBF24),
        onPrimary = Color(0xFF451A03),
        primaryContainer = Color(0xFF78350F),
        onPrimaryContainer = Color(0xFFFEF3C7),
        secondary = Color(0xFFFB923C),
        onSecondary = Color(0xFF431407),
        secondaryContainer = Color(0xFF7C2D12),
        onSecondaryContainer = Color(0xFFFFEDD5),
        background = Color(0xFF0B0803),
        onBackground = Color(0xFFFFFBEB),
        surface = Color(0xFF161108),
        onSurface = Color(0xFFFFFBEB),
        surfaceVariant = Color(0xFF261D0E),
        onSurfaceVariant = Color(0xFFFCD34D),
        outline = Color(0xFF4B3718),
        outlineVariant = Color(0xFF30230E),
        error = DarkErrorRed
    )
}

private fun lightSchemeForPreset(preset: ChatgramThemePreset): ColorScheme = when (preset) {
    ChatgramThemePreset.ROYAL_VIOLET -> lightColorScheme(
        primary = RoyalVioletPrimary,
        onPrimary = OnRoyalViolet,
        primaryContainer = RoyalVioletContainer,
        onPrimaryContainer = OnRoyalVioletContainer,
        secondary = CrownGoldSecondary,
        onSecondary = OnCrownGold,
        secondaryContainer = CrownGoldContainer,
        onSecondaryContainer = OnCrownGoldContainer,
        tertiary = NeonMagentaTertiary,
        onTertiary = OnNeonMagenta,
        tertiaryContainer = NeonMagentaContainer,
        onTertiaryContainer = OnNeonMagentaContainer,
        background = LightBackground,
        onBackground = OnLightBackground,
        surface = LightSurface,
        onSurface = OnLightBackground,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = OnLightSurfaceVariant,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        error = ErrorRed
    )
    ChatgramThemePreset.MONOCHROME -> lightColorScheme(
        primary = Color(0xFF111111),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE4E4E7),
        onPrimaryContainer = Color(0xFF09090B),
        secondary = Color(0xFF3F3F46),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF4F4F5),
        onSecondaryContainer = Color(0xFF18181B),
        tertiary = Color(0xFF52525B),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF09090B),
        surface = Color(0xFFFAFAFA),
        onSurface = Color(0xFF09090B),
        surfaceVariant = Color(0xFFF1F1F4),
        onSurfaceVariant = Color(0xFF52525B),
        outline = Color(0xFFD4D4D8),
        outlineVariant = Color(0xFFE4E4E7),
        error = ErrorRed
    )
    ChatgramThemePreset.OCEAN_BLUE -> lightColorScheme(
        primary = Color(0xFF2563EB),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDBEAFE),
        onPrimaryContainer = Color(0xFF1E3A8A),
        secondary = Color(0xFF0284C7),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0F2FE),
        onSecondaryContainer = Color(0xFF0C4A6E),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFF8FAFC),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFEFF6FF),
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFFCBD5E1),
        outlineVariant = Color(0xFFE2E8F0),
        error = ErrorRed
    )
    ChatgramThemePreset.EMERALD_JADE -> lightColorScheme(
        primary = Color(0xFF059669),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD1FAE5),
        onPrimaryContainer = Color(0xFF064E3B),
        secondary = Color(0xFF0D9488),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFCCFBF1),
        onSecondaryContainer = Color(0xFF134E4A),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF06281E),
        surface = Color(0xFFF7FDFB),
        onSurface = Color(0xFF06281E),
        surfaceVariant = Color(0xFFECFDF5),
        onSurfaceVariant = Color(0xFF3F6255),
        outline = Color(0xFFA7F3D0),
        outlineVariant = Color(0xFFD1FAE5),
        error = ErrorRed
    )
    ChatgramThemePreset.CRIMSON_ROSE -> lightColorScheme(
        primary = Color(0xFFE11D48),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE4E6),
        onPrimaryContainer = Color(0xFF881337),
        secondary = Color(0xFFDB2777),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFCE7F3),
        onSecondaryContainer = Color(0xFF831843),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF1F0910),
        surface = Color(0xFFFFFAFB),
        onSurface = Color(0xFF1F0910),
        surfaceVariant = Color(0xFFFFF1F2),
        onSurfaceVariant = Color(0xFF6E3B4A),
        outline = Color(0xFFFECDD3),
        outlineVariant = Color(0xFFFFE4E6),
        error = ErrorRed
    )
    ChatgramThemePreset.AMBER_GOLD -> lightColorScheme(
        primary = Color(0xFFD97706),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFEF3C7),
        onPrimaryContainer = Color(0xFF78350F),
        secondary = Color(0xFFEA580C),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFEDD5),
        onSecondaryContainer = Color(0xFF7C2D12),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF1F1405),
        surface = Color(0xFFFFFDF7),
        onSurface = Color(0xFF1F1405),
        surfaceVariant = Color(0xFFFEF9E7),
        onSurfaceVariant = Color(0xFF6B532C),
        outline = Color(0xFFFDE68A),
        outlineVariant = Color(0xFFFEF3C7),
        error = ErrorRed
    )
}

private val ChatgramShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ChatgramTheme(
    darkTheme: Boolean = true,
    themeColorIndex: Int = 0,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val preset = ChatgramThemePreset.fromIndex(themeColorIndex)
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkSchemeForPreset(preset)
        else -> lightSchemeForPreset(preset)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ChatgramShapes,
        content = content
    )
}
