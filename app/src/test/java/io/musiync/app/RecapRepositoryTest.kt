package io.musiync.app

import io.musiync.app.data.stats.NameEntry
import io.musiync.app.data.stats.StoredBucket
import io.musiync.app.data.stats.TrackEntry
import io.musiync.app.ui.recap.RecapRepository
import io.musiync.app.ui.recap.StatsRange
import org.junit.Assert.assertEquals
import org.junit.Test

class RecapRepositoryTest {

    @Test
    fun aMonthsBucketBecomesTheRecapsNumbers() {
        val bucket = StoredBucket(
            month = "2026-11",
            tracks = listOf(
                TrackEntry(id = "a", title = "A", artist = "Alpha", album = "One", ms = 300_000, plays = 5),
                TrackEntry(id = "b", title = "B", artist = "Alpha", album = "One", ms = 100_000, plays = 2),
                TrackEntry(id = "c", title = "C", artist = "Beta", album = "Two", ms = 600_000, plays = 3),
            ),
            artists = listOf(NameEntry(name = "Alpha", art = "art-alpha")),
            hours = List(24) { if (it == 21) 1_000_000L else 0L },
            // 2026-11-16 is a Monday, 2026-11-21 a Saturday.
            days = mapOf(16 to 400_000L, 21 to 600_000L),
        )
        val stats = RecapRepository.aggregate(StatsRange(StatsRange.Kind.Month, 2026, 11), listOf(bucket))

        assertEquals(1_000_000L, stats.totalMs)
        assertEquals(10, stats.plays)
        assertEquals(3, stats.songCount)
        assertEquals(2, stats.artistCount)
        assertEquals(2, stats.albumCount)
        // Songs by plays, artists by time.
        assertEquals(listOf("a", "c", "b"), stats.topSongs.map { it.id })
        assertEquals("Beta", stats.topArtists.first().name)
        assertEquals("a", stats.topArtists.first { it.name == "Alpha" }.topSong?.id)
        assertEquals("art-alpha", stats.topArtists.first { it.name == "Alpha" }.thumbnailUrl)
        assertEquals(400_000L, stats.weekdayMs[0])
        assertEquals(600_000L, stats.weekdayMs[5])
        assertEquals(1_000_000L, stats.hourMs[21])
        assertEquals(600_000L, stats.bucketMs[20])
    }
}
