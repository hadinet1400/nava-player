package ir.nava.player.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import java.util.Locale

/** A file or link another app sent to Nava through "Open with". */
data class IncomingMedia(
    val uri: Uri,
    val mimeType: String?,
    val token: Long
)

/** File extensions that are always treated as video. */
private val VIDEO_EXTENSIONS = setOf(
    "mp4", "m4v", "mkv", "webm", "mov", "avi", "flv", "ts", "m2ts", "mts",
    "wmv", "rm", "rmvb", "3gp", "mpg", "mpeg", "vob", "ogv", "divx"
)

/** File extensions that are always treated as audio. */
private val AUDIO_EXTENSIONS = setOf(
    "mp3", "m4a", "m4b", "aac", "flac", "wav", "ogg", "opus", "wma", "amr",
    "mid", "midi", "oga"
)

/** Reads the media URI from an ACTION_VIEW intent, if there is one. */
fun incomingMediaFrom(intent: Intent?): IncomingMedia? {
    if (intent == null) return null
    val action = intent.action ?: return null
    if (action != Intent.ACTION_VIEW) return null
    val uri = intent.data ?: return null
    val scheme = uri.scheme?.lowercase(Locale.ROOT)
    if (scheme != "content" && scheme != "file") return null
    return IncomingMedia(uri, intent.type, System.nanoTime())
}

/** Everything the player needs to know about an incoming file. */
data class IncomingInfo(
    val title: String,
    val isVideo: Boolean,
    val mimeType: String,
    val durationMs: Long
)

fun describeIncoming(context: Context, media: IncomingMedia): IncomingInfo {
    val resolver = context.contentResolver
    val type = media.mimeType?.takeIf { it.isNotBlank() && it != "*/*" }
        ?: runCatching { resolver.getType(media.uri) }.getOrNull()
        ?: ""
    val lowerType = type.lowercase(Locale.ROOT)

    var name: String? = null
    var duration = 0L
    runCatching {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
        resolver.query(media.uri, projection, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx)
            }
        }
    }
    runCatching {
        val projection = arrayOf(android.provider.MediaStore.MediaColumns.DURATION)
        resolver.query(media.uri, projection, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.DURATION)
                if (idx >= 0 && !c.isNull(idx)) duration = c.getLong(idx)
            }
        }
    }

    val segment = media.uri.lastPathSegment.orEmpty()
    val fallbackName = if (media.uri.scheme == "file") {
        media.uri.lastPathSegment?.substringAfterLast('/').orEmpty()
    } else {
        segment.substringAfterLast('/')
    }
    val fileName = name?.takeIf { it.isNotBlank() } ?: fallbackName.ifBlank { "فایل ناشناس" }
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val title = fileName.substringBeforeLast('.').ifBlank { fileName }

    val isVideo = when {
        lowerType.startsWith("video/") -> true
        lowerType.startsWith("audio/") -> false
        ext in VIDEO_EXTENSIONS -> true
        ext in AUDIO_EXTENSIONS -> false
        // Unknown type with no telling extension: check whether the file
        // that opens as a playable file has video tracks when we ask the
        // media retriever.
        else -> hasVideoTracks(context, media.uri)
    }

    val finalType = type.ifBlank {
        when {
            isVideo -> "video/*"
            else -> "audio/*"
        }
    }
    return IncomingInfo(title = title, isVideo = isVideo, mimeType = finalType, durationMs = duration)
}

private fun hasVideoTracks(context: Context, uri: Uri): Boolean {
    return runCatching {
        val retriever = android.media.MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val hasVideo = retriever.extractMetadata(
                android.media.MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO
            )
            hasVideo == "yes"
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrDefault(false)
}
