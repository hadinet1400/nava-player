package ir.nava.player.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Visual skins for the full-screen music player. The user picks one in
 * settings and the player rearranges its cover, background and controls.
 */
enum class PlayerStyle(
    val id: Int,
    val label: String,
    val description: String
) {
    GLASS(0, "شیشه‌ای", "کاور گرد با پس‌زمینهٔ محو و کنترل‌های شیشه‌ای"),
    MINIMAL(1, "مینیمال", "کاور مربع، فضای خالی زیاد و کنترل‌های ساده"),
    CINEMATIC(2, "سینمایی", "کاور تمام‌عرض با سایهٔ تیره و کنترل‌های روی تصویر");

    companion object {
        fun fromId(id: Int): PlayerStyle =
            entries.firstOrNull { it.id == id } ?: GLASS
    }
}

/** Shape and size details the player needs for a given skin. */
data class PlayerLayout(
    val coverWidthFraction: Float,
    val coverCorner: Dp,
    val blurBackground: Boolean,
    val scrimAlpha: Float,
    val showGradientWash: Boolean
)

fun layoutFor(style: PlayerStyle): PlayerLayout = when (style) {
    PlayerStyle.GLASS -> PlayerLayout(
        coverWidthFraction = 0.76f,
        coverCorner = 26.dp,
        blurBackground = true,
        scrimAlpha = 0.45f,
        showGradientWash = true
    )
    PlayerStyle.MINIMAL -> PlayerLayout(
        coverWidthFraction = 0.66f,
        coverCorner = 8.dp,
        blurBackground = false,
        scrimAlpha = 0f,
        showGradientWash = false
    )
    PlayerStyle.CINEMATIC -> PlayerLayout(
        coverWidthFraction = 0.92f,
        coverCorner = 18.dp,
        blurBackground = true,
        scrimAlpha = 0.72f,
        showGradientWash = false
    )
}

/** Background brush for the cinematic skin, which reads like a movie poster. */
fun cinematicBackdrop(): Brush = Brush.verticalGradient(
    listOf(Color(0xFF11131A), Color(0xFF05070A), Color(0xFF000000))
)
