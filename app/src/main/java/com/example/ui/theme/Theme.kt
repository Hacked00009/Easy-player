package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.ThemeMode

@Immutable
data class GlassPalette(
    val fill: Color,
    val fillStrong: Color,
    val border: Color,
    val hairline: Color,
    val accentRed: Color,
    val accentRedSoft: Color,
    val onGlass: Color,
    val onGlassMuted: Color,
    val isDark: Boolean
)

val LocalGlassPalette = staticCompositionLocalOf {
    GlassPalette(
        fill = GlassDarkFill,
        fillStrong = GlassDarkStrong,
        border = GlassDarkBorder,
        hairline = HairlineDark,
        accentRed = CinemaBlue,
        accentRedSoft = CinemaBlueSoftDark,
        onGlass = PureWhite,
        onGlassMuted = SilverMuted,
        isDark = true
    )
}

private val MonochromeDarkScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    primaryContainer = CharcoalCard,
    onPrimaryContainer = PureWhite,
    secondary = CinemaBlue,
    onSecondary = PureWhite,
    secondaryContainer = CinemaBlueSoftDark,
    onSecondaryContainer = PureWhite,
    tertiary = SilverMuted,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = GraphiteVariant,
    onSurfaceVariant = SilverMuted,
    outline = HairlineDark,
    outlineVariant = Color(0x14FFFFFF)
)

private val MonochromeLightScheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    primaryContainer = CrispCardLight,
    onPrimaryContainer = PureBlack,
    secondary = CinemaBlue,
    onSecondary = PureWhite,
    secondaryContainer = CinemaBlueSoftLight,
    onSecondaryContainer = CinemaBlue,
    tertiary = SlateMuted,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = PureBlack,
    surface = SoftPaperSurface,
    onSurface = PureBlack,
    surfaceVariant = FogVariantLight,
    onSurfaceVariant = SlateMuted,
    outline = HairlineLight,
    outlineVariant = Color(0x12000000)
)

private val EasyPlayerShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EasyPlayerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentOption: com.example.data.AccentColorOption = com.example.data.AccentColorOption.BLUE,
    forceDarkSystemBars: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val resolvedAccent = if (!useDark && accentOption == com.example.data.AccentColorOption.SILVER) {
        PureBlack
    } else {
        Color(accentOption.colorHex)
    }
    val accentSoft = resolvedAccent.copy(alpha = if (useDark) 0.22f else 0.14f)

    val baseScheme = if (useDark) MonochromeDarkScheme else MonochromeLightScheme
    val colorScheme = baseScheme.copy(
        secondary = resolvedAccent,
        secondaryContainer = accentSoft
    )
    val glassPalette = if (useDark) {
        GlassPalette(
            fill = GlassDarkFill,
            fillStrong = GlassDarkStrong,
            border = GlassDarkBorder,
            hairline = HairlineDark,
            accentRed = resolvedAccent,
            accentRedSoft = accentSoft,
            onGlass = PureWhite,
            onGlassMuted = SilverMuted,
            isDark = true
        )
    } else {
        GlassPalette(
            fill = GlassLightFill,
            fillStrong = GlassLightStrong,
            border = GlassLightBorder,
            hairline = HairlineLight,
            accentRed = resolvedAccent,
            accentRedSoft = accentSoft,
            onGlass = PureBlack,
            onGlassMuted = SlateMuted,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val darkBars = useDark || forceDarkSystemBars
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkBars
                controller.isAppearanceLightNavigationBars = !darkBars
            }
        }
    }

    CompositionLocalProvider(LocalGlassPalette provides glassPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EasyPlayerTypography,
            shapes = EasyPlayerShapes,
            content = content
        )
    }
}
