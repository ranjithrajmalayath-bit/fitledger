package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FitLedgerLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldDarkContainer,
    secondary = SlateNavy,
    onSecondary = Color.White,
    secondaryContainer = SurfaceMutedLight,
    onSecondaryContainer = SlateInk,
    tertiary = AmberWarning,
    onTertiary = Color.White,
    tertiaryContainer = AmberSoft,
    onTertiaryContainer = AmberDarkContainer,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonDarkContainer,
    background = CanvasLight,
    onBackground = SlateInk,
    surface = SurfaceWhite,
    onSurface = SlateInk,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = SlateMuted,
    outline = OutlineLight,
    outlineVariant = SurfaceMutedLight
)

private val FitLedgerDarkColorScheme = darkColorScheme(
    primary = EmeraldVibrant,
    onPrimary = SlateInk,
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = EmeraldSoft,
    secondary = Color(0xFFCBD5E1),
    onSecondary = SlateInk,
    secondaryContainer = SurfaceElevatedDark,
    onSecondaryContainer = Color(0xFFF1F5F9),
    tertiary = Color(0xFFFBBF24),
    onTertiary = SlateInk,
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = AmberSoft,
    error = Color(0xFFF87171),
    onError = SlateInk,
    errorContainer = CrimsonDarkContainer,
    onErrorContainer = CrimsonSoft,
    background = CanvasDark,
    onBackground = Color(0xFFF8FAFC),
    surface = SurfaceDark,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = SlateSubtle,
    outline = OutlineDark,
    outlineVariant = SurfaceElevatedDark
)

val FitLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FitLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FitLedgerDarkColorScheme else FitLedgerLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FitLedgerTypography,
        shapes = FitLedgerShapes,
        content = content
    )
}
