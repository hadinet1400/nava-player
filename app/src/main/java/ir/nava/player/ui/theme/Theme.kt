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
    /** Fresh teal used for accents and the small section bars. */
    val Teal = Color(0xFF0E9F9F)
    val TealLight = Color(0xFF2DD4BF)
    val Blue = Color(0xFF2F6FED)
    val Indigo = Color(0xFF4F46E5)
    val Purple = Color(0xFF8B5CF6)

    // Legacy aliases kept so existing screens keep compiling.
    val Violet = Color(0xFF0E9F9F)
    val VioletDeep = Color(0xFF0E9F9F)
    val Cyan = Color(0xFF2F6FED)
    val Pink = Color(0xFF8B5CF6)

    val Bg = Color(0xFFF2F5FA)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceHigh = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFF101828)
    val TextMuted = Color(0xFF667085)
    val Outline = Color(0xFFDCE4EF)
}

/** Teal → blue gradient used on primary buttons and the play button. */
val NavaAurora = Brush.linearGradient(
    listOf(NavaColors.Teal, NavaColors.Blue)
)

/** Soft gradient for decorative surfaces. */
val NavaSoftGradient = Brush.linearGradient(
    listOf(Color(0xFFE6FBF8), Color(0xFFE8F0FF))
)

private val LightScheme = lightColorScheme(
    primary = NavaColors.Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F5F2),
    onPrimaryContainer = Color(0xFF063C3B),
    secondary = NavaColors.Blue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8FF),
    onSecondaryContainer = Color(0xFF0B2A63),
    tertiary = NavaColors.Purple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE6FF),
    onTertiaryContainer = Color(0xFF2C1266),
    background = Color(0xFFF2F5FA),
    onBackground = Color(0xFF101828),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101828),
    surfaceVariant = Color(0xFFF4F7FC),
    onSurfaceVariant = Color(0xFF667085),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFF5F8FC),
    outline = Color(0xFFDCE4EF),
    outlineVariant = Color(0xFFEAF0F7),
    error = Color(0xFFDC2626),
    scrim = Color(0xCC0B1220)
)

private val DarkScheme = darkColorScheme(
    primary = NavaColors.TealLight,
    onPrimary = Color(0xFF04302F),
    primaryContainer = Color(0xFF0F3B3A),
    onPrimaryContainer = Color(0xFFC9FBF5),
    secondary = Color(0xFF7FB0FF),
    onSecondary = Color(0xFF0A2550),
    secondaryContainer = Color(0xFF14345F),
    onSecondaryContainer = Color(0xFFD7E6FF),
    tertiary = Color(0xFFC4B5FD),
    onTertiary = Color(0xFF2A1666),
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFE9EEF6),
    surface = Color(0xFF121821),
    onSurface = Color(0xFFE9EEF6),
    surfaceVariant = Color(0xFF1A222D),
    onSurfaceVariant = Color(0xFF9AA7BA),
    surfaceContainerLowest = Color(0xFF080C11),
    surfaceContainerLow = Color(0xFF0F141B),
    surfaceContainer = Color(0xFF121821),
    surfaceContainerHigh = Color(0xFF161E28),
    surfaceContainerHighest = Color(0xFF1D2632),
    outline = Color(0xFF2B3644),
    outlineVariant = Color(0xFF202A36),
    error = Color(0xFFF87171)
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
    themeMode: Int = LibraryStore.THEME_SYSTEM,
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
