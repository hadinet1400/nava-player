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
    val mimeType: String
) {
    val artworkUri: Uri
        get() = Uri.parse("content://media/external/audio/albumart/$albumId")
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
    NEWEST("تازه‌ترین"),
    DURATION("مدت زمان")
}
