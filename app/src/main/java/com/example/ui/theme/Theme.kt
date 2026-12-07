package com.example.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.model.AppDesignMode
import com.example.model.AppStylePreset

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

val LocalAppDesignMode = staticCompositionLocalOf { AppDesignMode.MAXIMALIST }
val LocalTelemetryMonoFont = staticCompositionLocalOf { TelemetryMonoFontFamily }
val LocalReduceMotion = staticCompositionLocalOf { false }

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val MinimalistShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

private val LegacyShapes = Shapes()

private fun buildExpressiveVioletLightScheme() = lightColorScheme(
    primary = ExpressiveVioletPrimaryLight,
    onPrimary = ExpressiveVioletOnPrimaryLight,
    primaryContainer = ExpressiveVioletContainerLight,
    onPrimaryContainer = ExpressiveVioletOnContainerLight,
    secondary = ExpressiveVioletSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = ExpressiveVioletSecondaryContainerLight,
    onSecondaryContainer = Color(0xFF31005B),
    tertiary = ExpressiveVioletTertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD8E8),
    onTertiaryContainer = Color(0xFF3E0021),
    error = NetRedLight,
    onError = Color.White,
    errorContainer = NetRedContainerLight,
    onErrorContainer = Color(0xFF410E0B),
    background = ExpressiveVioletBgLight,
    onBackground = Color(0xFF1D1B20),
    surface = ExpressiveVioletBgLight,
    onSurface = Color(0xFF1D1B20),
    surfaceVariant = Color(0xFFEDE7F6),
    surfaceContainerLow = ExpressiveVioletSurfaceCardLight,
    surfaceContainer = Color(0xFFF3ECFF),
    surfaceContainerHigh = Color(0xFFEBE2FC),
    onSurfaceVariant = Color(0xFF49454F),
    outline = ExpressiveVioletOutlineLight,
)

private fun buildExpressiveVioletDarkScheme() = darkColorScheme(
    primary = ExpressiveVioletPrimaryDark,
    onPrimary = ExpressiveVioletOnPrimaryDark,
    primaryContainer = ExpressiveVioletContainerDark,
    onPrimaryContainer = ExpressiveVioletOnContainerDark,
    secondary = ExpressiveVioletSecondaryDark,
    onSecondary = Color(0xFF47216D),
    secondaryContainer = ExpressiveVioletSecondaryContainerDark,
    onSecondaryContainer = Color(0xFFF0D8FF),
    tertiary = ExpressiveVioletTertiaryDark,
    onTertiary = Color(0xFF5E1138),
    tertiaryContainer = Color(0xFF7D2950),
    onTertiaryContainer = Color(0xFFFFD8E8),
    error = NetRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = NetRedContainerDark,
    onErrorContainer = Color(0xFFFECACA),
    background = ExpressiveVioletBgDark,
    onBackground = Color(0xFFEDE8F5),
    surface = ExpressiveVioletBgDark,
    onSurface = Color(0xFFEDE8F5),
    surfaceVariant = Color(0xFF261E3D),
    surfaceContainerLow = ExpressiveVioletSurfaceCardDark,
    surfaceContainer = Color(0xFF1E1633),
    surfaceContainerHigh = Color(0xFF2B2147),
    onSurfaceVariant = Color(0xFFC5BCD6),
    outline = ExpressiveVioletOutlineDark,
)

private fun buildLightColorScheme(primaryColor: Color, primaryContainer: Color) = lightColorScheme(
    primary = primaryColor,
    onPrimary = Color.White,
    primaryContainer = primaryContainer,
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

private fun buildDarkColorScheme(primaryColor: Color, primaryContainer: Color) = darkColorScheme(
    primary = primaryColor,
    onPrimary = Color(0xFF041E49),
    primaryContainer = primaryContainer,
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
    surfaceContainer = Color(0xFF1A253C),
    surfaceContainerHigh = Color(0xFF25324D),
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
)

private fun ColorScheme.asTrueMinimalist(darkTheme: Boolean): ColorScheme {
    return if (darkTheme) {
        copy(
            background = MinimalSurfaceDark,
            surface = MinimalSurfaceDark,
            surfaceContainerLow = MinimalSurfaceCardDark,
            surfaceContainer = Color(0xFF141418),
            surfaceContainerHigh = Color(0xFF1C1C22),
            surfaceVariant = Color(0xFF18181D),
            outline = MinimalOutlineDark,
        )
    } else {
        copy(
            background = MinimalSurfaceLight,
            surface = MinimalSurfaceLight,
            surfaceContainerLow = MinimalSurfaceCardLight,
            surfaceContainer = Color(0xFFF3F4F6),
            surfaceContainerHigh = Color(0xFFECEEF1),
            surfaceVariant = Color(0xFFF3F4F6),
            outline = MinimalOutlineLight,
        )
    }
}

@Composable
fun AppAnalysisTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    stylePreset: AppStylePreset = AppStylePreset.EXPRESSIVE_VIOLET,
    designMode: AppDesignMode = AppDesignMode.MAXIMALIST,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    val baseScheme = when {
        stylePreset == AppStylePreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        stylePreset == AppStylePreset.EXPRESSIVE_VIOLET -> {
            if (darkTheme) buildExpressiveVioletDarkScheme() else buildExpressiveVioletLightScheme()
        }
        stylePreset == AppStylePreset.CYBER -> {
            if (darkTheme) buildDarkColorScheme(CyberCyanDark, Color(0xFF0C4A6E))
            else buildLightColorScheme(CyberCyanLight, Color(0xFFE0F2FE))
        }
        stylePreset == AppStylePreset.EMERALD -> {
            if (darkTheme) buildDarkColorScheme(EmeraldPrimaryDark, Color(0xFF064E3B))
            else buildLightColorScheme(EmeraldPrimaryLight, Color(0xFFD1FAE5))
        }
        else -> {
            if (darkTheme) buildDarkColorScheme(GoogleBlueDark, RamBlueContainerDark)
            else buildLightColorScheme(GoogleBlueLight, RamBlueContainerLight)
        }
    }

    val colorScheme = if (designMode == AppDesignMode.MINIMALIST) {
        baseScheme.asTrueMinimalist(darkTheme)
    } else {
        baseScheme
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

    val typography = when (designMode) {
        AppDesignMode.MAXIMALIST -> ExpressiveTypography
        AppDesignMode.MINIMALIST -> MinimalistTypography
        AppDesignMode.LEGACY -> LegacyTypography
    }

    val shapes = when (designMode) {
        AppDesignMode.MAXIMALIST -> ExpressiveShapes
        AppDesignMode.MINIMALIST -> MinimalistShapes
        AppDesignMode.LEGACY -> LegacyShapes
    }

    val monoFont = if (designMode == AppDesignMode.LEGACY) FontFamily.Monospace else TelemetryMonoFontFamily

    CompositionLocalProvider(
        LocalDiagnosticColors provides diagnosticColors,
        LocalAppDesignMode provides designMode,
        LocalTelemetryMonoFont provides monoFont,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
