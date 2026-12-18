package ir.nava.player.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes tags back into the media files through MediaStore.
 *
 * The values are the ones Android exposes for every audio row, so the change
 * also shows up in other players and in the system file browser. On Android
 * 11+ the system asks the user for permission once per batch; nothing is
 * written silently.
 */
object TagWriter {

    data class Tags(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val trackNumber: Int? = null,
        val year: Int? = null,
        val genre: String? = null
    ) {
        val isEmpty: Boolean
            get() = title == null && artist == null && album == null &&
                trackNumber == null && year == null && genre == null
    }

    fun values(tags: Tags): ContentValues {
        val values = ContentValues()
        tags.title?.let { values.put(MediaStore.Audio.Media.TITLE, it) }
        tags.artist?.let { values.put(MediaStore.Audio.Media.ARTIST, it) }
        tags.album?.let { values.put(MediaStore.Audio.Media.ALBUM, it) }
        tags.trackNumber?.let { values.put(MediaStore.Audio.Media.TRACK, it) }
        tags.year?.let { values.put(MediaStore.Audio.Media.YEAR, it) }
        // The GENRE column only exists from Android 11; putting it in an
        // update on older phones makes the whole row fail, so tags would
        // silently not be saved there.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tags.genre?.let { values.put(MediaStore.Audio.Media.GENRE, it) }
        }
        return values
    }

    /** Applies [tags] to every uri in [uris]. Returns how many rows changed. */
    suspend fun apply(
        context: Context,
        uris: List<Uri>,
        tags: Tags
    ): Int = withContext(Dispatchers.IO) {
        val values = values(tags)
        if (values.size() == 0) return@withContext 0
        var changed = 0
        uris.forEach { uri ->
            val ok = runCatching {
                context.contentResolver.update(uri, values, null, null)
            }.getOrDefault(0)
            if (ok > 0) changed++
        }
        changed
    }

    /**
     * Gives each uri a consecutive track number starting at [start], so
     * car stereos and TVs that sort by track tag play them in this order.
     */
    suspend fun numberSequentially(
        context: Context,
        uris: List<Uri>,
        start: Int = 1
    ): Int = withContext(Dispatchers.IO) {
        var changed = 0
        uris.forEachIndexed { index, uri ->
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.TRACK, start + index)
            }
            val ok = runCatching {
                context.contentResolver.update(uri, values, null, null)
            }.getOrDefault(0)
            if (ok > 0) changed++
        }
        changed
    }

    /** True when the platform requires the user to approve the write first. */
    fun needsApproval(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
}
