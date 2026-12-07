package com.example.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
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
import com.example.model.MotionProfile
import com.example.ui.glass.GlassPerformanceGovernor
import com.example.ui.glass.GlassQualityTier
import com.example.ui.glass.LocalGlassQualityTier
import com.example.ui.motion.LocalMotionConfig
import com.example.ui.motion.MotionConfig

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

val LocalAppDesignMode = staticCompositionLocalOf { AppDesignMode.LIQUID_GLASS }
val LocalTelemetryMonoFont = staticCompositionLocalOf { TelemetryMonoFontFamily }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalGlassSurfaceOpacity = staticCompositionLocalOf { 0.72f }
val LocalGlassBlurIntensity = staticCompositionLocalOf { 1.0f }

private val LiquidGlassShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

private val MinimalistShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

private val LegacyShapes = Shapes()

private fun buildSignalRedDarkScheme(): ColorScheme = darkColorScheme(
    primary = SignalRedAccentDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF471210),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = OffWhiteTextDark,
    onSecondary = ObsidianBgDark,
    secondaryContainer = ObsidianContainerHighDark,
    onSecondaryContainer = OffWhiteTextDark,
    tertiary = MutedNeutralDark,
    onTertiary = ObsidianBgDark,
    tertiaryContainer = ObsidianContainerDark,
    onTertiaryContainer = OffWhiteTextDark,
    error = NetRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = NetRedContainerDark,
    onErrorContainer = Color(0xFFFECACA),
    background = ObsidianBgDark,
    onBackground = OffWhiteTextDark,
    surface = ObsidianBgDark,
    onSurface = OffWhiteTextDark,
    surfaceVariant = ObsidianContainerDark,
    surfaceContainerLow = ObsidianCardDark,
    surfaceContainer = ObsidianContainerDark,
    surfaceContainerHigh = ObsidianContainerHighDark,
    onSurfaceVariant = MutedNeutralDark,
    outline = OutlineNeutralDark,
)

private fun buildSignalRedLightScheme(): ColorScheme = lightColorScheme(
    primary = SignalRedAccentLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = InkTextLight,
    onSecondary = Color.White,
    secondaryContainer = CeramicContainerHighLight,
    onSecondaryContainer = InkTextLight,
    tertiary = MutedNeutralLight,
    onTertiary = Color.White,
    tertiaryContainer = CeramicContainerLight,
    onTertiaryContainer = InkTextLight,
    error = NetRedLight,
    onError = Color.White,
    errorContainer = NetRedContainerLight,
    onErrorContainer = Color(0xFF410E0B),
    background = CeramicBgLight,
    onBackground = InkTextLight,
    surface = CeramicBgLight,
    onSurface = InkTextLight,
    surfaceVariant = CeramicContainerLight,
    surfaceContainerLow = CeramicCardLight,
    surfaceContainer = CeramicContainerLight,
    surfaceContainerHigh = CeramicContainerHighLight,
    onSurfaceVariant = MutedNeutralLight,
    outline = OutlineNeutralLight,
)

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
    background = CeramicBgLight,
    onBackground = InkTextLight,
    surface = CeramicBgLight,
    onSurface = InkTextLight,
    surfaceVariant = CeramicContainerLight,
    surfaceContainerLow = CeramicCardLight,
    surfaceContainer = CeramicContainerLight,
    surfaceContainerHigh = CeramicContainerHighLight,
    onSurfaceVariant = MutedNeutralLight,
    outline = OutlineNeutralLight,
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
    background = ObsidianBgDark,
    onBackground = OffWhiteTextDark,
    surface = ObsidianBgDark,
    onSurface = OffWhiteTextDark,
    surfaceVariant = ObsidianContainerDark,
    surfaceContainerLow = ObsidianCardDark,
    surfaceContainer = ObsidianContainerDark,
    surfaceContainerHigh = ObsidianContainerHighDark,
    onSurfaceVariant = MutedNeutralDark,
    outline = OutlineNeutralDark,
)

private fun buildAccentLightScheme(primaryColor: Color, primaryContainer: Color) =
    buildSignalRedLightScheme().copy(
        primary = primaryColor,
        primaryContainer = primaryContainer,
        onPrimaryContainer = Color(0xFF062E6F),
    )

private fun buildAccentDarkScheme(primaryColor: Color, primaryContainer: Color) =
    buildSignalRedDarkScheme().copy(
        primary = primaryColor,
        onPrimary = Color(0xFF041E49),
        primaryContainer = primaryContainer,
        onPrimaryContainer = Color(0xFFD3E3FD),
    )

@Composable
fun AppAnalysisTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    stylePreset: AppStylePreset = AppStylePreset.SIGNAL_RED,
    designMode: AppDesignMode = AppDesignMode.LIQUID_GLASS,
    motionProfile: MotionProfile = MotionProfile.EXPRESSIVE,
    animationIntensity: Float = 1.0f,
    glassSurfaceOpacity: Float = 0.72f,
    glassBlurIntensity: Float = 1.0f,
    userReduceMotion: Boolean = false,
    useDynamicColor: Boolean = false,
    fpsStepDown: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current

    val systemReduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
    val reduceMotion = userReduceMotion || systemReduceMotion

    val glassTier = remember(context, designMode, fpsStepDown) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        GlassPerformanceGovernor.resolveTier(
            sdkInt = Build.VERSION.SDK_INT,
            isLowRamDevice = am?.isLowRamDevice == true,
            isPowerSaveMode = pm?.isPowerSaveMode == true,
            designMode = designMode,
            fpsStepDown = fpsStepDown,
        )
    }

    val dynamicEnabled = (useDynamicColor || stylePreset == AppStylePreset.DYNAMIC) &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = when {
        dynamicEnabled -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        stylePreset == AppStylePreset.EXPRESSIVE_VIOLET -> {
            if (darkTheme) buildExpressiveVioletDarkScheme() else buildExpressiveVioletLightScheme()
        }
        stylePreset == AppStylePreset.GOOGLE -> {
            if (darkTheme) buildAccentDarkScheme(GoogleBlueDark, RamBlueContainerDark)
            else buildAccentLightScheme(GoogleBlueLight, RamBlueContainerLight)
        }
        stylePreset == AppStylePreset.CYBER -> {
            if (darkTheme) buildAccentDarkScheme(CyberCyanDark, Color(0xFF0C4A6E))
            else buildAccentLightScheme(CyberCyanLight, Color(0xFFE0F2FE))
        }
        stylePreset == AppStylePreset.EMERALD -> {
            if (darkTheme) buildAccentDarkScheme(EmeraldPrimaryDark, Color(0xFF064E3B))
            else buildAccentLightScheme(EmeraldPrimaryLight, Color(0xFFD1FAE5))
        }
        else -> {
            if (darkTheme) buildSignalRedDarkScheme() else buildSignalRedLightScheme()
        }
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
        AppDesignMode.LIQUID_GLASS -> ExpressiveTypography
        AppDesignMode.MINIMALIST -> MinimalistTypography
        AppDesignMode.LEGACY -> LegacyTypography
    }

    val shapes = when (designMode) {
        AppDesignMode.LIQUID_GLASS -> LiquidGlassShapes
        AppDesignMode.MINIMALIST -> MinimalistShapes
        AppDesignMode.LEGACY -> LegacyShapes
    }

    val monoFont = if (designMode == AppDesignMode.LEGACY) FontFamily.Monospace else TelemetryMonoFontFamily
    val motionConfig = remember(motionProfile, animationIntensity, reduceMotion, designMode) {
        MotionConfig(
            profile = motionProfile,
            intensity = animationIntensity,
            reduceMotion = reduceMotion,
            designMode = designMode,
        )
    }

    CompositionLocalProvider(
        LocalDiagnosticColors provides diagnosticColors,
        LocalAppDesignMode provides designMode,
        LocalTelemetryMonoFont provides monoFont,
        LocalReduceMotion provides reduceMotion,
        LocalGlassQualityTier provides glassTier,
        LocalGlassSurfaceOpacity provides glassSurfaceOpacity.coerceIn(0.35f, 0.95f),
        LocalGlassBlurIntensity provides glassBlurIntensity.coerceIn(0.4f, 1.5f),
        LocalMotionConfig provides motionConfig,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
