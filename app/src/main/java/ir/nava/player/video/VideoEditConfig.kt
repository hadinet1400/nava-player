package ir.nava.player.video

import android.graphics.Color

/** Colour presets offered in the video editor. */
enum class VideoFilter(val label: String) {
    NONE("بدون فیلتر"),
    VIVID("پررنگ"),
    WARM("گرم"),
    COOL("سرد"),
    MONO("سیاه و سفید"),
    CONTRAST("کنتراست بالا"),
    SOFT("نرم و کم‌کنتراست");

    companion object {
        fun fromId(id: Int): VideoFilter = entries.getOrElse(id) { NONE }
    }
}

/** Where the caption sits in the frame. */
enum class TextPosition(val label: String) {
    TOP("بالا"),
    MIDDLE("وسط"),
    BOTTOM("پایین");

    /** Vertical anchor in normalised device coordinates, +1 is the top edge. */
    val anchorY: Float
        get() = when (this) {
            TOP -> 0.78f
            MIDDLE -> 0f
            BOTTOM -> -0.78f
        }

    companion object {
        fun fromId(id: Int): TextPosition = entries.getOrElse(id) { BOTTOM }
    }
}

/**
 * Everything the user picked in the video editor. A default instance means
 * "keep the file as it is".
 */
data class VideoEditConfig(
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val speed: Float = 1f,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    /** Output aspect ratio (width / height), or null to keep the source one. */
    val aspectRatio: Float? = null,
    /** Output height in pixels, or null to keep the source resolution. */
    val targetHeight: Int? = null,
    val filter: VideoFilter = VideoFilter.NONE,
    val mute: Boolean = false,
    val volume: Float = 1f,
    val caption: String? = null,
    val captionPosition: TextPosition = TextPosition.BOTTOM,
    val captionScale: Float = 1f,
    val captionColor: Int = Color.WHITE,
    /** Keep only the soundtrack and throw the picture away. */
    val audioOnly: Boolean = false,
    /** When [audioOnly], encode the result as MP3 instead of M4A. */
    val audioMp3: Boolean = false,
    /** A second clip appended to the end of the first one. */
    val appendUri: android.net.Uri? = null
) {
    val clipDurationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)

    /** True when nothing would change, so exporting is pointless. */
    val isUntouched: Boolean
        get() = speed == 1f && rotationDegrees == 0f && !flipHorizontal &&
            aspectRatio == null && targetHeight == null && filter == VideoFilter.NONE &&
            !mute && volume == 1f && caption.isNullOrBlank() && !audioOnly && appendUri == null
}
