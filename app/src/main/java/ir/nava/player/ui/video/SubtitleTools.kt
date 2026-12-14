package ir.nava.player.ui.video

import android.content.Context
import android.net.Uri
import java.io.File
import java.nio.charset.Charset

/**
 * External subtitle helpers.
 *
 * Media3 only reads UTF-8 subtitle files, while many Persian subtitles are
 * saved in Windows-1256. Picking a subtitle therefore re-encodes it into a
 * UTF-8 copy in the app cache; the same copy is regenerated when the user
 * shifts the subtitle timing, because the renderer has no offset option.
 */
object SubtitleTools {

    /** Charsets offered in the player, most useful first. */
    val charsets = listOf(
        "UTF-8" to "یوتی‌اف ۸",
        "windows-1256" to "ویندوز ۱۲۵۶ (فارسی)",
        "windows-1252" to "ویندوز ۱۲۵۲",
        "UTF-16" to "یوتی‌اف ۱۶"
    )

    fun charsetOf(name: String): Charset =
        runCatching { Charset.forName(name) }.getOrDefault(Charsets.UTF_8)

    /**
     * Reads [uri] with [charset] and writes a UTF-8 `.srt` into the cache,
     * shifting every cue by [shiftMs]. Returns null when the file cannot be
     * read or contains no subtitle text at all.
     */
    /** Reads [uri] as text with [charsetName], used before AI translation. */
    fun readText(context: Context, uri: Uri, charsetName: String): String? {
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return null
        return runCatching { String(raw, charsetOf(charsetName)).removePrefix("\uFEFF") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    fun prepare(
        context: Context,
        uri: Uri,
        charsetName: String,
        shiftMs: Long
    ): File? {
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return null

        val text = runCatching { String(raw, charsetOf(charsetName)) }
            .getOrNull()
            ?.removePrefix("﻿")
            ?: return null
        if (text.isBlank()) return null

        val body = if (shiftMs == 0L) text else shift(text, shiftMs)
        val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
        // Each render gets its own file: the player may still be reading the
        // previous one while a new shift is generated.
        val target = File(dir, "sub_${System.currentTimeMillis()}.srt")
        val ok = runCatching { target.writeText(body, Charsets.UTF_8) }.isSuccess
        if (!ok) return null
        dir.listFiles()?.forEach { old ->
            if (old.name != target.name) runCatching { old.delete() }
        }
        return target
    }

    private val timeLine = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
    )

    /** Moves every cue in an SRT by [shiftMs], clamping at zero. */
    fun shift(text: String, shiftMs: Long): String {
        if (shiftMs == 0L) return text
        return text.lineSequence().joinToString("\n") { line ->
            val match = timeLine.find(line)
            if (match == null) {
                line
            } else {
                val start = toMs(match, 1) + shiftMs
                val end = toMs(match, 5) + shiftMs
                val safeStart = start.coerceAtLeast(0L)
                val safeEnd = (end.coerceAtLeast(safeStart + 300L))
                line.replaceRange(
                    match.range,
                    "${format(safeStart)} --> ${format(safeEnd)}"
                )
            }
        }
    }

    private fun toMs(match: MatchResult, group: Int): Long {
        val h = match.groupValues[group].toLong()
        val m = match.groupValues[group + 1].toLong()
        val s = match.groupValues[group + 2].toLong()
        val ms = match.groupValues[group + 3].padEnd(3, '0').take(3).toLong()
        return ((h * 60 + m) * 60 + s) * 1000L + ms
    }

    private fun format(ms: Long): String {
        val total = ms.coerceAtLeast(0L)
        val h = total / 3_600_000L
        val m = (total % 3_600_000L) / 60_000L
        val s = (total % 60_000L) / 1000L
        val milli = total % 1000L
        return "%02d:%02d:%02d,%03d".format(h, m, s, milli)
    }
}
