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

@Immutable
data class SemanticColors(
    val strength: Color,
    val strengthContainer: Color,
    val onStrengthContainer: Color,
    val partial: Color,
    val partialContainer: Color,
    val onPartialContainer: Color,
    val weakness: Color,
    val weaknessContainer: Color,
    val onWeaknessContainer: Color
)

private val LightSemanticColors = SemanticColors(
    strength = StrengthGreen,
    strengthContainer = StrengthGreenContainer,
    onStrengthContainer = OnStrengthGreenContainer,
    partial = PartialAmber,
    partialContainer = PartialAmberContainer,
    onPartialContainer = OnPartialAmberContainer,
    weakness = WeaknessRed,
    weaknessContainer = WeaknessRedContainer,
    onWeaknessContainer = OnWeaknessRedContainer
)

private val DarkSemanticColors = SemanticColors(
    strength = DarkStrengthGreen,
    strengthContainer = DarkStrengthGreenContainer,
    onStrengthContainer = DarkInkText,
    partial = DarkPartialAmber,
    partialContainer = DarkPartialAmberContainer,
    onPartialContainer = DarkInkText,
    weakness = DarkWeaknessRed,
    weaknessContainer = DarkWeaknessRedContainer,
    onWeaknessContainer = DarkInkText
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = SoftTealContainer,
    onPrimaryContainer = OnSoftTealContainer,
    secondary = BurnishedGold,
    onSecondary = Color.White,
    secondaryContainer = SoftGoldContainer,
    onSecondaryContainer = OnSoftGoldContainer,
    tertiary = WarmOlive,
    onTertiary = Color.White,
    tertiaryContainer = SoftOliveContainer,
    onTertiaryContainer = OnSoftOliveContainer,
    background = ParchmentBg,
    onBackground = InkText,
    surface = ParchmentSurface,
    onSurface = InkText,
    surfaceVariant = ParchmentVariant,
    onSurfaceVariant = MutedInkText,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = ParchmentSurface,
    surfaceContainer = ParchmentVariant,
    surfaceContainerHigh = ParchmentHigh,
    surfaceContainerHighest = ParchmentHighest,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = WeaknessRed,
    onError = Color.White,
    errorContainer = WeaknessRedContainer,
    onErrorContainer = OnWeaknessRedContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkStrengthGreen,
    onTertiary = DarkOnPrimary,
    tertiaryContainer = DarkStrengthGreenContainer,
    onTertiaryContainer = DarkInkText,
    background = DarkBg,
    onBackground = DarkInkText,
    surface = DarkSurface,
    onSurface = DarkInkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedInkText,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkWeaknessRed,
    onError = DarkOnPrimary,
    errorContainer = DarkWeaknessRedContainer,
    onErrorContainer = DarkInkText
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun IkhtibarakTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
