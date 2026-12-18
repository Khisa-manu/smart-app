package com.smartappmanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartappmanager.data.preferences.ThemePreference

object PaperglowColors {
    val PinkPrimary = Color(0xFFEC1D64)
    val PinkPrimaryDarkMode = Color(0xFFF43F7A)
    val PinkSoftContainer = Color(0xFFFDE8EF)
    val PinkSoftTint = Color(0xFFFFF5F8)
    val PinkSoftDarkContainer = Color(0xFF3A1626)

    val NavyText = Color(0xFF1E2538)
    val SlateMuted = Color(0xFF64748B)
    val LightCanvas = Color(0xFFF5F6FA)
    val PureWhite = Color(0xFFFFFFFF)
    val SubtleBorder = Color(0xFFE8ECF4)

    val DarkCanvas = Color(0xFF0F131F)
    val DarkSurface = Color(0xFF171C2B)
    val DarkSurfaceVariant = Color(0xFF1E2538)
    val DarkBorder = Color(0xFF283148)
    val DarkText = Color(0xFFF1F5F9)
    val DarkMuted = Color(0xFF94A3B8)

    val AmberWarning = Color(0xFFD97706)
    val AmberSoft = Color(0xFFFEF3C7)
    val EmeraldSafe = Color(0xFF15803D)
    val EmeraldSoft = Color(0xFFDCFCE7)
    val RedProtected = Color(0xFFDC2626)
    val RedSoft = Color(0xFFFEE2E2)
}

private val LightColors = lightColorScheme(
    primary = PaperglowColors.PinkPrimary,
    onPrimary = Color.White,
    primaryContainer = PaperglowColors.PinkSoftContainer,
    onPrimaryContainer = PaperglowColors.PinkPrimary,
    secondary = PaperglowColors.NavyText,
    onSecondary = Color.White,
    secondaryContainer = PaperglowColors.PinkSoftTint,
    onSecondaryContainer = PaperglowColors.NavyText,
    tertiary = PaperglowColors.AmberWarning,
    background = PaperglowColors.LightCanvas,
    onBackground = PaperglowColors.NavyText,
    surface = PaperglowColors.PureWhite,
    onSurface = PaperglowColors.NavyText,
    surfaceVariant = Color(0xFFEEF1F7),
    onSurfaceVariant = PaperglowColors.SlateMuted,
    error = PaperglowColors.RedProtected,
    outline = PaperglowColors.SubtleBorder,
    outlineVariant = PaperglowColors.SubtleBorder
)

private val DarkColors = darkColorScheme(
    primary = PaperglowColors.PinkPrimaryDarkMode,
    onPrimary = Color.White,
    primaryContainer = PaperglowColors.PinkSoftDarkContainer,
    onPrimaryContainer = Color(0xFFFBCFE8),
    secondary = Color(0xFFCBD5E1),
    onSecondary = PaperglowColors.DarkCanvas,
    secondaryContainer = PaperglowColors.DarkSurfaceVariant,
    onSecondaryContainer = PaperglowColors.DarkText,
    tertiary = Color(0xFFFBBF24),
    background = PaperglowColors.DarkCanvas,
    onBackground = PaperglowColors.DarkText,
    surface = PaperglowColors.DarkSurface,
    onSurface = PaperglowColors.DarkText,
    surfaceVariant = PaperglowColors.DarkSurfaceVariant,
    onSurfaceVariant = PaperglowColors.DarkMuted,
    error = Color(0xFFF87171),
    outline = PaperglowColors.DarkBorder,
    outlineVariant = PaperglowColors.DarkBorder
)

private val PaperglowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

private val PaperglowTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun SmartAppManagerTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = PaperglowShapes,
        typography = PaperglowTypography,
        content = content
    )
}
