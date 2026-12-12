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
    val accent: Color,
    val accentContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val textTertiary: Color,
    val border: Color,
    val isDark: Boolean
)

val LocalGlowColors = staticCompositionLocalOf {
    GlowSemanticColors(
        accent = ObsidianAccent,
        accentContainer = ObsidianAccentContainer,
        success = StatusEmeraldDark,
        successContainer = StatusEmeraldBgDark,
        warning = StatusAmberDark,
        warningContainer = StatusAmberBgDark,
        error = StatusRoseDark,
        errorContainer = StatusRoseBgDark,
        textTertiary = ObsidianTextTertiary,
        border = ObsidianBorder,
        isDark = true
    )
}

private val DarkColors = darkColorScheme(
    primary = ObsidianPrimary,
    onPrimary = ObsidianOnPrimary,
    primaryContainer = ObsidianAccentContainer,
    onPrimaryContainer = ObsidianAccent,
    secondary = ObsidianAccent,
    onSecondary = ObsidianOnPrimary,
    secondaryContainer = ObsidianSurfaceElevated,
    onSecondaryContainer = ObsidianTextPrimary,
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = StatusRoseDark,
    onError = Color(0xFF1F080A),
    errorContainer = StatusRoseBgDark,
    onErrorContainer = StatusRoseDark
)

private val LightColors = lightColorScheme(
    primary = AlabasterPrimary,
    onPrimary = AlabasterOnPrimary,
    primaryContainer = AlabasterAccentContainer,
    onPrimaryContainer = AlabasterAccent,
    secondary = AlabasterAccent,
    onSecondary = Color.White,
    secondaryContainer = AlabasterSurfaceElevated,
    onSecondaryContainer = AlabasterTextPrimary,
    background = AlabasterBackground,
    onBackground = AlabasterTextPrimary,
    surface = AlabasterSurface,
    onSurface = AlabasterTextPrimary,
    surfaceVariant = AlabasterSurfaceElevated,
    onSurfaceVariant = AlabasterTextSecondary,
    outline = AlabasterBorder,
    outlineVariant = AlabasterBorder,
    error = StatusRoseLight,
    onError = Color.White,
    errorContainer = StatusRoseBgLight,
    onErrorContainer = StatusRoseLight
)

private val GlowShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun GlowUpdaterTheme(
    appearanceMode: AppearanceMode = AppearanceMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (appearanceMode) {
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) DarkColors else LightColors
    val semanticColors = if (isDark) {
        GlowSemanticColors(
            accent = ObsidianAccent,
            accentContainer = ObsidianAccentContainer,
            success = StatusEmeraldDark,
            successContainer = StatusEmeraldBgDark,
            warning = StatusAmberDark,
            warningContainer = StatusAmberBgDark,
            error = StatusRoseDark,
            errorContainer = StatusRoseBgDark,
            textTertiary = ObsidianTextTertiary,
            border = ObsidianBorder,
            isDark = true
        )
    } else {
        GlowSemanticColors(
            accent = AlabasterAccent,
            accentContainer = AlabasterAccentContainer,
            success = StatusEmeraldLight,
            successContainer = StatusEmeraldBgLight,
            warning = StatusAmberLight,
            warningContainer = StatusAmberBgLight,
            error = StatusRoseLight,
            errorContainer = StatusRoseBgLight,
            textTertiary = AlabasterTextTertiary,
            border = AlabasterBorder,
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
