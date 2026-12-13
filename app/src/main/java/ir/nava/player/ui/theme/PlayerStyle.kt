package ir.nava.player.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Visual skins for the full-screen music player. Each one changes the
 * backdrop, the cover treatment and the shape of the controls, the way
 * MIUI-style player themes do.
 */
enum class PlayerStyle(
    val id: Int,
    val label: String,
    val description: String
) {
    GLOW(0, "نورانی", "کاور گرد با هالهٔ نرم و پس‌زمینهٔ رنگارنگ"),
    VINYL(1, "وینیل", "کاور به شکل صفحهٔ گرام با پس‌زمینهٔ تیره"),
    CASSETTE(2, "نوار کاست", "قاب کاست با نوار رنگی وسط و کنترل‌های ساده"),
    COMPACT(3, "CD", "کاور دایره‌ای براق با حلقهٔ نور و فضای تیره");

    companion object {
        fun fromId(id: Int): PlayerStyle =
            entries.firstOrNull { it.id == id } ?: GLOW
    }
}

/** Shape and size details the player needs for a given skin. */
data class PlayerLayout(
    val coverWidthFraction: Float,
    val coverCorner: Dp,
    val circularCover: Boolean,
    val blurBackground: Boolean,
    val scrimAlpha: Float,
    val showVinylRings: Boolean,
    val showCassetteFrame: Boolean
)

fun layoutFor(style: PlayerStyle): PlayerLayout = when (style) {
    PlayerStyle.GLOW -> PlayerLayout(
        coverWidthFraction = 0.76f,
        coverCorner = 26.dp,
        circularCover = false,
        blurBackground = true,
        scrimAlpha = 0.45f,
        showVinylRings = false,
        showCassetteFrame = false
    )
    PlayerStyle.VINYL -> PlayerLayout(
        coverWidthFraction = 0.72f,
        coverCorner = 50.dp,
        circularCover = true,
        blurBackground = false,
        scrimAlpha = 0.72f,
        showVinylRings = true,
        showCassetteFrame = false
    )
    PlayerStyle.CASSETTE -> PlayerLayout(
        coverWidthFraction = 0.78f,
        coverCorner = 18.dp,
        circularCover = false,
        blurBackground = false,
        scrimAlpha = 0.6f,
        showVinylRings = false,
        showCassetteFrame = true
    )
    PlayerStyle.COMPACT -> PlayerLayout(
        coverWidthFraction = 0.66f,
        coverCorner = 50.dp,
        circularCover = true,
        blurBackground = true,
        scrimAlpha = 0.8f,
        showVinylRings = false,
        showCassetteFrame = false
    )
}

/** Deep backdrop used by the dark skins. */
fun darkBackdrop(): Brush = Brush.verticalGradient(
    listOf(Color(0xFF14161C), Color(0xFF0A0C10), Color(0xFF050608))
)

/** Backdrop for the cassette skin: soft charcoal with a warm bottom. */
fun cassetteBackdrop(): Brush = Brush.verticalGradient(
    listOf(Color(0xFF1B1D22), Color(0xFF15171C), Color(0xFF101216))
)

/** Backdrop for the bright glow skin, tinted by the current accent. */
fun glowBackdrop(accent: Color, background: Color): Brush = Brush.verticalGradient(
    listOf(accent.copy(alpha = 0.30f), background, background)
)

fun backdropFor(
    style: PlayerStyle,
    accent: Color,
    background: Color
): Brush = when (style) {
    PlayerStyle.GLOW -> glowBackdrop(accent, background)
    PlayerStyle.VINYL, PlayerStyle.COMPACT -> darkBackdrop()
    PlayerStyle.CASSETTE -> cassetteBackdrop()
}
