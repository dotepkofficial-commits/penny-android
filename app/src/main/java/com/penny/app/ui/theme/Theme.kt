package com.penny.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object PennyColors {
    val CharcoalBg = Color(0xFF101214)
    val CharcoalSurface = Color(0xFF181B1F)
    val CharcoalSurfaceVariant = Color(0xFF22272D)
    val LimeAccent = Color(0xFFB4F000)
    val LimeOnAccent = Color(0xFF101500)
    val SafeGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFFB020)
    val OverspendRed = Color(0xFFFF4D4F)
    val TextPrimaryDark = Color(0xFFF3F5F7)
    val TextSecondaryDark = Color(0xFF9AA4B2)

    val LightBg = Color(0xFFF6F7F9)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFEAEEF3)
    val LimeDarkForLightTheme = Color(0xFF4F7A00)
    val TextPrimaryLight = Color(0xFF121619)
    val TextSecondaryLight = Color(0xFF5A6573)
}

private val DarkColors = darkColorScheme(
    primary = PennyColors.LimeAccent,
    onPrimary = PennyColors.LimeOnAccent,
    secondary = PennyColors.SafeGreen,
    onSecondary = Color(0xFF002114),
    tertiary = PennyColors.WarningAmber,
    background = PennyColors.CharcoalBg,
    onBackground = PennyColors.TextPrimaryDark,
    surface = PennyColors.CharcoalSurface,
    onSurface = PennyColors.TextPrimaryDark,
    surfaceVariant = PennyColors.CharcoalSurfaceVariant,
    onSurfaceVariant = PennyColors.TextSecondaryDark,
    error = PennyColors.OverspendRed,
    onError = Color.White
)

private val LightColors = lightColorScheme(
    primary = PennyColors.LimeDarkForLightTheme,
    onPrimary = Color.White,
    secondary = Color(0xFF0D8A5B),
    onSecondary = Color.White,
    tertiary = Color(0xFFB87400),
    background = PennyColors.LightBg,
    onBackground = PennyColors.TextPrimaryLight,
    surface = PennyColors.LightSurface,
    onSurface = PennyColors.TextPrimaryLight,
    surfaceVariant = PennyColors.LightSurfaceVariant,
    onSurfaceVariant = PennyColors.TextSecondaryLight,
    error = Color(0xFFD92D20),
    onError = Color.White
)

private val PennyTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp)
)

@Composable
fun PennyTheme(
    themeMode: String = "DARK",
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }
    MaterialTheme(
        colorScheme = if (useDark) DarkColors else LightColors,
        typography = PennyTypography,
        content = content
    )
}
