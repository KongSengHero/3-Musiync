package io.musiync.app.data

import io.musiync.app.data.lyrics.lyricLinesOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlainLyricsTest {
    @Test
    fun plainTextBecomesUntimedLinesWithOneBlankBetweenVerses() {
        val lines = lyricLinesOf("\n\nFirst line\nSecond line\n\n\n\nThird line\n\n")
        assertEquals(listOf("First line", "Second line", "", "Third line"), lines.map { it.text })
        assertTrue(lines.all { it.timeMs == 0L })
    }

    @Test
    fun lrcKeepsItsTiming() {
        val lines = lyricLinesOf("[00:01.00]one\n[00:05.50]two")
        assertEquals(listOf(1_000L, 5_500L), lines.filter { it.text.isNotEmpty() }.map { it.timeMs })
    }

    @Test
    fun nothingGivesNothing() {
        assertTrue(lyricLinesOf("  \n \n").isEmpty())
    }
}
