package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// --- Pure Minimalist Fintech Palette (Apple / Nike / Linear inspired) ---
// Independently designed light and dark surfaces (never naive inversion)

// Light Surfaces
val AlabasterBg = Color(0xFFF7F6F3)
val PureWhiteSurface = Color(0xFFFFFFFF)
val SoftStoneSurface = Color(0xFFF0EFEA)
val HairlineLight = Color(0xFFE4E3DE)
val InkBlack = Color(0xFF0A0A0B)
val CharcoalMuted = Color(0xFF5A5A60)
val SlateSubtle = Color(0xFF8C8C94)

// Dark Surfaces (True Obsidian & Layered Graphite)
val ObsidianBg = Color(0xFF070708)
val GraphiteSurface = Color(0xFF111114)
val ElevatedGraphite = Color(0xFF1A1A1F)
val HairlineDark = Color(0xFF27272D)
val BoneWhite = Color(0xFFF6F6F4)
val AshMuted = Color(0xFFA1A1AA)
val ZincSubtle = Color(0xFF71717A)

// Restrained Semantic Financial Accents (Always paired with +/- & icons)
val PositiveLight = Color(0xFF0E7C57)
val PositiveContainerLight = Color(0xFFE7F5EF)
val PositiveDark = Color(0xFF34C78F)
val PositiveContainerDark = Color(0xFF0D281E)

val NegativeLight = Color(0xFFC42B2B)
val NegativeContainerLight = Color(0xFFFCEDED)
val NegativeDark = Color(0xFFF06464)
val NegativeContainerDark = Color(0xFF2B1214)

val WarningLight = Color(0xFFB45309)
val WarningContainerLight = Color(0xFFFEF3C7)
val WarningDark = Color(0xFFF59E0B)
val WarningContainerDark = Color(0xFF2C1E09)

@Immutable
data class SplitUpExtendedColors(
    val positive: Color,
    val positiveContainer: Color,
    val negative: Color,
    val negativeContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val hairline: Color,
    val subtleText: Color,
    val cardElevated: Color
)

val LightExtendedColors = SplitUpExtendedColors(
    positive = PositiveLight,
    positiveContainer = PositiveContainerLight,
    negative = NegativeLight,
    negativeContainer = NegativeContainerLight,
    warning = WarningLight,
    warningContainer = WarningContainerLight,
    hairline = HairlineLight,
    subtleText = SlateSubtle,
    cardElevated = PureWhiteSurface
)

val DarkExtendedColors = SplitUpExtendedColors(
    positive = PositiveDark,
    positiveContainer = PositiveContainerDark,
    negative = NegativeDark,
    negativeContainer = NegativeContainerDark,
    warning = WarningDark,
    warningContainer = WarningContainerDark,
    hairline = HairlineDark,
    subtleText = ZincSubtle,
    cardElevated = ElevatedGraphite
)

val LocalSplitUpColors = staticCompositionLocalOf { LightExtendedColors }
