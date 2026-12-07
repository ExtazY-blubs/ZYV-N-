package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.local.ThemeMode

@Immutable
data class ZyvenPalette(
    val isDark: Boolean,
    val bgCanvas: Color,
    val surfaceCard: Color,
    val surfacePill: Color,
    val surfacePillActive: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val brandIndigo: Color,
    val brandIndigoGlow: Color,
    val telemetryRed: Color,
    val glassFill: Color,
    val glassStroke: Color,
    val cardShadow: Color
)

private val DayPalette = ZyvenPalette(
    isDark = false,
    bgCanvas = DayBgCanvas,
    surfaceCard = DaySurfaceCard,
    surfacePill = DaySurfacePill,
    surfacePillActive = DaySurfacePillActive,
    inkPrimary = DayInkPrimary,
    inkSecondary = DayInkSecondary,
    brandIndigo = DayBrandIndigo,
    brandIndigoGlow = DayBrandIndigoGlow,
    telemetryRed = DayTelemetryRed,
    glassFill = DayGlassFill,
    glassStroke = DayGlassStroke,
    cardShadow = DayCardShadow
)

private val NightPalette = ZyvenPalette(
    isDark = true,
    bgCanvas = NightBgCanvas,
    surfaceCard = NightSurfaceCard,
    surfacePill = NightSurfacePill,
    surfacePillActive = NightSurfacePillActive,
    inkPrimary = NightInkPrimary,
    inkSecondary = NightInkSecondary,
    brandIndigo = NightBrandIndigo,
    brandIndigoGlow = NightBrandIndigoGlow,
    telemetryRed = NightTelemetryRed,
    glassFill = NightGlassFill,
    glassStroke = NightGlassStroke,
    cardShadow = NightCardShadow
)

val LocalZyvenPalette = staticCompositionLocalOf { DayPalette }

object ZyvenTheme {
    val colors: ZyvenPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalZyvenPalette.current
}

@Composable
fun ZyvenAppTheme(
    themeMode: ThemeMode = ThemeMode.DAY,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DAY -> false
        ThemeMode.NIGHT -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val target = if (useDark) NightPalette else DayPalette
    val animSpec = tween<Color>(durationMillis = 280)

    val bgCanvas by animateColorAsState(target.bgCanvas, animSpec, label = "bgCanvas")
    val surfaceCard by animateColorAsState(target.surfaceCard, animSpec, label = "surfaceCard")
    val surfacePill by animateColorAsState(target.surfacePill, animSpec, label = "surfacePill")
    val surfacePillActive by animateColorAsState(target.surfacePillActive, animSpec, label = "surfacePillActive")
    val inkPrimary by animateColorAsState(target.inkPrimary, animSpec, label = "inkPrimary")
    val inkSecondary by animateColorAsState(target.inkSecondary, animSpec, label = "inkSecondary")
    val brandIndigo by animateColorAsState(target.brandIndigo, animSpec, label = "brandIndigo")
    val brandIndigoGlow by animateColorAsState(target.brandIndigoGlow, animSpec, label = "brandIndigoGlow")
    val telemetryRed by animateColorAsState(target.telemetryRed, animSpec, label = "telemetryRed")
    val glassFill by animateColorAsState(target.glassFill, animSpec, label = "glassFill")
    val glassStroke by animateColorAsState(target.glassStroke, animSpec, label = "glassStroke")
    val cardShadow by animateColorAsState(target.cardShadow, animSpec, label = "cardShadow")

    val animatedPalette = ZyvenPalette(
        isDark = useDark,
        bgCanvas = bgCanvas,
        surfaceCard = surfaceCard,
        surfacePill = surfacePill,
        surfacePillActive = surfacePillActive,
        inkPrimary = inkPrimary,
        inkSecondary = inkSecondary,
        brandIndigo = brandIndigo,
        brandIndigoGlow = brandIndigoGlow,
        telemetryRed = telemetryRed,
        glassFill = glassFill,
        glassStroke = glassStroke,
        cardShadow = cardShadow
    )

    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = brandIndigo,
            onPrimary = Color.White,
            secondary = brandIndigoGlow,
            background = bgCanvas,
            onBackground = inkPrimary,
            surface = surfaceCard,
            onSurface = inkPrimary,
            surfaceVariant = surfacePill,
            onSurfaceVariant = inkSecondary,
            error = telemetryRed
        )
    } else {
        lightColorScheme(
            primary = brandIndigo,
            onPrimary = Color.White,
            secondary = brandIndigoGlow,
            background = bgCanvas,
            onBackground = inkPrimary,
            surface = surfaceCard,
            onSurface = inkPrimary,
            surfaceVariant = surfacePill,
            onSurfaceVariant = inkSecondary,
            error = telemetryRed
        )
    }

    CompositionLocalProvider(LocalZyvenPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = ZyvenTypography,
            content = content
        )
    }
}
