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
import com.example.domain.AppearanceMode

@Immutable
data class GlowSemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val textTertiary: Color,
    val cardBorder: Color,
    val isDark: Boolean
)

val LocalGlowColors = staticCompositionLocalOf {
    GlowSemanticColors(
        success = GlowSuccess,
        successContainer = GlowSuccessBgLight,
        warning = GlowWarning,
        warningContainer = GlowWarningBgLight,
        error = GlowError,
        errorContainer = GlowErrorBgLight,
        textTertiary = GlowLightTextTertiary,
        cardBorder = GlowLightOutline,
        isDark = false
    )
}

private val LightColors = lightColorScheme(
    primary = GlowLightPrimary,
    onPrimary = Color.White,
    primaryContainer = GlowLightPrimaryContainer,
    onPrimaryContainer = GlowLightOnPrimaryContainer,
    secondary = GlowLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = GlowLightSecondaryContainer,
    onSecondaryContainer = GlowLightSecondary,
    background = GlowLightBackground,
    onBackground = GlowLightTextPrimary,
    surface = GlowLightSurface,
    onSurface = GlowLightTextPrimary,
    surfaceVariant = GlowLightSurfaceVariant,
    onSurfaceVariant = GlowLightTextSecondary,
    outline = GlowLightOutline,
    outlineVariant = GlowLightOutline,
    error = GlowError,
    onError = Color.White,
    errorContainer = GlowErrorBgLight,
    onErrorContainer = GlowError
)

private val DarkColors = darkColorScheme(
    primary = GlowDarkPrimary,
    onPrimary = Color(0xFF04142B),
    primaryContainer = GlowDarkPrimaryContainer,
    onPrimaryContainer = GlowDarkOnPrimaryContainer,
    secondary = GlowDarkSecondary,
    onSecondary = Color(0xFF0D0F29),
    secondaryContainer = GlowDarkSecondaryContainer,
    onSecondaryContainer = GlowDarkSecondary,
    background = GlowDarkBackground,
    onBackground = GlowDarkTextPrimary,
    surface = GlowDarkSurface,
    onSurface = GlowDarkTextPrimary,
    surfaceVariant = GlowDarkSurfaceVariant,
    onSurfaceVariant = GlowDarkTextSecondary,
    outline = GlowDarkOutline,
    outlineVariant = GlowDarkOutline,
    error = GlowErrorDark,
    onError = Color(0xFF2B090C),
    errorContainer = GlowErrorBgDark,
    onErrorContainer = GlowErrorDark
)

private val GlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GlowUpdaterTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (appearanceMode) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColors else LightColors
    val semanticColors = if (isDark) {
        GlowSemanticColors(
            success = GlowSuccessDark,
            successContainer = GlowSuccessBgDark,
            warning = GlowWarningDark,
            warningContainer = GlowWarningBgDark,
            error = GlowErrorDark,
            errorContainer = GlowErrorBgDark,
            textTertiary = GlowDarkTextTertiary,
            cardBorder = GlowDarkOutline,
            isDark = true
        )
    } else {
        GlowSemanticColors(
            success = GlowSuccess,
            successContainer = GlowSuccessBgLight,
            warning = GlowWarning,
            warningContainer = GlowWarningBgLight,
            error = GlowError,
            errorContainer = GlowErrorBgLight,
            textTertiary = GlowLightTextTertiary,
            cardBorder = GlowLightOutline,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalGlowColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GlowTypography,
            shapes = GlowShapes,
            content = content
        )
    }
}

object GlowTheme {
    val colors: GlowSemanticColors
        @Composable get() = LocalGlowColors.current
}
