package ir.nava.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reads the device media library through MediaStore.
 * Everything stays on the phone; nothing is uploaded anywhere.
 */
object MediaStoreSource {

    private val ignoredFolders = setOf(
        "ringtones", "notifications", "alarms", "ui", "sounds"
    )

    @Suppress("DEPRECATION")
    suspend fun loadAudio(context: Context): List<AudioTrack> = withContext(Dispatchers.IO) {
        val out = ArrayList<AudioTrack>()
        val collection: Uri =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

        val projection = arrayListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        // The GENRE column only exists from Android 11; asking for it on an
        // older device makes the whole query fail.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Audio.Media.GENRE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            projection.add(MediaStore.Audio.Media.DATA)
        }

        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val args = arrayOf("5000")

        runCatching {
            context.contentResolver.query(
                collection, projection.toTypedArray(), selection, args,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val trackCol = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val yearCol = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    c.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else {
                    -1
                }
                val nameCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    c.getColumnIndex(MediaStore.Audio.Media.DATA)
                }

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val title = c.getString(titleCol)?.trim().orEmpty()
                    val artist = c.getString(artistCol)?.trim().orEmpty()
                    val album = c.getString(albumCol)?.trim().orEmpty()
                    val rawFolder = if (pathCol >= 0) c.getString(pathCol) else null
                    val folder = cleanFolder(rawFolder)
                    if (folder.lowercase() in ignoredFolders) continue

                    out.add(
                        AudioTrack(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            title = if (title.isEmpty()) "بدون عنوان" else title,
                            artist = if (artist.isEmpty() || artist == "<unknown>") "خواننده ناشناس" else artist,
                            album = if (album.isEmpty() || album == "<unknown>") "آلبوم ناشناس" else album,
                            albumId = c.getLong(albumIdCol),
                            durationMs = c.getLong(durCol),
                            folder = folder,
                            dateAdded = c.getLong(dateCol) * 1000L,
                            mimeType = c.getString(mimeCol).orEmpty(),
                            // MediaStore packs disc and track as disc*1000+track.
                            trackNumber = if (trackCol >= 0) c.getInt(trackCol) % 1000 else 0,
                            year = if (yearCol >= 0) c.getInt(yearCol) else 0,
                            genre = if (genreCol >= 0) c.getString(genreCol)?.trim().orEmpty()
                            else "",
                            fileName = if (nameCol >= 0) c.getString(nameCol).orEmpty() else ""
                        )
                    )
                }
            }
        }
        out
    }

    /**
     * Every file the phone classifies as video, plus the ones it does not:
     * many devices store AVI, FLV, WMV, RMVB or TS files as plain files, so
     * they never showed up in the video library before. Scanning by file
     * name covers them too.
     */
    private val videoExtensions = listOf(
        "mp4", "m4v", "mkv", "webm", "avi", "mov", "flv", "f4v", "ts", "m2ts", "mts",
        "3gp", "3g2", "ogv", "wmv", "asf", "rmvb", "rm", "vob", "mpg", "mpeg", "m2v",
        "divx", "dat", "mxf", "dv", "wtv"
    )

    @Suppress("DEPRECATION")
    suspend fun loadVideo(context: Context): List<VideoItem> = withContext(Dispatchers.IO) {
        val out = ArrayList<VideoItem>()
        val seenIds = HashSet<Long>()
        val seenNames = HashSet<String>()
        val collection: Uri =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }

        val projection = arrayListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Video.Media.RELATIVE_PATH)
        } else {
            projection.add(MediaStore.Video.Media.DATA)
        }

        runCatching {
            context.contentResolver.query(
                collection, projection.toTypedArray(), null, null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    c.getColumnIndex(MediaStore.Video.Media.DATA)
                }

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val rawTitle = c.getString(titleCol)?.trim().orEmpty()
                    val title = if (rawTitle.isEmpty()) "ویدیوی بدون نام" else rawTitle
                    seenIds.add(id)
                    seenNames.add(title.lowercase())
                    out.add(
                        VideoItem(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            title = title,
                            durationMs = c.getLong(durCol),
                            sizeBytes = c.getLong(sizeCol),
                            folder = cleanFolder(if (pathCol >= 0) c.getString(pathCol) else null),
                            dateAdded = c.getLong(dateCol) * 1000L
                        )
                    )
                }
            }
        }

        loadUntypedVideos(context, out, seenIds, seenNames)
        out.sortByDescending { it.dateAdded }
        out
    }

    /**
     * Finds video files the media scanner filed as "just a file", by name.
     * Failures are silent: on some Android versions this table is restricted.
     */
    @Suppress("DEPRECATION")
    private fun loadUntypedVideos(
        context: Context,
        out: MutableList<VideoItem>,
        seenIds: MutableSet<Long>,
        seenNames: MutableSet<String>
    ) {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_ADDED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Files.FileColumns.RELATIVE_PATH)
            projection.add(MediaStore.Files.FileColumns.DURATION)
        } else {
            projection.add(MediaStore.Files.FileColumns.DATA)
        }

        val selection = videoExtensions.joinToString(" OR ") {
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        }
        val args = videoExtensions.map { "%.$it" }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collection, projection.toTypedArray(), selection, args,
                "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                } else {
                    c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                }
                val durCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Files.FileColumns.DURATION)
                } else {
                    -1
                }

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    if (id in seenIds) continue
                    val fileName = c.getString(nameCol)?.trim().orEmpty()
                    if (fileName.isEmpty()) continue
                    val title = fileName.substringBeforeLast('.').ifBlank { fileName }
                    if (title.lowercase() in seenNames) continue
                    seenIds.add(id)
                    seenNames.add(title.lowercase())
                    out.add(
                        VideoItem(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            title = title,
                            durationMs = if (durCol >= 0) c.getLong(durCol) else 0L,
                            sizeBytes = c.getLong(sizeCol),
                            folder = cleanFolder(if (pathCol >= 0) c.getString(pathCol) else null),
                            dateAdded = c.getLong(dateCol) * 1000L
                        )
                    )
                }
            }
        }
    }

    private fun cleanFolder(raw: String?): String {
        if (raw.isNullOrBlank()) return "سایر"
        val trimmed = raw.trimEnd('/')
        val name = if (trimmed.contains('/')) {
            trimmed.substringAfterLast('/')
        } else {
            runCatching { File(trimmed).parentFile?.name }.getOrNull() ?: trimmed
        }
        return name.ifBlank { "سایر" }
    }
}
