package ir.nava.player.data

import android.net.Uri

/** A song found on the device. */
data class AudioTrack(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val folder: String,
    val dateAdded: Long,
    val mimeType: String,
    /** Track number from the file tag; 0 when the file has none. */
    val trackNumber: Int = 0,
    /** Release year from the tag; 0 when unknown. */
    val year: Int = 0,
    val genre: String = "",
    val fileName: String = "",
    /** Path of a cover the user picked, which wins over the album artwork. */
    val customArtwork: String? = null
) {
    val artworkUri: Uri
        get() = customArtwork?.let { Uri.parse("file://$it") }
            ?: Uri.parse("content://media/external/audio/albumart/$albumId")
}

/** A video found on the device. */
data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val folder: String,
    val dateAdded: Long
)

/** One of the user's playlists. */
data class Playlist(
    val name: String,
    val trackIds: List<Long>
)

enum class SortOrder(val label: String) {
    TITLE("عنوان"),
    ARTIST("خواننده"),
    ALBUM("آلبوم"),
    TRACK("شماره ترک"),
    YEAR("سال"),
    GENRE("ژانر"),
    FILE_NAME("نام فایل"),
    NEWEST("تازه‌ترین"),
    DURATION("مدت زمان")
}

/** A direct media link the user typed in the built-in browser. */
data class LinkEntry(
    val url: String,
    val title: String,
    val kind: String
) {
    val isAudio: Boolean get() = kind == KIND_AUDIO

    val kindLabel: String
        get() = when (kind) {
            KIND_AUDIO -> "صدا"
            KIND_HLS -> "HLS"
            KIND_DASH -> "DASH"
            else -> "ویدیو"
        }

    companion object {
        const val KIND_AUDIO = "audio"
        const val KIND_VIDEO = "video"
        const val KIND_HLS = "hls"
        const val KIND_DASH = "dash"

        private val audioExtensions = setOf(
            "mp3", "m4a", "aac", "flac", "wav", "ogg", "oga", "opus", "amr", "wma", "mka", "weba"
        )

        fun detectKind(rawUrl: String): String {
            val path = rawUrl.substringBefore('?').substringBefore('#').lowercase()
            val ext = path.substringAfterLast('.', "")
            return when {
                ext == "m3u8" || path.contains(".m3u8") -> KIND_HLS
                ext == "mpd" || path.contains(".mpd") -> KIND_DASH
                ext in audioExtensions -> KIND_AUDIO
                else -> KIND_VIDEO
            }
        }

        fun titleFor(rawUrl: String): String {
            val path = rawUrl.substringBefore('?').substringBefore('#')
            val name = path.substringAfterLast('/').trim()
            val clean = java.net.URLDecoder.decode(name, "UTF-8").ifBlank { rawUrl }
            return clean
        }
    }
}
