package com.diego.superviper.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.diego.superviper.domain.model.AppBackgroundPreset

/**
 * Paleta activa seleccionada por el usuario en Ajustes.
 */
val LocalAppPreset = staticCompositionLocalOf { AppBackgroundPreset.CYBER_SPACE }

/**
 * Tema oscuro futurista dinámico para toda la aplicación Super_Viper.
 */
@Composable
fun SuperViperTheme(
    preset: AppBackgroundPreset = AppBackgroundPreset.CYBER_SPACE,
    content: @Composable () -> Unit
) {
    val bgColor = Color(preset.backgroundColor)
    val surfaceColor = Color(preset.surfaceColor)
    val primaryColor = Color(preset.primaryColor)
    val secondaryColor = Color(preset.secondaryColor)
    val accentColor = Color(preset.accentColor)

    val dynamicScheme = darkColorScheme(
        primary = primaryColor,
        onPrimary = bgColor,
        primaryContainer = SurfaceElevated,
        onPrimaryContainer = primaryColor,
        secondary = secondaryColor,
        onSecondary = TextPrimary,
        secondaryContainer = SurfaceElevated,
        onSecondaryContainer = TextPrimary,
        tertiary = accentColor,
        onTertiary = TextPrimary,
        background = bgColor,
        onBackground = TextPrimary,
        surface = surfaceColor,
        onSurface = TextPrimary,
        surfaceVariant = SurfaceElevated,
        onSurfaceVariant = TextSecondary,
        outline = primaryColor.copy(alpha = 0.45f),
        outlineVariant = TextSecondary.copy(alpha = 0.25f),
        error = NeonError,
        onError = bgColor
    )

    CompositionLocalProvider(LocalAppPreset provides preset) {
        MaterialTheme(
            colorScheme = dynamicScheme,
            typography = SuperViperTypography,
            content = content
        )
    }
}
