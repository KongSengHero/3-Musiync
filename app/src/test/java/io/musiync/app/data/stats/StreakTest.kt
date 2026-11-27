package io.musiync.app.data.stats

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakTest {
    private val today = LocalDate.of(2026, 11, 27)
    private fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()

    @Test fun countsBackFromToday() = assertEquals(3, streakEnding(days(0, 1, 2, 4), today))

    @Test fun keepsYesterdaysStreakBeforeTodaysFirstSong() = assertEquals(2, streakEnding(days(1, 2), today))

    @Test fun brokenStreakIsZero() = assertEquals(0, streakEnding(days(2, 3), today))

    @Test fun crossesMonths() = assertEquals(30, streakEnding((0L until 30L).map { today.minusDays(it) }.toSet(), today))
}
