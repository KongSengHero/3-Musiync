package io.musiync.app.data.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PlayHistoryTest {
    private fun e(id: String, at: Long = 0L) = PlayHistory.Entry(videoId = id, title = id, artist = "a", playedAt = at)

    @Test fun newestFirst() = assertEquals(listOf("b", "a"), PlayHistory.add(listOf(e("a")), e("b")).map { it.videoId })

    @Test fun samePlayAgainIsOnePlay() {
        val list = listOf(e("a"))
        assertSame(list, PlayHistory.add(list, e("a", 5)))
    }

    @Test fun olderPlayMovesUp() =
        assertEquals(listOf("a", "c", "b"), PlayHistory.add(listOf(e("c"), e("a"), e("b")), e("a")).map { it.videoId })

    @Test fun capped() = assertEquals(500, PlayHistory.add((0 until 500).map { e("x$it") }, e("new")).size)
}
