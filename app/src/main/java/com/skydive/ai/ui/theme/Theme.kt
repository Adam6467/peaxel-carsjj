package com.skydive.ai.ui.theme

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

object SkyColors {
    val ObsidianBg = Color(0xFF090C12)
    val SlateSurface = Color(0xFF101622)
    val SlateElevated = Color(0xFF172030)
    val SlateBorder = Color(0xFF253247)

    val Cyan = Color(0xFF38BDF8)
    val Indigo = Color(0xFF818CF8)
    val Emerald = Color(0xFF34D399)
    val Amber = Color(0xFFFBBF24)
    val Coral = Color(0xFFFB7185)
    val RoseDeep = Color(0xFFE11D48)

    val TextPrimaryDark = Color(0xFFF8FAFC)
    val TextSecondaryDark = Color(0xFF94A3B8)

    val LightBg = Color(0xFFF4F7FB)
    val LightSurface = Color(0xFFFFFFFF)
    val LightElevated = Color(0xFFEBF1F8)
    val LightBorder = Color(0xFFD5DFEC)
    val TextPrimaryLight = Color(0xFF0F172A)
    val TextSecondaryLight = Color(0xFF475569)
}

private val DarkColors = darkColorScheme(
    primary = SkyColors.Cyan,
    onPrimary = Color(0xFF04131E),
    primaryContainer = Color(0xFF0E344C),
    onPrimaryContainer = Color(0xFFD6F1FF),
    secondary = SkyColors.Indigo,
    onSecondary = Color(0xFF0E102C),
    secondaryContainer = Color(0xFF232852),
    onSecondaryContainer = Color(0xFFE3E6FF),
    tertiary = SkyColors.Emerald,
    onTertiary = Color(0xFF032319),
    background = SkyColors.ObsidianBg,
    onBackground = SkyColors.TextPrimaryDark,
    surface = SkyColors.SlateSurface,
    onSurface = SkyColors.TextPrimaryDark,
    surfaceVariant = SkyColors.SlateElevated,
    onSurfaceVariant = SkyColors.TextSecondaryDark,
    outline = SkyColors.SlateBorder,
    outlineVariant = Color(0xFF1B2637),
    error = SkyColors.Coral,
    onError = Color(0xFF2B060D)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF4F46E5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF312E81),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = SkyColors.LightBg,
    onBackground = SkyColors.TextPrimaryLight,
    surface = SkyColors.LightSurface,
    onSurface = SkyColors.TextPrimaryLight,
    surfaceVariant = SkyColors.LightElevated,
    onSurfaceVariant = SkyColors.TextSecondaryLight,
    outline = SkyColors.LightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = SkyColors.RoseDeep,
    onError = Color.White
)

private val SkyTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun SkyDiveTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = SkyTypography,
        content = content
    )
}
