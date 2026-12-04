package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AnoteColors {
    val Amber = Color(0xFFE49F13)
    val AmberDark = Color(0xFFD97706)
    val AmberLight = Color(0xFFFEF3C7)
    val BgGrouped = Color(0xFFF2F2F7)
    val BgCard = Color(0xFFFFFFFF)
    val BgSearch = Color(0xFFE3E3E8)
    val BgToolbar = Color(0xFFF8F8F8)
    val BgAccessory = Color(0xFFD4D7DE)
    val TextPrimary = Color(0xFF000000)
    val TextSecondary = Color(0xFF8E8E93)
    val TextTertiary = Color(0xFFC7C7CC)
    val Divider = Color(0xFFE5E5EA)
    val OrangePin = Color(0xFFFF9500)
    val RedDelete = Color(0xFFFF3B30)
    val BrandGreen = Color(0xFF1E3A2B)
    val BrandTagline = Color(0xFF8A6248)
    val FolderSystemGold = Color(0xFFFFD13B)
    val FolderSystemGoldBack = Color(0xFFE59D00)
    val FolderSystemGoldHighlight = Color(0xFFFFE57F)
    val FolderSystemCardBg = Color(0xFFFFFDF5)
    val FolderSystemCardBorder = Color(0xFFEAD9A4)
}

private val LightColorScheme = lightColorScheme(
    primary = AnoteColors.AmberDark,
    onPrimary = Color.White,
    primaryContainer = AnoteColors.AmberLight,
    onPrimaryContainer = AnoteColors.TextPrimary,
    secondary = AnoteColors.Amber,
    onSecondary = Color.White,
    background = AnoteColors.BgGrouped,
    onBackground = AnoteColors.TextPrimary,
    surface = AnoteColors.BgCard,
    onSurface = AnoteColors.TextPrimary,
    surfaceVariant = AnoteColors.BgGrouped,
    onSurfaceVariant = AnoteColors.TextSecondary,
    outline = AnoteColors.Divider,
    error = AnoteColors.RedDelete,
    onError = Color.White
)

private val AnoteTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun AnoteVoceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = AnoteTypography,
        content = content
    )
}
