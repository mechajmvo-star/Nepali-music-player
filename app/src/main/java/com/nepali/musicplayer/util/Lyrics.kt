package com.nepali.musicplayer.util

/** One line of lyrics. [timeMs] is null for plain (untimed) text. */
data class LyricLine(val timeMs: Long?, val text: String)

object LrcParser {

    // [mm:ss], [mm:ss.xx] or [mm:ss.xxx]; some files use ':' before the fraction.
    private val TIMESTAMP = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    /**
     * Parses LRC-style timed lyrics. Lines without timestamps are kept as plain text.
     * Returns timed lines sorted by time, or the plain lines in file order.
     */
    fun parse(raw: String): List<LyricLine> {
        val timed = mutableListOf<LyricLine>()
        val plain = mutableListOf<LyricLine>()

        raw.lineSequence().forEach { line ->
            val matches = TIMESTAMP.findAll(line).toList()
            val text = line.replace(TIMESTAMP, "").trim()
            if (matches.isEmpty()) {
                if (text.isNotEmpty()) plain += LyricLine(null, text)
            } else {
                matches.forEach { m ->
                    val minutes = m.groupValues[1].toLong()
                    val seconds = m.groupValues[2].toLong()
                    val fraction = m.groupValues[3]
                    val millis = when (fraction.length) {
                        0 -> 0L
                        1 -> fraction.toLong() * 100
                        2 -> fraction.toLong() * 10
                        else -> fraction.toLong()
                    }
                    timed += LyricLine(minutes * 60_000 + seconds * 1000 + millis, text)
                }
            }
        }

        return if (timed.isNotEmpty()) timed.sortedBy { it.timeMs } else plain
    }

    /** Index of the line that should be highlighted at [positionMs], or -1 before the first line. */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var active = -1
        for (i in lines.indices) {
            val t = lines[i].timeMs ?: return -1
            if (t <= positionMs) active = i else break
        }
        return active
    }
}
