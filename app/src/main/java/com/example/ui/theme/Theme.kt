package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.ThemeMode

@Immutable
data class SignalColors(
    val bullish: Color,
    val bullishBright: Color,
    val bullishContainer: Color,
    val bearish: Color,
    val bearishContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val cyan: Color,
    val cyanContainer: Color,
    val cardBorder: Color,
    val textMuted: Color,
    val isDark: Boolean
)

private val DarkSignalColors = SignalColors(
    bullish = BullishMint,
    bullishBright = BullishMintBright,
    bullishContainer = BullishContainerDark,
    bearish = BearishCoral,
    bearishContainer = BearishContainerDark,
    amber = AmberWarning,
    amberContainer = AmberContainerDark,
    cyan = CyanAccent,
    cyanContainer = CyanContainerDark,
    cardBorder = SlateBorder,
    textMuted = TextMutedDark,
    isDark = true
)

private val LightSignalColors = SignalColors(
    bullish = BullishGreenLight,
    bullishBright = BullishGreenLight,
    bullishContainer = BullishContainerLight,
    bearish = BearishRedLight,
    bearishContainer = BearishContainerLight,
    amber = AmberWarningLight,
    amberContainer = AmberContainerLight,
    cyan = CyanAccentLight,
    cyanContainer = CyanContainerLight,
    cardBorder = LightBorder,
    textMuted = TextMutedLight,
    isDark = false
)

val LocalSignalColors = staticCompositionLocalOf { DarkSignalColors }

private val DarkColorScheme = darkColorScheme(
    primary = BullishMint,
    onPrimary = Color(0xFF041C16),
    primaryContainer = BullishContainerDark,
    onPrimaryContainer = BullishMintBright,
    secondary = CyanAccent,
    onSecondary = Color(0xFF041B29),
    secondaryContainer = CyanContainerDark,
    onSecondaryContainer = CyanAccent,
    tertiary = AmberWarning,
    onTertiary = Color(0xFF281A04),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberWarning,
    error = BearishCoral,
    onError = Color(0xFF2D0712),
    errorContainer = BearishContainerDark,
    onErrorContainer = BearishCoral,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    outline = SlateBorder,
    outlineVariant = SlateBorder.copy(alpha = 0.6f)
)

private val LightColorScheme = lightColorScheme(
    primary = BullishGreenLight,
    onPrimary = Color.White,
    primaryContainer = BullishContainerLight,
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = CyanAccentLight,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = Color(0xFF075985),
    tertiary = AmberWarningLight,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = Color(0xFF78350F),
    error = BearishRedLight,
    onError = Color.White,
    errorContainer = BearishContainerLight,
    onErrorContainer = Color(0xFF881337),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBg,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = LightSurfaceHighest,
    outline = LightBorder,
    outlineVariant = LightBorder.copy(alpha = 0.7f)
)

private val SignalEdgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SignalEdgeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val signalColors = if (useDark) DarkSignalColors else LightSignalColors

    CompositionLocalProvider(LocalSignalColors provides signalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SignalEdgeTypography,
            shapes = SignalEdgeShapes,
            content = content
        )
    }
}

object SignalTheme {
    val colors: SignalColors
        @Composable get() = LocalSignalColors.current
}
