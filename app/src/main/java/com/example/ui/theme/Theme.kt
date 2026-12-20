package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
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

private val LightColorScheme = lightColorScheme(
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

private val ChatgramShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ChatgramTheme(
    darkTheme: Boolean = true, // Signature Royal Obsidian default; supports light toggle too
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ChatgramShapes,
        content = content
    )
}
