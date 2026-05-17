package com.example.velox_livreur.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CockpitColors = darkColorScheme(
    primary = NeonGreen,
    onPrimary = CockpitBackground,
    primaryContainer = NeonGreenDim,
    onPrimaryContainer = CockpitBackground,
    secondary = NeonOrange,
    onSecondary = CockpitBackground,
    secondaryContainer = NeonOrange,
    onSecondaryContainer = CockpitBackground,
    tertiary = BleuNomade,
    onTertiary = CockpitBackground,
    background = CockpitBackground,
    onBackground = CockpitOnSurface,
    surface = CockpitSurface,
    onSurface = CockpitOnSurface,
    surfaceVariant = CockpitSurfaceMid,
    onSurfaceVariant = CockpitOnSurfaceVariant,
    outline = CockpitSurfaceHigh,
    error = CockpitError,
    onError = CockpitOnError,
    errorContainer = CockpitErrorContainer,
)

@Composable
fun VeloxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CockpitColors,
        typography = Typography,
        content = content,
    )
}
