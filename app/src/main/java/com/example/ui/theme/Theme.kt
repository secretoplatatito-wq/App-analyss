package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

data class DiagnosticColors(
    val ram: Color,
    val ramContainer: Color,
    val internet: Color,
    val internetContainer: Color,
    val cache: Color,
    val cacheContainer: Color,
    val healthy: Color,
    val healthyContainer: Color,
)

val LocalDiagnosticColors = staticCompositionLocalOf {
    DiagnosticColors(
        ram = RamBlueLight,
        ramContainer = RamBlueContainerLight,
        internet = NetRedLight,
        internetContainer = NetRedContainerLight,
        cache = CacheAmberLight,
        cacheContainer = CacheYellowContainerLight,
        healthy = HealthyGreenLight,
        healthyContainer = HealthyGreenContainerLight,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = GoogleBlueLight,
    onPrimary = Color.White,
    primaryContainer = RamBlueContainerLight,
    onPrimaryContainer = Color(0xFF062E6F),
    secondary = HealthyGreenLight,
    onSecondary = Color.White,
    secondaryContainer = HealthyGreenContainerLight,
    onSecondaryContainer = Color(0xFF072711),
    tertiary = CacheAmberLight,
    onTertiary = Color.White,
    tertiaryContainer = CacheYellowContainerLight,
    onTertiaryContainer = Color(0xFF3F2000),
    error = NetRedLight,
    onError = Color.White,
    errorContainer = NetRedContainerLight,
    onErrorContainer = Color(0xFF410E0B),
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = Color(0xFFEEF1F5),
    surfaceContainerLow = SurfaceCardLight,
    surfaceContainer = Color(0xFFF1F3F4),
    surfaceContainerHigh = Color(0xFFE8EAED),
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = GoogleBlueDark,
    onPrimary = Color(0xFF062E6F),
    primaryContainer = RamBlueContainerDark,
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = HealthyGreenDark,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = HealthyGreenContainerDark,
    onSecondaryContainer = Color(0xFFBBF7D0),
    tertiary = CacheYellowDark,
    onTertiary = Color(0xFF3A2500),
    tertiaryContainer = CacheYellowContainerDark,
    onTertiaryContainer = Color(0xFFFEF08A),
    error = NetRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = NetRedContainerDark,
    onErrorContainer = Color(0xFFFECACA),
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = Color(0xFF1E293B),
    surfaceContainerLow = SurfaceCardDark,
    surfaceContainer = Color(0xFF1E293B),
    surfaceContainerHigh = Color(0xFF283548),
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
)

@Composable
fun AppAnalysisTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val diagnosticColors = if (darkTheme) {
        DiagnosticColors(
            ram = RamBlueDark,
            ramContainer = RamBlueContainerDark,
            internet = NetRedDark,
            internetContainer = NetRedContainerDark,
            cache = CacheYellowDark,
            cacheContainer = CacheYellowContainerDark,
            healthy = HealthyGreenDark,
            healthyContainer = HealthyGreenContainerDark,
        )
    } else {
        DiagnosticColors(
            ram = RamBlueLight,
            ramContainer = RamBlueContainerLight,
            internet = NetRedLight,
            internetContainer = NetRedContainerLight,
            cache = CacheAmberLight,
            cacheContainer = CacheYellowContainerLight,
            healthy = HealthyGreenLight,
            healthyContainer = HealthyGreenContainerLight,
        )
    }

    CompositionLocalProvider(LocalDiagnosticColors provides diagnosticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
