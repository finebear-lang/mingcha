package com.mingcha.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * 一套配色。深色是原来的样子，浅色是 1.4.0 新增的。
 * 字段名保持大写，是为了让页面里的 `MC.Text` 读起来像常量，也少改一百多处调用。
 */
data class Palette(
    val dark: Boolean,
    val Bg: Color,
    val Surface: Color,
    val Surface2: Color,
    val Line: Color,
    val Text: Color,
    val Dim: Color,
    val Primary: Color,
    val PrimaryDeep: Color,
    val OnPrimary: Color,
    val Mint: Color,
    val Amber: Color,
    val Rose: Color,
    /** 底部导航栏底色（比卡片再深/浅一档，压住内容）。 */
    val Bar: Color,
    /** 头部渐变的第二个色标。 */
    val Glow: Color,
    /** 图标取不到时的占位底色，按包名哈希取一个。 */
    val IconTints: List<Color>,
    val IconLetter: Color,
)

val DarkPalette = Palette(
    dark = true,
    Bg = Color(0xFF08080D),
    Surface = Color(0xFF101017),
    Surface2 = Color(0xFF171720),
    Line = Color(0xFF262633),
    Text = Color(0xFFEFEDF7),
    Dim = Color(0xFF9A97AC),
    Primary = Color(0xFF9B8CFF),
    PrimaryDeep = Color(0xFF6E5CF5),
    OnPrimary = Color(0xFF140C33),
    Mint = Color(0xFF3EE0B5),
    Amber = Color(0xFFFFC46B),
    Rose = Color(0xFFFF6B8A),
    Bar = Color(0xFF0B0B11),
    Glow = Color(0xFF191332),
    IconTints = listOf(
        Color(0xFF3A2E6B), Color(0xFF1F4A44), Color(0xFF5A2E3E),
        Color(0xFF2E3E5A), Color(0xFF4A3A1F), Color(0xFF33234A),
    ),
    IconLetter = Color.White.copy(alpha = 0.85f),
)

/**
 * 浅色不是把深色反相：底是暖白偏紫，文字降到接近墨色，
 * 强调色压深一档保证白底上的对比度（Primary/Mint/Amber/Rose 都 ≥ 4.5:1）。
 */
val LightPalette = Palette(
    dark = false,
    Bg = Color(0xFFF5F4FA),
    Surface = Color(0xFFFFFFFF),
    Surface2 = Color(0xFFEFEDF7),
    Line = Color(0xFFDCD8EA),
    Text = Color(0xFF17151F),
    Dim = Color(0xFF5F5B70),
    Primary = Color(0xFF5B45C8),
    PrimaryDeep = Color(0xFF4A36B0),
    OnPrimary = Color(0xFFFFFFFF),
    Mint = Color(0xFF0C8064),
    Amber = Color(0xFFA06400),
    Rose = Color(0xFFBE2947),
    Bar = Color(0xFFFFFFFF),
    Glow = Color(0xFFE9E3FF),
    IconTints = listOf(
        Color(0xFFE3DDFF), Color(0xFFD3F1E7), Color(0xFFF9DFE6),
        Color(0xFFDCE8F8), Color(0xFFFAEBD3), Color(0xFFE8DBF5),
    ),
    IconLetter = Color(0xFF2A2440),
)

private val LocalPalette = staticCompositionLocalOf { DarkPalette }

/** 页面里统一从这里取色：`MC.Text`、`MC.Surface`……随主题变。 */
val MC: Palette
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current

private fun Palette.toColorScheme() = if (dark) {
    darkColorScheme(
        primary = Primary,
        onPrimary = OnPrimary,
        primaryContainer = Color(0xFF2A2260),
        onPrimaryContainer = Color(0xFFE7E1FF),
        secondary = Mint,
        onSecondary = Color(0xFF04231B),
        tertiary = Amber,
        background = Bg,
        onBackground = Text,
        surface = Surface,
        onSurface = Text,
        surfaceVariant = Surface2,
        onSurfaceVariant = Dim,
        surfaceContainer = Surface,
        outline = Line,
        error = Rose,
    )
} else {
    lightColorScheme(
        primary = Primary,
        onPrimary = OnPrimary,
        primaryContainer = Color(0xFFE7E1FF),
        onPrimaryContainer = Color(0xFF1B1340),
        secondary = Mint,
        onSecondary = Color(0xFFFFFFFF),
        tertiary = Amber,
        background = Bg,
        onBackground = Text,
        surface = Surface,
        onSurface = Text,
        surfaceVariant = Surface2,
        onSurfaceVariant = Dim,
        surfaceContainer = Surface,
        outline = Line,
        error = Rose,
    )
}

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
fun MingChaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette

    // 边到边之后状态栏图标是浮在内容上的，浅色底必须换成深色图标，否则看不见。
    val view = LocalView.current
    if (!view.isInEditMode) {
        val window = view.context.findActivity()?.window
        if (window != null) {
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !palette.dark
                    isAppearanceLightNavigationBars = !palette.dark
                }
            }
        }
    }

    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = palette.toColorScheme(), typography = AppTypography, content = content)
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** 外观偏好：默认跟随系统，也可以手动钉死在深色 / 浅色。 */
enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    DARK("dark", "深色"),
    LIGHT("light", "浅色"),
    ;

    companion object {
        fun of(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

object ThemePref {
    private const val FILE = "mingcha"
    private const val KEY = "theme_mode"

    fun read(context: Context): ThemeMode {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return ThemeMode.of(prefs.getString(KEY, null))
    }

    fun write(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, mode.key)
            .apply()
    }
}
