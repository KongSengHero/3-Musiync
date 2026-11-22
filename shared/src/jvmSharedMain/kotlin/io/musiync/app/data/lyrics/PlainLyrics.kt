package io.musiync.app.data.lyrics

/**
 * Lyrics text as anyone might have it — an LRC with timestamps, or plain words
 * copied off a web page — as lines the lyrics panel can draw. Timed text keeps
 * its timing; plain text comes back untimed (every line at 0), which the panel
 * shows as a still page rather than a synced one. Empty when there are no words.
 */
fun lyricLinesOf(text: String): List<LyricLine> {
    val timed = LrcLib.parseLrc(text)
    if (timed.any { it.text.isNotBlank() }) return timed
    val trimmed = text.lineSequence().map { it.trim() }.toList()
        .dropWhile { it.isEmpty() }
        .dropLastWhile { it.isEmpty() }
    // One blank line between verses at most.
    val kept = ArrayList<String>()
    for (line in trimmed) {
        if (line.isEmpty() && kept.lastOrNull()?.isEmpty() == true) continue
        kept += line
    }
    return kept.map { LyricLine(0L, it) }
}
