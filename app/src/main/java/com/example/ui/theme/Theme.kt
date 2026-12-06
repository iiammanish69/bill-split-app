package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val SplitUpLightColorScheme = lightColorScheme(
    primary = InkBlack,
    onPrimary = PureWhiteSurface,
    primaryContainer = SoftStoneSurface,
    onPrimaryContainer = InkBlack,
    secondary = CharcoalMuted,
    onSecondary = PureWhiteSurface,
    secondaryContainer = SoftStoneSurface,
    onSecondaryContainer = InkBlack,
    tertiary = PositiveLight,
    onTertiary = PureWhiteSurface,
    background = AlabasterBg,
    onBackground = InkBlack,
    surface = PureWhiteSurface,
    onSurface = InkBlack,
    surfaceVariant = SoftStoneSurface,
    onSurfaceVariant = CharcoalMuted,
    outline = HairlineLight,
    outlineVariant = HairlineLight,
    error = NegativeLight,
    onError = PureWhiteSurface,
    errorContainer = NegativeContainerLight,
    onErrorContainer = NegativeLight
)

private val SplitUpDarkColorScheme = darkColorScheme(
    primary = BoneWhite,
    onPrimary = ObsidianBg,
    primaryContainer = ElevatedGraphite,
    onPrimaryContainer = BoneWhite,
    secondary = AshMuted,
    onSecondary = ObsidianBg,
    secondaryContainer = ElevatedGraphite,
    onSecondaryContainer = BoneWhite,
    tertiary = PositiveDark,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = BoneWhite,
    surface = GraphiteSurface,
    onSurface = BoneWhite,
    surfaceVariant = ElevatedGraphite,
    onSurfaceVariant = AshMuted,
    outline = HairlineDark,
    outlineVariant = HairlineDark,
    error = NegativeDark,
    onError = ObsidianBg,
    errorContainer = NegativeContainerDark,
    onErrorContainer = NegativeDark
)

// Crisp, disciplined geometry (no overly bubbly cards)
val SplitUpShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SplitUpTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SplitUpDarkColorScheme else SplitUpLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalSplitUpColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SplitUpTypography,
            shapes = SplitUpShapes,
            content = content
        )
    }
}

object SplitUpColors {
    val current: SplitUpExtendedColors
        @Composable get() = LocalSplitUpColors.current
}
