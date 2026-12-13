package ir.nava.player.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ir.nava.player.R
import ir.nava.player.data.LibraryStore

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

object NavaColors {
    val Violet = Color(0xFFA78BFA)
    val VioletDeep = Color(0xFF7C5CFF)
    val Cyan = Color(0xFF22D3EE)
    val Pink = Color(0xFFF472B6)
    val Bg = Color(0xFF0B0D12)
    val Surface = Color(0xFF141821)
    val SurfaceHigh = Color(0xFF1C2230)
    val TextPrimary = Color(0xFFE9ECF5)
    val TextMuted = Color(0xFF9AA4B8)
    val Outline = Color(0xFF2A3242)
}

val NavaAurora = Brush.linearGradient(
    listOf(NavaColors.VioletDeep, NavaColors.Cyan)
)

private val DarkScheme = darkColorScheme(
    primary = NavaColors.Violet,
    onPrimary = Color(0xFF171027),
    primaryContainer = Color(0xFF2A2140),
    onPrimaryContainer = Color(0xFFE7DEFF),
    secondary = NavaColors.Cyan,
    onSecondary = Color(0xFF04212A),
    secondaryContainer = Color(0xFF123240),
    onSecondaryContainer = Color(0xFFC6F4FF),
    tertiary = NavaColors.Pink,
    background = NavaColors.Bg,
    onBackground = NavaColors.TextPrimary,
    surface = NavaColors.Surface,
    onSurface = NavaColors.TextPrimary,
    surfaceVariant = NavaColors.SurfaceHigh,
    onSurfaceVariant = NavaColors.TextMuted,
    surfaceContainer = NavaColors.Surface,
    surfaceContainerHigh = NavaColors.SurfaceHigh,
    surfaceContainerHighest = Color(0xFF232B3B),
    surfaceContainerLow = Color(0xFF10141C),
    surfaceContainerLowest = Color(0xFF080A0F),
    outline = NavaColors.Outline,
    outlineVariant = Color(0xFF1F2735),
    error = Color(0xFFF87171),
    scrim = Color(0xCC000000)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF6D4AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E0FF),
    onPrimaryContainer = Color(0xFF1B0B4D),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3F3FB),
    onSecondaryContainer = Color(0xFF00323D),
    tertiary = Color(0xFFDB2777),
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF12141A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF12141A),
    surfaceVariant = Color(0xFFECEEF5),
    onSurfaceVariant = Color(0xFF5A6273),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1F2F8),
    surfaceContainerHighest = Color(0xFFE7E9F2),
    surfaceContainerLow = Color(0xFFFAFAFD),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    outline = Color(0xFFD7DBE6),
    outlineVariant = Color(0xFFE4E7F0),
    error = Color(0xFFDC2626)
)

private val NavaTypography = Typography(
    displayLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 56.sp),
    displayMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 46.sp),
    headlineLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 26.sp),
    titleSmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp)
)

@Composable
fun NavaTheme(
    themeMode: Int = LibraryStore.THEME_DARK,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        LibraryStore.THEME_DARK -> true
        LibraryStore.THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = NavaTypography,
        content = content
    )
}
