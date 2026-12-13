package ir.nava.player.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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

/** One selectable colour identity for the whole app. */
data class NavaAccent(
    val id: String,
    val name: String,
    val primary: Color,
    val secondary: Color,
    val darkPrimary: Color,
    val darkSecondary: Color
)

val NavaAccents = listOf(
    NavaAccent(
        "blue", "آبی",
        Color(0xFF2F6FED), Color(0xFF0E9F9F),
        Color(0xFF7FB0FF), Color(0xFF2DD4BF)
    ),
    NavaAccent(
        "teal", "فیروزه‌ای",
        Color(0xFF0E9F9F), Color(0xFF2F6FED),
        Color(0xFF2DD4BF), Color(0xFF7FB0FF)
    ),
    NavaAccent(
        "purple", "بنفش",
        Color(0xFF7C4DFF), Color(0xFFE0457B),
        Color(0xFFC4B5FD), Color(0xFFF9A8D4)
    ),
    NavaAccent(
        "pink", "صورتی",
        Color(0xFFE0457B), Color(0xFF8B5CF6),
        Color(0xFFF9A8D4), Color(0xFFC4B5FD)
    ),
    NavaAccent(
        "green", "سبز",
        Color(0xFF12A150), Color(0xFF0E9F9F),
        Color(0xFF6EE7A8), Color(0xFF2DD4BF)
    ),
    NavaAccent(
        "orange", "نارنجی",
        Color(0xFFF07B24), Color(0xFFE0457B),
        Color(0xFFFDBA74), Color(0xFFF9A8D4)
    ),
    NavaAccent(
        "red", "قرمز",
        Color(0xFFDC3B3B), Color(0xFFF07B24),
        Color(0xFFFCA5A5), Color(0xFFFDBA74)
    )
)

fun accentById(id: String?): NavaAccent =
    NavaAccents.firstOrNull { it.id == id } ?: NavaAccents.first()

val LocalNavaAccent = staticCompositionLocalOf { NavaAccents.first() }

/** The accent gradient used on primary buttons and the play button. */
val LocalNavaGradient = staticCompositionLocalOf {
    Brush.linearGradient(listOf(NavaAccents.first().primary, NavaAccents.first().secondary))
}

/**
 * Text and icon colour for anything drawn on [LocalNavaGradient]. White only
 * works on saturated, dark accents; on the pale accents used in dark mode it
 * has to flip to near-black.
 */
val LocalOnNavaGradient = staticCompositionLocalOf { Color.White }

fun onGradientColor(accent: Color): Color =
    if (accent.luminance() > 0.30f) Color(0xFF0B0F14) else Color.White

/** Kept for callers that do not read the composition local. */
val NavaAurora: Brush
    get() = Brush.linearGradient(
        listOf(NavaAccents.first().primary, NavaAccents.first().secondary)
    )

val NavaSoftGradient = Brush.linearGradient(
    listOf(Color(0xFFE6FBF8), Color(0xFFE8F0FF))
)

private fun mix(base: Color, overlay: Color, amount: Float): Color = Color(
    red = base.red + (overlay.red - base.red) * amount,
    green = base.green + (overlay.green - base.green) * amount,
    blue = base.blue + (overlay.blue - base.blue) * amount,
    alpha = 1f
)

private fun lightScheme(accent: NavaAccent) = lightColorScheme(
    primary = accent.primary,
    onPrimary = Color.White,
    primaryContainer = mix(accent.primary, Color.White, 0.86f),
    onPrimaryContainer = mix(accent.primary, Color.Black, 0.55f),
    secondary = accent.secondary,
    onSecondary = Color.White,
    secondaryContainer = mix(accent.secondary, Color.White, 0.86f),
    onSecondaryContainer = mix(accent.secondary, Color.Black, 0.55f),
    tertiary = accent.secondary,
    onTertiary = Color.White,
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

private fun darkScheme(accent: NavaAccent) = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = mix(accent.darkPrimary, Color.Black, 0.82f),
    primaryContainer = mix(accent.darkPrimary, Color.Black, 0.74f),
    onPrimaryContainer = mix(accent.darkPrimary, Color.White, 0.72f),
    secondary = accent.darkSecondary,
    onSecondary = mix(accent.darkSecondary, Color.Black, 0.82f),
    secondaryContainer = mix(accent.darkSecondary, Color.Black, 0.74f),
    onSecondaryContainer = mix(accent.darkSecondary, Color.White, 0.72f),
    tertiary = accent.darkSecondary,
    onTertiary = Color(0xFF20113F),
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
    accentId: String = "blue",
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        LibraryStore.THEME_DARK -> true
        LibraryStore.THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val accent = accentById(accentId)
    val gradientStart = if (dark) accent.darkPrimary else accent.primary
    val gradient = Brush.linearGradient(
        listOf(
            gradientStart,
            if (dark) accent.darkSecondary else accent.secondary
        )
    )
    CompositionLocalProvider(
        LocalNavaAccent provides accent,
        LocalNavaGradient provides gradient,
        LocalOnNavaGradient provides onGradientColor(gradientStart)
    ) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme(accent) else lightScheme(accent),
            typography = NavaTypography,
            content = content
        )
    }
}
