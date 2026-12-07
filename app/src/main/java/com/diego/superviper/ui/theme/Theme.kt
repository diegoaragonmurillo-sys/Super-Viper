package com.diego.superviper.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SuperViperColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = DeepSpaceBackground,
    primaryContainer = SurfaceElevated,
    onPrimaryContainer = NeonCyan,
    secondary = ElectricViolet,
    onSecondary = TextPrimary,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonMagenta,
    onTertiary = TextPrimary,
    background = DeepSpaceBackground,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = NeonCyan.copy(alpha = 0.45f),
    outlineVariant = TextSecondary.copy(alpha = 0.25f),
    error = NeonError,
    onError = DeepSpaceBackground
)

/**
 * Tema oscuro futurista único para toda la aplicación Super_Viper.
 */
@Composable
fun SuperViperTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SuperViperColorScheme,
        typography = SuperViperTypography,
        content = content
    )
}
