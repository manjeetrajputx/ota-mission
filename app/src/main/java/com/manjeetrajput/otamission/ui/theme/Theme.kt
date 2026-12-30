package com.manjeetrajput.otamission.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.manjeetrajput.otamission.data.model.ThemeMode

data class TacticalColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceMuted: Color,
    val border: Color,
    val primary: Color,
    val primaryBright: Color,
    val primaryContainer: Color,
    val secondaryBrass: Color,
    val amber: Color,
    val crimson: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val isDark: Boolean
)

val DarkTacticalColors = TacticalColors(
    background = Color(0xFF0E120E),
    surface = Color(0xFF161B16),
    surfaceElevated = Color(0xFF1E251E),
    surfaceMuted = Color(0xFF252D25),
    border = Color(0xFF2E382D),
    primary = Color(0xFF6E8B3D),
    primaryBright = Color(0xFF93BA58),
    primaryContainer = Color(0xFF263317),
    secondaryBrass = Color(0xFFC5A55A),
    amber = Color(0xFFD99130),
    crimson = Color(0xFFC95151),
    textPrimary = Color(0xFFECEFE6),
    textSecondary = Color(0xFFB5C0AE),
    textMuted = Color(0xFF7D8977),
    isDark = true
)

val LightTacticalColors = TacticalColors(
    background = Color(0xFFF2F4ED),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEBEEE4),
    surfaceMuted = Color(0xFFE0E5D7),
    border = Color(0xFFC8D0BE),
    primary = Color(0xFF4B6329),
    primaryBright = Color(0xFF5D7A33),
    primaryContainer = Color(0xFFDDE6CE),
    secondaryBrass = Color(0xFF9B7B32),
    amber = Color(0xFFB87018),
    crimson = Color(0xFFB03A3A),
    textPrimary = Color(0xFF182018),
    textSecondary = Color(0xFF414D3D),
    textMuted = Color(0xFF6A7565),
    isDark = false
)

val LocalTacticalColors = staticCompositionLocalOf { DarkTacticalColors }

private val DarkColorScheme = darkColorScheme(
    primary = DarkTacticalColors.primaryBright,
    onPrimary = Color(0xFF0E1409),
    primaryContainer = DarkTacticalColors.primaryContainer,
    onPrimaryContainer = DarkTacticalColors.textPrimary,
    secondary = DarkTacticalColors.secondaryBrass,
    onSecondary = Color(0xFF1C1606),
    background = DarkTacticalColors.background,
    onBackground = DarkTacticalColors.textPrimary,
    surface = DarkTacticalColors.surface,
    onSurface = DarkTacticalColors.textPrimary,
    surfaceVariant = DarkTacticalColors.surfaceElevated,
    onSurfaceVariant = DarkTacticalColors.textSecondary,
    outline = DarkTacticalColors.border,
    error = DarkTacticalColors.crimson
)

private val LightColorScheme = lightColorScheme(
    primary = LightTacticalColors.primary,
    onPrimary = Color.White,
    primaryContainer = LightTacticalColors.primaryContainer,
    onPrimaryContainer = LightTacticalColors.textPrimary,
    secondary = LightTacticalColors.secondaryBrass,
    onSecondary = Color.White,
    background = LightTacticalColors.background,
    onBackground = LightTacticalColors.textPrimary,
    surface = LightTacticalColors.surface,
    onSurface = LightTacticalColors.textPrimary,
    surfaceVariant = LightTacticalColors.surfaceElevated,
    onSurfaceVariant = LightTacticalColors.textSecondary,
    outline = LightTacticalColors.border,
    error = LightTacticalColors.crimson
)

private val OtaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.2.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.3.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.0.sp
    )
)

@Composable
fun OtaMissionTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val tacticalColors = if (useDark) DarkTacticalColors else LightTacticalColors
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalTacticalColors provides tacticalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OtaTypography,
            content = content
        )
    }
}

object OtaTheme {
    val colors: TacticalColors
        @Composable get() = LocalTacticalColors.current
}
