package ir.nava.player.ui.components

/** One line of an LRC file, or a plain line without timing. */
data class LyricLine(val timeMs: Long?, val text: String)

/**
 * Parses plain text or LRC lyrics. Timestamps like `[01:23.45]` become the
 * line's start time so the player can highlight the line being sung.
 */
fun parseLyrics(raw: String): List<LyricLine> {
    val stamp = Regex("""^\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    return raw.lines()
        .map { line ->
            val match = stamp.find(line)
            if (match == null) {
                LyricLine(null, line.trim())
            } else {
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fraction = match.groupValues[3]
                val millis = if (fraction.isEmpty()) 0L else {
                    fraction.padEnd(3, '0').take(3).toLong()
                }
                LyricLine(
                    timeMs = (minutes * 60 + seconds) * 1000 + millis,
                    text = line.removeRange(match.range).trim()
                )
            }
        }
        .filterNot { it.timeMs == null && it.text.isBlank() }
        .filterNot { it.timeMs == null && it.text.startsWith("[") }
}

/** Index of the line that should be highlighted at [positionMs], or -1. */
fun activeLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.none { it.timeMs != null }) return -1
    return lines.indexOfLast { (it.timeMs ?: -1L) <= positionMs }
}
