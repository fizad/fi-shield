package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.ThemeMode

@Immutable
data class ShieldColors(
    val emeraldActive: Color,
    val emeraldContainer: Color,
    val cyanTelemetry: Color,
    val cyanContainer: Color,
    val crimsonBlocked: Color,
    val crimsonContainer: Color,
    val amberPaused: Color,
    val cardBorder: Color,
    val chartGrid: Color,
    val isDark: Boolean
)

val LocalShieldColors = staticCompositionLocalOf {
    ShieldColors(
        emeraldActive = EmeraldPrimaryDark,
        emeraldContainer = EmeraldContainerDark,
        cyanTelemetry = CyanSecondaryDark,
        cyanContainer = CyanContainerDark,
        crimsonBlocked = CrimsonBlockedDark,
        crimsonContainer = CrimsonContainerDark,
        amberPaused = AmberPausedDark,
        cardBorder = DarkOutline,
        chartGrid = DarkOutline,
        isDark = true
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = CyanSecondaryDark,
    onSecondary = Color(0xFF042F49),
    secondaryContainer = CyanContainerDark,
    onSecondaryContainer = CyanOnContainerDark,
    tertiary = CrimsonBlockedDark,
    tertiaryContainer = CrimsonContainerDark,
    onTertiaryContainer = CrimsonOnContainerDark,
    error = CrimsonBlockedDark,
    errorContainer = CrimsonContainerDark,
    onErrorContainer = CrimsonOnContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceElevated,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.6f)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = EmeraldOnPrimaryLight,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldOnContainerLight,
    secondary = CyanSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = CyanOnContainerLight,
    tertiary = CrimsonBlockedLight,
    tertiaryContainer = CrimsonContainerLight,
    onTertiaryContainer = CrimsonOnContainerLight,
    error = CrimsonBlockedLight,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = CrimsonOnContainerLight,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = LightSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutline.copy(alpha = 0.65f)
)

private val NetShieldShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NetShieldTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme
    val shieldColors = if (useDarkTheme) {
        ShieldColors(
            emeraldActive = EmeraldPrimaryDark,
            emeraldContainer = EmeraldContainerDark,
            cyanTelemetry = CyanSecondaryDark,
            cyanContainer = CyanContainerDark,
            crimsonBlocked = CrimsonBlockedDark,
            crimsonContainer = CrimsonContainerDark,
            amberPaused = AmberPausedDark,
            cardBorder = DarkOutline,
            chartGrid = DarkOutline.copy(alpha = 0.55f),
            isDark = true
        )
    } else {
        ShieldColors(
            emeraldActive = EmeraldPrimaryLight,
            emeraldContainer = EmeraldContainerLight,
            cyanTelemetry = CyanSecondaryLight,
            cyanContainer = CyanContainerLight,
            crimsonBlocked = CrimsonBlockedLight,
            crimsonContainer = CrimsonContainerLight,
            amberPaused = AmberPausedLight,
            cardBorder = LightOutline,
            chartGrid = LightOutline.copy(alpha = 0.6f),
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    CompositionLocalProvider(LocalShieldColors provides shieldColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = NetShieldShapes,
            content = content
        )
    }
}
