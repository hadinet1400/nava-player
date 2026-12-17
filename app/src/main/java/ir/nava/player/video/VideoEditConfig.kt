package ir.nava.player.video

import android.graphics.Color
import androidx.media3.common.MimeTypes

/** Colour presets offered in the video editor. */
enum class VideoFilter(val label: String) {
    NONE("بدون فیلتر"),
    VIVID("پررنگ"),
    WARM("گرم"),
    COOL("سرد"),
    MONO("سیاه و سفید"),
    CONTRAST("کنتراست بالا"),
    SOFT("نرم و کم‌کنتراست"),
    SEPIA("سپیا"),
    FADED("رنگ‌پریده");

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
 * Output container/codec for the edited video. Every option is a real file
 * the phone can write itself; H.264/H.265 files are MP4 and the last one is
 * 3GP for very small files.
 */
enum class VideoOutputFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val videoMimeType: String,
    val hint: String
) {
    MP4_H264(
        label = "MP4 · H.264",
        extension = "mp4",
        mimeType = "video/mp4",
        videoMimeType = MimeTypes.VIDEO_H264,
        hint = "رایج‌ترین فرمت است و روی همهٔ گوشی‌ها و برنامه‌ها باز می‌شود."
    ),
    MP4_HEVC(
        label = "MP4 · H.265",
        extension = "mp4",
        mimeType = "video/mp4",
        videoMimeType = MimeTypes.VIDEO_H265,
        hint = "حجم فایل کم‌تر می‌شود؛ اگر گوشی رمزگذار H.265 نداشته باشد خودکار H.264 استفاده می‌شود."
    ),
    THREE_GP(
        label = "3GP · H.264",
        extension = "3gp",
        mimeType = "video/3gpp",
        videoMimeType = MimeTypes.VIDEO_H264,
        hint = "فایل سبک‌تر برای ارسال و گوشی‌های قدیمی‌تر."
    );

    companion object {
        fun fromId(id: String?): VideoOutputFormat =
            entries.firstOrNull { it.name == id } ?: MP4_H264
    }
}

/**
 * Output quality of the exported video: a real named quality with its own
 * resolution and bitrate. AUTO keeps the source resolution and lets the phone
 * choose the bitrate.
 */
enum class VideoQuality(val label: String, val bitrate: Int, val height: Int) {
    AUTO("اصلی (خودکار)", 0, 0),
    P480("480p", 3_000_000, 480),
    P720("720p HD", 6_000_000, 720),
    P1080("1080p Full HD", 12_000_000, 1080),
    P1440("1440p 2K", 24_000_000, 1440),
    P2160("2160p 4K", 48_000_000, 2160);

    val hint: String
        get() = when (this) {
            AUTO -> "همان اندازه و کیفیت ویدیوی اصلی؛ گوشی بهترین بیت‌ریت مناسب را انتخاب می‌کند."
            P480 -> "کیفیت 480p و بیت‌ریت حدود ۳ مگابیت بر ثانیه؛ فایل سبک برای ارسال سریع."
            P720 -> "کیفیت 720p (HD) و بیت‌ریت حدود ۶ مگابیت بر ثانیه؛ مناسب شبکه‌های اجتماعی."
            P1080 -> "کیفیت 1080p (Full HD) و بیت‌ریت حدود ۱۲ مگابیت بر ثانیه؛ تصویر شارپ و واضح."
            P1440 -> "کیفیت 1440p (2K) و بیت‌ریت حدود ۲۴ مگابیت بر ثانیه؛ برای نمایش روی صفحه‌های بزرگ."
            P2160 -> "کیفیت 2160p (4K) و بیت‌ریت حدود ۴۸ مگابیت بر ثانیه؛ بالاترین کیفیت ممکن."
        }

    companion object {
        fun fromId(id: String?): VideoQuality =
            entries.firstOrNull { it.name == id } ?: AUTO

        /** The matching quality for a chosen output height, or AUTO. */
        fun fromHeight(height: Int?): VideoQuality {
            if (height == null) return AUTO
            return entries.firstOrNull { it.height == height } ?: AUTO
        }
    }
}

/** File format when only the soundtrack is exported. */
enum class AudioOnlyFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val lossless: Boolean = false
) {
    M4A("M4A", "m4a", "audio/mp4"),
    MP3("MP3", "mp3", "audio/mpeg"),
    WAV("WAV", "wav", "audio/wav", lossless = true);

    companion object {
        fun fromId(id: String?): AudioOnlyFormat =
            entries.firstOrNull { it.name == id } ?: M4A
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
    val flipVertical: Boolean = false,
    /** Output aspect ratio (width / height), or null to keep the source one. */
    val aspectRatio: Float? = null,
    /** Output height in pixels, or null to keep the source resolution. */
    val targetHeight: Int? = null,
    val filter: VideoFilter = VideoFilter.NONE,
    /** Output file format and video codec. */
    val format: VideoOutputFormat = VideoOutputFormat.MP4_H264,
    /** Video bitrate preset. */
    val quality: VideoQuality = VideoQuality.AUTO,
    /** Audio track bitrate in kbps, or 0 to let the phone choose. */
    val audioBitrateKbps: Int = 0,
    val mute: Boolean = false,
    val volume: Float = 1f,
    val caption: String? = null,
    val captionPosition: TextPosition = TextPosition.BOTTOM,
    /** Free position of the caption, 0..1 from the top-left corner of the frame. */
    val captionX: Float = 0.5f,
    val captionY: Float = 0.85f,
    val captionScale: Float = 1f,
    val captionColor: Int = Color.WHITE,
    /** Keep only the soundtrack and throw the picture away. */
    val audioOnly: Boolean = false,
    /** File format used when [audioOnly] is on. */
    val audioFormat: AudioOnlyFormat = AudioOnlyFormat.M4A,
    /** A second clip appended to the end of the first one. */
    val appendUri: android.net.Uri? = null,
    /** Fine colour tuning on top of the filter: lightness (-50..50). */
    val brightness: Float = 0f,
    /** Saturation adjustment (-100..100). */
    val saturation: Float = 0f,
    /** Hue rotation in degrees (-45..45). */
    val hue: Float = 0f,
    /** Contrast boost or cut (-100..100). */
    val contrast: Float = 0f,
    /** Warm (positive) or cool (negative) colour temperature (-100..100). */
    val warmth: Float = 0f,
    /** A second, sticker-like text placed on the video. */
    val sticker: String? = null,
    val stickerPosition: TextPosition = TextPosition.TOP,
    /** Free position of the sticker, 0..1 from the top-left corner. */
    val stickerX: Float = 0.5f,
    val stickerY: Float = 0.15f,
    val stickerScale: Float = 1.2f,
    val stickerColor: Int = Color.parseColor("#FFD54F"),
    /** An image shown at the very start of the video, before the clip. */
    val introImageUri: android.net.Uri? = null,
    /** How many milliseconds the intro image stays on screen. */
    val introDurationMs: Long = 1500L,
    /** Background music mixed over the clip's own sound. */
    val bgMusicUri: android.net.Uri? = null,
    val bgMusicVolume: Float = 0.4f,
    val bgMusicLoop: Boolean = true,
    /** Pitch shift in semitones (-12..12), independent of the clip speed. */
    val pitchSemitones: Float = 0f
)
