package ir.nava.player.ui.components

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream

/**
 * Reads the lyrics that are stored inside an audio file.
 *
 * Android's [android.media.MediaMetadataRetriever] does not expose the
 * lyrics field, so the two common containers are parsed directly: the ID3
 * `USLT` frame used by MP3 files, and the `LYRICS` / `UNSYNCEDLYRICS`
 * comment used by FLAC and OGG.
 */
object LyricsReader {

    /** Files are only scanned up to this size; lyrics live near the start. */
    private const val MAX_BYTES = 2_000_000

    fun read(context: Context, uri: Uri): String? {
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                var total = 0
                while (total < MAX_BYTES) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    out.write(chunk, 0, read)
                    total += read
                }
                out.toByteArray()
            }
        }.getOrNull() ?: return null

        return readId3(bytes) ?: readVorbis(bytes)
    }

    /* ---------------- ID3v2 ---------------- */

    private fun readId3(b: ByteArray): String? {
        if (b.size < 10) return null
        if (b[0] != 'I'.code.toByte() || b[1] != 'D'.code.toByte() || b[2] != '3'.code.toByte()) {
            return null
        }
        val major = b[3].toInt() and 0xFF
        if (major !in 2..4) return null
        val flags = b[5].toInt() and 0xFF
        val tagSize = syncSafe(b, 6)
        var pos = 10

        // Skip the extended header when present.
        if (flags and 0x40 != 0 && major >= 3 && pos + 4 <= b.size) {
            val extSize = if (major == 4) syncSafe(b, pos) else be32(b, pos)
            pos += if (major == 4) extSize else extSize + 4
        }

        val end = minOf(b.size, 10 + tagSize)
        while (pos + 6 <= end) {
            val id: String
            val frameSize: Int
            val headerSize: Int
            if (major == 2) {
                id = String(b, pos, 3, Charsets.ISO_8859_1)
                frameSize = be24(b, pos + 3)
                headerSize = 6
            } else {
                id = String(b, pos, 4, Charsets.ISO_8859_1)
                frameSize = if (major == 4) syncSafe(b, pos + 4) else be32(b, pos + 4)
                headerSize = 10
            }
            if (id.isEmpty() || id[0] == '\u0000') break
            if (frameSize <= 0 || pos + headerSize + frameSize > end) break
            if (id == "USLT" || id == "ULT") {
                return decodeUslt(b, pos + headerSize, frameSize)
            }
            pos += headerSize + frameSize
        }
        return null
    }

    private fun decodeUslt(b: ByteArray, start: Int, size: Int): String? {
        if (size < 4 || start + size > b.size) return null
        val encoding = b[start].toInt() and 0xFF
        var pos = start + 4 // encoding byte + 3-byte language code
        val end = start + size
        val charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            else -> Charsets.UTF_8
        }

        // Skip the short content descriptor, which is NUL terminated.
        if (encoding == 1 || encoding == 2) {
            while (pos + 1 < end) {
                if (b[pos] == 0.toByte() && b[pos + 1] == 0.toByte()) {
                    pos += 2
                    break
                }
                pos += 2
            }
        } else {
            while (pos < end && b[pos] != 0.toByte()) pos++
            pos++
        }
        if (pos >= end) return null

        return String(b, pos, end - pos, charset)
            .trim('\u0000', '﻿', '\r', '\n', ' ')
            .takeIf { it.isNotEmpty() }
    }

    /* ---------------- Vorbis comments ---------------- */

    private fun readVorbis(b: ByteArray): String? {
        for (key in listOf("LYRICS=", "UNSYNCEDLYRICS=", "UNSYNCED LYRICS=")) {
            val needle = key.toByteArray(Charsets.ISO_8859_1)
            val index = indexOf(b, needle)
            if (index < 0) continue
            var end = index + needle.size
            while (end < b.size && b[end] != 0.toByte()) end++
            val value = String(
                b, index + needle.size, end - (index + needle.size), Charsets.UTF_8
            ).trim()
            if (value.isNotEmpty()) return value
        }
        return null
    }

    /* ---------------- byte helpers ---------------- */

    private fun syncSafe(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0x7F) shl 21) or
            ((b[at + 1].toInt() and 0x7F) shl 14) or
            ((b[at + 2].toInt() and 0x7F) shl 7) or
            (b[at + 3].toInt() and 0x7F)

    private fun be32(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or
            ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or
            (b[at + 3].toInt() and 0xFF)

    private fun be24(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 16) or
            ((b[at + 1].toInt() and 0xFF) shl 8) or
            (b[at + 2].toInt() and 0xFF)

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
