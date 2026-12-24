package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class ChatoAppearanceState(
    val darkTheme: Boolean = true,
    val themeColorIndex: Int = 0,
    val surfaceStyle: ChatgramSurfaceStyle = ChatgramSurfaceStyle.NEON_GLASS,
    val bubbleStyle: ChatBubbleStyle = ChatBubbleStyle.CLASSIC_TAIL,
    val dynamicColor: Boolean = false
)

val LocalChatoAppearance = compositionLocalOf { ChatoAppearanceState() }

object ChatoThemePrefs {
    private const val PREF_NAME = "chato_theme_prefs"
    private const val KEY_DARK_MODE = "dark_mode"
    private const val KEY_COLOR_INDEX = "color_index"
    private const val KEY_SURFACE_STYLE = "surface_style"
    private const val KEY_BUBBLE_STYLE = "bubble_style"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"

    fun load(context: Context): ChatoAppearanceState {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return ChatoAppearanceState(
            darkTheme = prefs.getBoolean(KEY_DARK_MODE, true),
            themeColorIndex = prefs.getInt(KEY_COLOR_INDEX, 0).coerceIn(0, 9),
            surfaceStyle = ChatgramSurfaceStyle.fromIndex(prefs.getInt(KEY_SURFACE_STYLE, 0)),
            bubbleStyle = ChatBubbleStyle.fromIndex(prefs.getInt(KEY_BUBBLE_STYLE, 0)),
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false)
        )
    }

    fun saveDisplay(context: Context, darkTheme: Boolean, colorIndex: Int) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DARK_MODE, darkTheme)
            .putInt(KEY_COLOR_INDEX, colorIndex.coerceIn(0, 9))
            .apply()
    }

    fun saveSurfaceStyle(context: Context, style: ChatgramSurfaceStyle) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SURFACE_STYLE, style.index)
            .apply()
    }

    fun saveBubbleStyle(context: Context, style: ChatBubbleStyle) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BUBBLE_STYLE, style.index)
            .apply()
    }

    fun saveDynamicColor(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DYNAMIC_COLOR, enabled)
            .apply()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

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
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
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
        tertiaryContainer = Color(0xFF27272A),
        onTertiaryContainer = Color(0xFFE4E4E7),
        background = Color(0xFF000000),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF0D0D10),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF1C1C22),
        onSurfaceVariant = Color(0xFFA1A1AA),
        outline = Color(0xFF3F3F46),
        outlineVariant = Color(0xFF27272A),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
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
        tertiary = Color(0xFF22D3EE),
        onTertiary = Color(0xFF083344),
        tertiaryContainer = Color(0xFF164E63),
        onTertiaryContainer = Color(0xFFCFFAFE),
        background = Color(0xFF040914),
        onBackground = Color(0xFFF0F9FF),
        surface = Color(0xFF0B1324),
        onSurface = Color(0xFFF0F9FF),
        surfaceVariant = Color(0xFF15213A),
        onSurfaceVariant = Color(0xFF94A3B8),
        outline = Color(0xFF293B5F),
        outlineVariant = Color(0xFF1B2944),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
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
        tertiary = Color(0xFF4ADE80),
        onTertiary = Color(0xFF052E16),
        tertiaryContainer = Color(0xFF14532D),
        onTertiaryContainer = Color(0xFFDCFCE7),
        background = Color(0xFF030D09),
        onBackground = Color(0xFFECFDF5),
        surface = Color(0xFF091913),
        onSurface = Color(0xFFECFDF5),
        surfaceVariant = Color(0xFF122820),
        onSurfaceVariant = Color(0xFF86EFAC),
        outline = Color(0xFF1F4537),
        outlineVariant = Color(0xFF142E24),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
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
        tertiary = Color(0xFFFDA4AF),
        onTertiary = Color(0xFF4C0519),
        tertiaryContainer = Color(0xFF9F1239),
        onTertiaryContainer = Color(0xFFFFE4E6),
        background = Color(0xFF0D0408),
        onBackground = Color(0xFFFFF1F2),
        surface = Color(0xFF170A10),
        onSurface = Color(0xFFFFF1F2),
        surfaceVariant = Color(0xFF28121B),
        onSurfaceVariant = Color(0xFFFDA4AF),
        outline = Color(0xFF4C1D2E),
        outlineVariant = Color(0xFF31121E),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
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
        tertiary = Color(0xFFFDE047),
        onTertiary = Color(0xFF422006),
        tertiaryContainer = Color(0xFF713F12),
        onTertiaryContainer = Color(0xFFFEF9C3),
        background = Color(0xFF0B0803),
        onBackground = Color(0xFFFFFBEB),
        surface = Color(0xFF161108),
        onSurface = Color(0xFFFFFBEB),
        surfaceVariant = Color(0xFF261D0E),
        onSurfaceVariant = Color(0xFFFCD34D),
        outline = Color(0xFF4B3718),
        outlineVariant = Color(0xFF30230E),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
    )
    ChatgramThemePreset.SUNSET_CORAL -> darkColorScheme(
        primary = Color(0xFFFB923C),
        onPrimary = Color(0xFF431407),
        primaryContainer = Color(0xFF7C2D12),
        onPrimaryContainer = Color(0xFFFFEDD5),
        secondary = Color(0xFFFB7185),
        onSecondary = Color(0xFF4C0519),
        secondaryContainer = Color(0xFF881337),
        onSecondaryContainer = Color(0xFFFFE4E6),
        tertiary = Color(0xFFFBBF24),
        onTertiary = Color(0xFF451A03),
        tertiaryContainer = Color(0xFF78350F),
        onTertiaryContainer = Color(0xFFFEF3C7),
        background = Color(0xFF110704),
        onBackground = Color(0xFFFFF7ED),
        surface = Color(0xFF1C0E09),
        onSurface = Color(0xFFFFF7ED),
        surfaceVariant = Color(0xFF2D1710),
        onSurfaceVariant = Color(0xFFFDBA74),
        outline = Color(0xFF572B1C),
        outlineVariant = Color(0xFF3A1C12),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
    )
    ChatgramThemePreset.CYBER_MINT -> darkColorScheme(
        primary = Color(0xFF22D3EE),
        onPrimary = Color(0xFF083344),
        primaryContainer = Color(0xFF155E75),
        onPrimaryContainer = Color(0xFFCFFAFE),
        secondary = Color(0xFF34D399),
        onSecondary = Color(0xFF022C22),
        secondaryContainer = Color(0xFF065F46),
        onSecondaryContainer = Color(0xFFD1FAE5),
        tertiary = Color(0xFF67E8F9),
        onTertiary = Color(0xFF083344),
        tertiaryContainer = Color(0xFF164E63),
        onTertiaryContainer = Color(0xFFCFFAFE),
        background = Color(0xFF030C0F),
        onBackground = Color(0xFFECFEFF),
        surface = Color(0xFF08171C),
        onSurface = Color(0xFFECFEFF),
        surfaceVariant = Color(0xFF11262E),
        onSurfaceVariant = Color(0xFFA5F3FC),
        outline = Color(0xFF1F4452),
        outlineVariant = Color(0xFF132D36),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
    )
    ChatgramThemePreset.MIDNIGHT_INDIGO -> darkColorScheme(
        primary = Color(0xFF818CF8),
        onPrimary = Color(0xFF1E1B4B),
        primaryContainer = Color(0xFF3730A3),
        onPrimaryContainer = Color(0xFFE0E7FF),
        secondary = Color(0xFFC084FC),
        onSecondary = Color(0xFF3B0764),
        secondaryContainer = Color(0xFF581C87),
        onSecondaryContainer = Color(0xFFF3E8FF),
        tertiary = Color(0xFF60A5FA),
        onTertiary = Color(0xFF172554),
        tertiaryContainer = Color(0xFF1E3A8A),
        onTertiaryContainer = Color(0xFFDBEAFE),
        background = Color(0xFF040510),
        onBackground = Color(0xFFEEF2FF),
        surface = Color(0xFF0B0D21),
        onSurface = Color(0xFFEEF2FF),
        surfaceVariant = Color(0xFF161938),
        onSurfaceVariant = Color(0xFFA5B4FC),
        outline = Color(0xFF2D3166),
        outlineVariant = Color(0xFF1D2047),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
    )
    ChatgramThemePreset.CRIMSON_NEON -> darkColorScheme(
        primary = Color(0xFFF87171),
        onPrimary = Color(0xFF450A0A),
        primaryContainer = Color(0xFF991B1B),
        onPrimaryContainer = Color(0xFFFEE2E2),
        secondary = Color(0xFFE879F9),
        onSecondary = Color(0xFF4A044E),
        secondaryContainer = Color(0xFF701A75),
        onSecondaryContainer = Color(0xFFFAE8FF),
        tertiary = Color(0xFFFB7185),
        onTertiary = Color(0xFF4C0519),
        tertiaryContainer = Color(0xFF881337),
        onTertiaryContainer = Color(0xFFFFE4E6),
        background = Color(0xFF0D0406),
        onBackground = Color(0xFFFEF2F2),
        surface = Color(0xFF18090C),
        onSurface = Color(0xFFFEF2F2),
        surfaceVariant = Color(0xFF2A1116),
        onSurfaceVariant = Color(0xFFFCA5A5),
        outline = Color(0xFF521E28),
        outlineVariant = Color(0xFF35131A),
        error = DarkErrorRed,
        onError = OnErrorDark,
        errorContainer = DarkErrorContainer,
        onErrorContainer = OnDarkErrorContainer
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
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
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
        tertiaryContainer = Color(0xFFE4E4E7),
        onTertiaryContainer = Color(0xFF18181B),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF09090B),
        surface = Color(0xFFFAFAFA),
        onSurface = Color(0xFF09090B),
        surfaceVariant = Color(0xFFF1F1F4),
        onSurfaceVariant = Color(0xFF52525B),
        outline = Color(0xFFD4D4D8),
        outlineVariant = Color(0xFFE4E4E7),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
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
        tertiary = Color(0xFF4F46E5),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE0E7FF),
        onTertiaryContainer = Color(0xFF312E81),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFF8FAFC),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFEFF6FF),
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFFCBD5E1),
        outlineVariant = Color(0xFFE2E8F0),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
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
        tertiary = Color(0xFF16A34A),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFDCFCE7),
        onTertiaryContainer = Color(0xFF14532D),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF06281E),
        surface = Color(0xFFF7FDFB),
        onSurface = Color(0xFF06281E),
        surfaceVariant = Color(0xFFECFDF5),
        onSurfaceVariant = Color(0xFF3F6255),
        outline = Color(0xFFA7F3D0),
        outlineVariant = Color(0xFFD1FAE5),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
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
        tertiary = Color(0xFFBE185D),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFBCFE8),
        onTertiaryContainer = Color(0xFF500724),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF1F0910),
        surface = Color(0xFFFFFAFB),
        onSurface = Color(0xFF1F0910),
        surfaceVariant = Color(0xFFFFF1F2),
        onSurfaceVariant = Color(0xFF6E3B4A),
        outline = Color(0xFFFECDD3),
        outlineVariant = Color(0xFFFFE4E6),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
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
        tertiary = Color(0xFFCA8A04),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFEF9C3),
        onTertiaryContainer = Color(0xFF713F12),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF1F1405),
        surface = Color(0xFFFFFDF7),
        onSurface = Color(0xFF1F1405),
        surfaceVariant = Color(0xFFFEF9E7),
        onSurfaceVariant = Color(0xFF6B532C),
        outline = Color(0xFFFDE68A),
        outlineVariant = Color(0xFFFEF3C7),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
    )
    ChatgramThemePreset.SUNSET_CORAL -> lightColorScheme(
        primary = Color(0xFFEA580C),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFEDD5),
        onPrimaryContainer = Color(0xFF7C2D12),
        secondary = Color(0xFFE11D48),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFE4E6),
        onSecondaryContainer = Color(0xFF881337),
        tertiary = Color(0xFFD97706),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFEF3C7),
        onTertiaryContainer = Color(0xFF78350F),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF230F07),
        surface = Color(0xFFFFFAF7),
        onSurface = Color(0xFF230F07),
        surfaceVariant = Color(0xFFFFF2EB),
        onSurfaceVariant = Color(0xFF734836),
        outline = Color(0xFFFED7AA),
        outlineVariant = Color(0xFFFFEDD5),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
    )
    ChatgramThemePreset.CYBER_MINT -> lightColorScheme(
        primary = Color(0xFF0891B2),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFCFFAFE),
        onPrimaryContainer = Color(0xFF164E63),
        secondary = Color(0xFF059669),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD1FAE5),
        onSecondaryContainer = Color(0xFF064E3B),
        tertiary = Color(0xFF0284C7),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE0F2FE),
        onTertiaryContainer = Color(0xFF0C4A6E),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF082026),
        surface = Color(0xFFF6FEFF),
        onSurface = Color(0xFF082026),
        surfaceVariant = Color(0xFFECFEFF),
        onSurfaceVariant = Color(0xFF3E636E),
        outline = Color(0xFFA5F3FC),
        outlineVariant = Color(0xFFCFFAFE),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
    )
    ChatgramThemePreset.MIDNIGHT_INDIGO -> lightColorScheme(
        primary = Color(0xFF4338CA),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0E7FF),
        onPrimaryContainer = Color(0xFF312E81),
        secondary = Color(0xFF7C3AED),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFEDE9FE),
        onSecondaryContainer = Color(0xFF4C1D95),
        tertiary = Color(0xFF2563EB),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFDBEAFE),
        onTertiaryContainer = Color(0xFF1E3A8A),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF11122B),
        surface = Color(0xFFF8F9FE),
        onSurface = Color(0xFF11122B),
        surfaceVariant = Color(0xFFEEF2FF),
        onSurfaceVariant = Color(0xFF474C75),
        outline = Color(0xFFC7D2FE),
        outlineVariant = Color(0xFFE0E7FF),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
    )
    ChatgramThemePreset.CRIMSON_NEON -> lightColorScheme(
        primary = Color(0xFFDC2626),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFEE2E2),
        onPrimaryContainer = Color(0xFF7F1D1D),
        secondary = Color(0xFFC026D3),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFAE8FF),
        onSecondaryContainer = Color(0xFF701A75),
        tertiary = Color(0xFFE11D48),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFE4E6),
        onTertiaryContainer = Color(0xFF881337),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF21090B),
        surface = Color(0xFFFFFAFA),
        onSurface = Color(0xFF21090B),
        surfaceVariant = Color(0xFFFEF2F2),
        onSurfaceVariant = Color(0xFF734245),
        outline = Color(0xFFFECACA),
        outlineVariant = Color(0xFFFEE2E2),
        error = ErrorRed,
        onError = OnErrorLight,
        errorContainer = LightErrorContainer,
        onErrorContainer = OnLightErrorContainer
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
    surfaceStyle: ChatgramSurfaceStyle = ChatgramSurfaceStyle.NEON_GLASS,
    bubbleStyle: ChatBubbleStyle = ChatBubbleStyle.CLASSIC_TAIL,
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

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val appearanceState = ChatoAppearanceState(
        darkTheme = darkTheme,
        themeColorIndex = themeColorIndex.coerceIn(0, 9),
        surfaceStyle = surfaceStyle,
        bubbleStyle = bubbleStyle,
        dynamicColor = dynamicColor
    )

    CompositionLocalProvider(LocalChatoAppearance provides appearanceState) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ChatgramShapes,
            content = content
        )
    }
}
