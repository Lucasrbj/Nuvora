package bo.nuvora.app.core.designsystem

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

enum class ThemeMode(val label: String) {
    CLARO("Claro"),
    OSCURO("Oscuro"),
    AUTOMATICO("Automático")
}

@Immutable
data class NuvoraExtendedColors(
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val surfaceSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val primaryAction: Color,
    val techGreen: Color,
    val cyanAccent: Color,
    val success: Color,
    val warning: Color,
    val error: Color
)

private val LightExtendedColors = NuvoraExtendedColors(
    isDark = false,
    background = NuvoraBackgroundLight,
    card = NuvoraCardLight,
    surfaceSecondary = NuvoraSurfaceSecondaryLight,
    textPrimary = NuvoraTextPrimaryLight,
    textSecondary = NuvoraTextSecondaryLight,
    border = NuvoraBorderLight,
    primaryAction = NuvoraPrimaryLight,
    techGreen = NuvoraSecondaryLight,
    cyanAccent = NuvoraAccentLight,
    success = NuvoraSuccessLight,
    warning = NuvoraWarningLight,
    error = NuvoraErrorLight
)

private val DarkExtendedColors = NuvoraExtendedColors(
    isDark = true,
    background = NuvoraBackgroundDark,
    card = NuvoraCardDark,
    surfaceSecondary = NuvoraSurfaceElevatedDark,
    textPrimary = NuvoraTextPrimaryDark,
    textSecondary = NuvoraTextSecondaryDark,
    border = NuvoraBorderDark,
    primaryAction = NuvoraActionBlueDark,
    techGreen = NuvoraTechGreenDark,
    cyanAccent = NuvoraCyanDark,
    success = NuvoraSuccessDark,
    warning = NuvoraWarningDark,
    error = NuvoraErrorDark
)

val LocalNuvoraColors = staticCompositionLocalOf { LightExtendedColors }

private val NuvoraLightColorScheme = lightColorScheme(
    primary = NuvoraPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = NuvoraSurfaceSecondaryLight,
    onPrimaryContainer = NuvoraPrimaryLight,
    secondary = NuvoraSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F0EE),
    onSecondaryContainer = NuvoraPrimaryLight,
    tertiary = NuvoraAccentLight,
    onTertiary = NuvoraPrimaryLight,
    background = NuvoraBackgroundLight,
    onBackground = NuvoraTextPrimaryLight,
    surface = NuvoraCardLight,
    onSurface = NuvoraTextPrimaryLight,
    surfaceVariant = NuvoraSurfaceSecondaryLight,
    onSurfaceVariant = NuvoraTextSecondaryLight,
    outline = NuvoraBorderLight,
    outlineVariant = NuvoraBorderLight,
    error = NuvoraErrorLight,
    onError = Color.White
)

private val NuvoraDarkColorScheme = darkColorScheme(
    primary = NuvoraActionBlueDark,
    onPrimary = NuvoraBackgroundDark,
    primaryContainer = NuvoraSurfaceElevatedDark,
    onPrimaryContainer = NuvoraTextPrimaryDark,
    secondary = NuvoraTechGreenDark,
    onSecondary = NuvoraBackgroundDark,
    secondaryContainer = Color(0xFF163A3B),
    onSecondaryContainer = NuvoraTechGreenDark,
    tertiary = NuvoraCyanDark,
    onTertiary = NuvoraBackgroundDark,
    background = NuvoraBackgroundDark,
    onBackground = NuvoraTextPrimaryDark,
    surface = NuvoraCardDark,
    onSurface = NuvoraTextPrimaryDark,
    surfaceVariant = NuvoraSurfaceElevatedDark,
    onSurfaceVariant = NuvoraTextSecondaryDark,
    outline = NuvoraBorderDark,
    outlineVariant = NuvoraBorderDark,
    error = NuvoraErrorDark,
    onError = NuvoraBackgroundDark
)

val NuvoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

object NuvoraThemeTokens {
    val colors: NuvoraExtendedColors
        @Composable get() = LocalNuvoraColors.current
}

@Composable
fun NuvoraTheme(
    themeMode: ThemeMode = ThemeMode.AUTOMATICO,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.CLARO -> false
        ThemeMode.OSCURO -> true
        ThemeMode.AUTOMATICO -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) NuvoraDarkColorScheme else NuvoraLightColorScheme
    val extendedColors = if (useDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalNuvoraColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NuvoraTypography,
            shapes = NuvoraShapes,
            content = content
        )
    }
}
