package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VoidCrewColorScheme = darkColorScheme(
    primary = CyanPlasma,
    onPrimary = VoidDeepSpace,
    primaryContainer = Color(0xFF003B47),
    onPrimaryContainer = Color(0xFF9DF2FF),
    secondary = NebulaViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1E5F),
    onSecondaryContainer = NebulaSoft,
    tertiary = CrewEmerald,
    onTertiary = VoidDeepSpace,
    error = ImpostorCrimson,
    onError = Color.White,
    errorContainer = ImpostorDark,
    onErrorContainer = Color(0xFFFFB3BF),
    background = VoidDeepSpace,
    onBackground = TextStarlight,
    surface = VoidSurface,
    onSurface = TextStarlight,
    surfaceVariant = VoidCard,
    onSurfaceVariant = TextNebulaMuted,
    surfaceContainerLowest = VoidDeepSpace,
    surfaceContainerLow = VoidSurface,
    surfaceContainer = VoidCard,
    surfaceContainerHigh = VoidCardElevated,
    outline = VoidOutline,
    outlineVariant = Color(0xFF223055)
)

val VoidCrewShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VoidCrewTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VoidCrewColorScheme,
        typography = VoidCrewTypography,
        shapes = VoidCrewShapes,
        content = content
    )
}
