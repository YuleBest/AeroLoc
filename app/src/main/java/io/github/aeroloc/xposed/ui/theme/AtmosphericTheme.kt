package io.github.aeroloc.xposed.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

/** Resolved dark state for the current AeroLoc theme (honours the in-app override). */
val LocalAeroLocDark = staticCompositionLocalOf { false }

/** Whether tabular/technical values should use the system monospace font. */
val LocalAeroLocMonospace = staticCompositionLocalOf { true }

/** Whether Miuix glass surfaces should sample and blur the content behind them. */
val LocalBackgroundBlurEnabled = staticCompositionLocalOf { true }

/**
 * AeroLoc semantic status colors layered on top of Miuix's HyperOS-style light/dark palette.
 */
object AtmosphericTokens {
    val StatusSuccessLight = Color(0xFF15803D)
    val StatusSuccessDark = Color(0xFF4ADE80)
    val StatusWarningLight = Color(0xFFB45309)
    val StatusWarningDark = Color(0xFFFBBF24)
    val StatusErrorLight = Color(0xFFB91C1C)
    val StatusErrorDark = Color(0xFFF87171)

    fun statusSuccess(isDark: Boolean): Color = if (isDark) StatusSuccessDark else StatusSuccessLight
    fun statusWarning(isDark: Boolean): Color = if (isDark) StatusWarningDark else StatusWarningLight
    fun statusError(isDark: Boolean): Color = if (isDark) StatusErrorDark else StatusErrorLight
    fun statusNeutral(isDark: Boolean): Color =
        if (isDark) Color(0xFF9E9E9E) else Color(0xFF6B6B6B)
}

// Tabular numeric styles using unified body SansSerif + tnum
val TabularDisplayStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum",
    fontSize = 20.sp,
    lineHeight = 26.sp,
    letterSpacing = (-0.4).sp
)

val TabularMonoStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
    fontSize = 14.sp,
    lineHeight = 20.sp
)

val TabularCompactStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
    fontSize = 12.sp,
    lineHeight = 16.sp
)

private val MonospaceDisplayStyle = TabularDisplayStyle.copy(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = null
)

private val MonospaceMonoStyle = TabularMonoStyle.copy(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = null
)

private val MonospaceCompactStyle = TabularCompactStyle.copy(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = null
)

@Composable
fun tabularDisplayStyle(): TextStyle =
    if (LocalAeroLocMonospace.current) MonospaceDisplayStyle else TabularDisplayStyle

@Composable
fun tabularMonoStyle(): TextStyle =
    if (LocalAeroLocMonospace.current) MonospaceMonoStyle else TabularMonoStyle

@Composable
fun tabularCompactStyle(): TextStyle =
    if (LocalAeroLocMonospace.current) MonospaceCompactStyle else TabularCompactStyle

@Composable
fun AeroLocTheme(
    darkModeOverride: Int = -1,
    monetEnabled: Boolean = false,
    paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
    colorSpec: ThemeColorSpec = ThemeColorSpec.Spec2021,
    monospaceFont: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (darkModeOverride) {
        0 -> false
        1 -> true
        else -> systemDark
    }
    val colorSchemeMode = if (monetEnabled) {
        when (darkModeOverride) {
            0 -> ColorSchemeMode.MonetLight
            1 -> ColorSchemeMode.MonetDark
            else -> ColorSchemeMode.MonetSystem
        }
    } else {
        ColorSchemeMode.System
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    val controller = remember(isDark, colorSchemeMode, paletteStyle, colorSpec) {
        ThemeController(
            colorSchemeMode = colorSchemeMode,
            colorSpec = colorSpec,
            paletteStyle = paletteStyle,
            isDark = isDark
        )
    }

    MiuixTheme(controller = controller) {
        CompositionLocalProvider(
            LocalAeroLocDark provides isDark,
            LocalAeroLocMonospace provides monospaceFont
        ) {
            content()
        }
    }
}
