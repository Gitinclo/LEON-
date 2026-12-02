package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.ThemePreset

private val EmeraldLightColors = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = EmeraldOnPrimaryLight,
    primaryContainer = EmeraldPrimaryContainerLight,
    onPrimaryContainer = EmeraldOnPrimaryContainerLight,
    secondary = EmeraldSecondaryLight,
    onSecondary = EmeraldOnSecondaryLight,
    secondaryContainer = EmeraldSecondaryContainerLight,
    onSecondaryContainer = EmeraldOnSecondaryContainerLight,
    tertiary = EmeraldTertiaryLight,
    onTertiary = EmeraldOnTertiaryLight,
    tertiaryContainer = EmeraldTertiaryContainerLight,
    onTertiaryContainer = EmeraldOnTertiaryContainerLight,
    background = EmeraldBackgroundLight,
    onBackground = EmeraldOnSurfaceLight,
    surface = EmeraldSurfaceLight,
    onSurface = EmeraldOnSurfaceLight,
    surfaceVariant = EmeraldSurfaceVariantLight,
    onSurfaceVariant = EmeraldOnSurfaceVariantLight,
    outline = EmeraldOutlineLight,
    error = StatusErrorLight,
    onError = Color.White,
    errorContainer = StatusErrorContainerLight,
    onErrorContainer = Color(0xFF450A0A)
)

private val EmeraldDarkColors = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldPrimaryContainerDark,
    onPrimaryContainer = EmeraldOnPrimaryContainerDark,
    secondary = EmeraldSecondaryDark,
    onSecondary = EmeraldOnSecondaryDark,
    secondaryContainer = EmeraldSecondaryContainerDark,
    onSecondaryContainer = EmeraldOnSecondaryContainerDark,
    tertiary = EmeraldTertiaryDark,
    onTertiary = EmeraldOnTertiaryDark,
    tertiaryContainer = EmeraldTertiaryContainerDark,
    onTertiaryContainer = EmeraldOnTertiaryContainerDark,
    background = EmeraldBackgroundDark,
    onBackground = EmeraldOnSurfaceDark,
    surface = EmeraldSurfaceDark,
    onSurface = EmeraldOnSurfaceDark,
    surfaceVariant = EmeraldSurfaceVariantDark,
    onSurfaceVariant = EmeraldOnSurfaceVariantDark,
    outline = EmeraldOutlineDark,
    error = StatusErrorDark,
    onError = Color(0xFF450A0A),
    errorContainer = StatusErrorContainerDark,
    onErrorContainer = StatusErrorContainerLight
)

private val MidnightLightColors = EmeraldLightColors.copy(
    primary = NavyPrimaryLight,
    primaryContainer = NavyPrimaryContainerLight,
    onPrimaryContainer = Color(0xFF061E30),
    secondary = NavySecondaryLight,
    secondaryContainer = NavySecondaryContainerLight,
    onSecondaryContainer = Color(0xFF042F2E),
    background = NavyBackgroundLight,
    surfaceVariant = NavySurfaceVariantLight
)

private val MidnightDarkColors = EmeraldDarkColors.copy(
    primary = NavyPrimaryDark,
    onPrimary = Color(0xFF002A28),
    primaryContainer = NavyPrimaryContainerDark,
    onPrimaryContainer = Color(0xFFCCF3EE),
    secondary = NavySecondaryDark,
    secondaryContainer = NavySecondaryContainerDark,
    background = NavyBackgroundDark,
    surface = NavySurfaceDark,
    surfaceVariant = NavySurfaceVariantDark
)

private val CobaltLightColors = EmeraldLightColors.copy(
    primary = CobaltPrimaryLight,
    primaryContainer = CobaltPrimaryContainerLight,
    onPrimaryContainer = Color(0xFF0C1F5C),
    secondary = CobaltSecondaryLight,
    secondaryContainer = CobaltSecondaryContainerLight,
    onSecondaryContainer = Color(0xFF0F172A),
    background = CobaltBackgroundLight,
    surfaceVariant = CobaltSurfaceVariantLight
)

private val CobaltDarkColors = EmeraldDarkColors.copy(
    primary = CobaltPrimaryDark,
    onPrimary = Color(0xFF091B52),
    primaryContainer = CobaltPrimaryContainerDark,
    onPrimaryContainer = Color(0xFFDBE6FE),
    secondary = CobaltSecondaryDark,
    secondaryContainer = CobaltSecondaryContainerDark,
    background = CobaltBackgroundDark,
    surface = CobaltSurfaceDark,
    surfaceVariant = CobaltSurfaceVariantDark
)

val CrestLendShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun colorSchemeFor(preset: ThemePreset, darkTheme: Boolean): ColorScheme = when (preset) {
    ThemePreset.EMERALD_SLATE -> if (darkTheme) EmeraldDarkColors else EmeraldLightColors
    ThemePreset.MIDNIGHT_TEAL -> if (darkTheme) MidnightDarkColors else MidnightLightColors
    ThemePreset.ROYAL_COBALT -> if (darkTheme) CobaltDarkColors else CobaltLightColors
}

@Composable
fun CrestLendTheme(
    themePreset: ThemePreset = ThemePreset.EMERALD_SLATE,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = colorSchemeFor(themePreset, darkTheme),
        typography = CrestLendTypography,
        shapes = CrestLendShapes,
        content = content
    )
}
