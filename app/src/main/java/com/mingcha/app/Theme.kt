package com.mingcha.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MC {
    val Bg = Color(0xFF08080D)
    val Surface = Color(0xFF101017)
    val Surface2 = Color(0xFF171720)
    val Line = Color(0xFF262633)
    val Text = Color(0xFFEFEDF7)
    val Dim = Color(0xFF9A97AC)
    val Primary = Color(0xFF9B8CFF)
    val PrimaryDeep = Color(0xFF6E5CF5)
    val Mint = Color(0xFF3EE0B5)
    val Amber = Color(0xFFFFC46B)
    val Rose = Color(0xFFFF6B8A)
}

private val Colors = darkColorScheme(
    primary = MC.Primary,
    onPrimary = Color(0xFF140C33),
    primaryContainer = Color(0xFF2A2260),
    onPrimaryContainer = Color(0xFFE7E1FF),
    secondary = MC.Mint,
    onSecondary = Color(0xFF04231B),
    tertiary = MC.Amber,
    background = MC.Bg,
    onBackground = MC.Text,
    surface = MC.Surface,
    onSurface = MC.Text,
    surfaceVariant = MC.Surface2,
    onSurfaceVariant = MC.Dim,
    surfaceContainer = MC.Surface,
    outline = MC.Line,
    error = MC.Rose,
)

private val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.4.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun MingChaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = AppTypography, content = content)
}
