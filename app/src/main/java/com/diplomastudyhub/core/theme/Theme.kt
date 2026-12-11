package com.diplomastudyhub.core.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalDesignGradients = staticCompositionLocalOf {
    buildDesignGradients(AccentPalette.AURORA, darkTheme = false)
}

private fun buildLightColorScheme(palette: AccentPalette): ColorScheme {
    val primary = when (palette) {
        AccentPalette.AURORA -> IndigoScale.S600
        AccentPalette.OCEAN -> CyanScale.S700
        AccentPalette.SUNSET -> RoseScale.S600
        AccentPalette.EMERALD -> EmeraldScale.S700
    }
    val primaryContainer = when (palette) {
        AccentPalette.AURORA -> IndigoScale.S100
        AccentPalette.OCEAN -> CyanScale.S100
        AccentPalette.SUNSET -> RoseScale.S100
        AccentPalette.EMERALD -> EmeraldScale.S100
    }
    val onPrimaryContainer = when (palette) {
        AccentPalette.AURORA -> IndigoScale.S900
        AccentPalette.OCEAN -> CyanScale.S950
        AccentPalette.SUNSET -> RoseScale.S900
        AccentPalette.EMERALD -> EmeraldScale.S950
    }
    val secondary = when (palette) {
        AccentPalette.AURORA -> VioletScale.S600
        AccentPalette.OCEAN -> IndigoScale.S600
        AccentPalette.SUNSET -> AmberScale.S600
        AccentPalette.EMERALD -> CyanScale.S600
    }
    val secondaryContainer = when (palette) {
        AccentPalette.AURORA -> VioletScale.S100
        AccentPalette.OCEAN -> IndigoScale.S100
        AccentPalette.SUNSET -> AmberScale.S100
        AccentPalette.EMERALD -> CyanScale.S100
    }
    val onSecondaryContainer = when (palette) {
        AccentPalette.AURORA -> VioletScale.S900
        AccentPalette.OCEAN -> IndigoScale.S900
        AccentPalette.SUNSET -> AmberScale.S900
        AccentPalette.EMERALD -> CyanScale.S950
    }
    val tertiary = when (palette) {
        AccentPalette.AURORA -> CyanScale.S600
        AccentPalette.OCEAN -> EmeraldScale.S600
        AccentPalette.SUNSET -> VioletScale.S600
        AccentPalette.EMERALD -> IndigoScale.S600
    }
    val tertiaryContainer = when (palette) {
        AccentPalette.AURORA -> CyanScale.S100
        AccentPalette.OCEAN -> EmeraldScale.S100
        AccentPalette.SUNSET -> VioletScale.S100
        AccentPalette.EMERALD -> IndigoScale.S100
    }
    val onTertiaryContainer = when (palette) {
        AccentPalette.AURORA -> CyanScale.S950
        AccentPalette.OCEAN -> EmeraldScale.S950
        AccentPalette.SUNSET -> VioletScale.S900
        AccentPalette.EMERALD -> IndigoScale.S900
    }

    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = Color.White,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = Color(0xFFF4F6FC),
        onBackground = SlateScale.S900,
        surface = Color(0xFFF4F6FC),
        onSurface = SlateScale.S900,
        surfaceVariant = SlateScale.S200,
        onSurfaceVariant = SlateScale.S600,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = SlateScale.S50,
        surfaceContainer = SlateScale.S100,
        surfaceContainerHigh = SlateScale.S200,
        outline = SlateScale.S400,
        outlineVariant = Color(0xFFDCE3F1),
        error = RoseScale.S600,
        onError = Color.White,
        errorContainer = RoseScale.S100,
        onErrorContainer = RoseScale.S900,
    )
}

private fun buildDarkColorScheme(palette: AccentPalette): ColorScheme {
    val primary = when (palette) {
        AccentPalette.AURORA -> IndigoScale.S300
        AccentPalette.OCEAN -> CyanScale.S300
        AccentPalette.SUNSET -> RoseScale.S300
        AccentPalette.EMERALD -> EmeraldScale.S300
    }
    val onPrimary = when (palette) {
        AccentPalette.AURORA -> IndigoScale.S950
        AccentPalette.OCEAN -> CyanScale.S950
        AccentPalette.SUNSET -> RoseScale.S950
        AccentPalette.EMERALD -> EmeraldScale.S950
    }
    val primaryContainer = when (palette) {
        AccentPalette.AURORA -> IndigoScale.S800
        AccentPalette.OCEAN -> CyanScale.S800
        AccentPalette.SUNSET -> RoseScale.S800
        AccentPalette.EMERALD -> EmeraldScale.S800
    }
    val onPrimaryContainer = when (palette) {
        AccentPalette.AURORA -> IndigoScale.S100
        AccentPalette.OCEAN -> CyanScale.S100
        AccentPalette.SUNSET -> RoseScale.S100
        AccentPalette.EMERALD -> EmeraldScale.S100
    }
    val secondary = when (palette) {
        AccentPalette.AURORA -> VioletScale.S300
        AccentPalette.OCEAN -> IndigoScale.S300
        AccentPalette.SUNSET -> AmberScale.S300
        AccentPalette.EMERALD -> CyanScale.S300
    }
    val secondaryContainer = when (palette) {
        AccentPalette.AURORA -> VioletScale.S800
        AccentPalette.OCEAN -> IndigoScale.S800
        AccentPalette.SUNSET -> AmberScale.S800
        AccentPalette.EMERALD -> CyanScale.S800
    }
    val onSecondaryContainer = when (palette) {
        AccentPalette.AURORA -> VioletScale.S100
        AccentPalette.OCEAN -> IndigoScale.S100
        AccentPalette.SUNSET -> AmberScale.S100
        AccentPalette.EMERALD -> CyanScale.S100
    }
    val tertiary = when (palette) {
        AccentPalette.AURORA -> CyanScale.S300
        AccentPalette.OCEAN -> EmeraldScale.S300
        AccentPalette.SUNSET -> VioletScale.S300
        AccentPalette.EMERALD -> IndigoScale.S300
    }
    val tertiaryContainer = when (palette) {
        AccentPalette.AURORA -> CyanScale.S900
        AccentPalette.OCEAN -> EmeraldScale.S900
        AccentPalette.SUNSET -> VioletScale.S900
        AccentPalette.EMERALD -> IndigoScale.S900
    }
    val onTertiaryContainer = when (palette) {
        AccentPalette.AURORA -> CyanScale.S100
        AccentPalette.OCEAN -> EmeraldScale.S100
        AccentPalette.SUNSET -> VioletScale.S100
        AccentPalette.EMERALD -> IndigoScale.S100
    }

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = SlateScale.S950,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = SlateScale.S950,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = Color(0xFF080C1C),
        onBackground = SlateScale.S50,
        surface = Color(0xFF080C1C),
        onSurface = SlateScale.S50,
        surfaceVariant = Color(0xFF17203B),
        onSurfaceVariant = SlateScale.S300,
        surfaceContainerLowest = Color(0xFF10172D),
        surfaceContainerLow = Color(0xFF131C35),
        surfaceContainer = Color(0xFF1A2544),
        surfaceContainerHigh = Color(0xFF233056),
        outline = SlateScale.S500,
        outlineVariant = Color(0xFF2A3761),
        error = RoseScale.S300,
        onError = RoseScale.S950,
        errorContainer = RoseScale.S900,
        onErrorContainer = RoseScale.S100,
    )
}

enum class ThemePreference {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

@Composable
fun DiplomaStudyHubTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.AURORA,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val colorScheme = if (darkTheme) buildDarkColorScheme(accentPalette) else buildLightColorScheme(accentPalette)
    val gradients = buildDesignGradients(accentPalette, darkTheme)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalDesignGradients provides gradients) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DiplomaTypography,
            shapes = DiplomaShapes,
            content = content,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
