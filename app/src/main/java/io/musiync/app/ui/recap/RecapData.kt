// Ported from Mochy Music (GPLv3), ui/screens/recap/RecapData.kt.
//
// Everything the monthly recap shows, worked out from the app's own monthly listening files
// (see io.musiync.app.data.stats.ListeningStats). Nothing here leaves the device.

package io.musiync.app.ui.recap

import androidx.compose.runtime.Immutable
import io.musiync.app.data.stats.StoredBucket
import io.musiync.app.data.stats.TrackEntry
import io.musiync.app.data.stats.ListeningStats as AppListening
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** The recap opens once a month has this many different songs in it. */
internal const val RecapMinSongs = 10

/** ...and not before this day of the month: on the 1st and 2nd the previous month is shown instead. */
internal const val RecapFirstDay = 3

@Immutable
data class StatsRange(val kind: Kind, val year: Int, val month: Int = 1) {
    enum class Kind { Month, Year }

    val start: LocalDate get() = if (kind == Kind.Month) LocalDate.of(year, month, 1) else LocalDate.of(year, 1, 1)
    val endExclusive: LocalDate get() = if (kind == Kind.Month) start.plusMonths(1) else start.plusYears(1)

    val monthName: String get() = Month.of(month).getDisplayName(TextStyle.FULL, Locale.getDefault())

    /** What the recap calls the period: "October", or "2026" for a whole year. */
    val label: String get() = if (kind == Kind.Month) monthName else "$year"

    /** Days in the month, or 12 for a year: how many buckets [ListeningStats.bucketMs] has. */
    val bucketCount: Int get() = if (kind == Kind.Month) start.lengthOfMonth() else 12

    companion object {
        fun monthOf(date: LocalDate) = StatsRange(Kind.Month, date.year, date.monthValue)
        fun yearOf(date: LocalDate) = StatsRange(Kind.Year, date.year)
    }
}

@Immutable
data class RecapSong(
    val id: String,
    val title: String,
    val artistName: String,
    val artistThumbnailUrl: String?,
    val thumbnailUrl: String?,
    val playTimeMs: Long,
    val plays: Int,
)

@Immutable
data class RecapArtist(
    val id: String,
    val name: String,
    val thumbnailUrl: String?,
    val playTimeMs: Long,
    val plays: Int,
    /** The song by this artist played the most in the period. */
    val topSong: RecapSong?,
)

@Immutable
class ListeningStats(
    val range: StatsRange,
    val totalMs: Long,
    val plays: Int,
    val songCount: Int,
    val artistCount: Int,
    val albumCount: Int,
    /** Most played first (by plays, then time), up to [MaxSongs]. */
    val topSongs: List<RecapSong>,
    /** Most listened first (by time), up to [MaxArtists]. */
    val topArtists: List<RecapArtist>,
    /** Listening time per weekday, Monday first. */
    val weekdayMs: List<Long>,
    /** Listening time per hour of the day, 0..23. */
    val hourMs: List<Long>,
    /** Listening time per day of the month, or per month of the year. */
    val bucketMs: List<Long>,
) {
    val isEmpty: Boolean get() = plays == 0

    companion object {
        const val MaxSongs = 20
        const val MaxArtists = 25
    }
}

/** What the recap card's barcode leads to once it's scanned. */
sealed interface RecapAvailability {
    data class Ready(val stats: ListeningStats, val monthProgressPercent: Int) : RecapAvailability

    /** Not unlocked yet; [comeBack] finishes "come back later ...". */
    data class NotYet(val comeBack: String) : RecapAvailability
}

internal object RecapRepository {

    /** [range] summed out of the app's monthly listening files (see [io.musiync.app.data.stats.ListeningStats]). */
    suspend fun load(range: StatsRange): ListeningStats = withContext(Dispatchers.IO) {
        val buckets = AppListening.exportAll().filter { bucket ->
            val month = runCatching { YearMonth.parse(bucket.month) }.getOrNull() ?: return@filter false
            val first = month.atDay(1)
            !first.isBefore(range.start) && first.isBefore(range.endExclusive)
        }
        withContext(Dispatchers.Default) { aggregate(range, buckets) }
    }

    /**
     * The month the recap is about today, or why there isn't one yet. [force] opens it anyway
     * with whatever has been played: this month, else last month, else this year.
     */
    suspend fun recapFor(today: LocalDate, force: Boolean = false): RecapAvailability {
        val normal = recapByTheRules(today)
        if (!force || normal is RecapAvailability.Ready) return normal
        val candidates = listOf(StatsRange.monthOf(today), StatsRange.monthOf(today.minusMonths(1)), StatsRange.yearOf(today))
        for (range in candidates) {
            val stats = load(range)
            if (stats.songCount > 0) return RecapAvailability.Ready(stats, progressOf(range, today))
        }
        return RecapAvailability.NotYet("once you've played a song")
    }

    private fun progressOf(range: StatsRange, today: LocalDate): Int = when {
        range.kind == StatsRange.Kind.Year && range.year == today.year ->
            (today.dayOfYear * 100f / today.lengthOfYear()).roundToInt().coerceIn(1, 100)
        range.kind == StatsRange.Kind.Month && range.year == today.year && range.month == today.monthValue ->
            (today.dayOfMonth * 100f / today.lengthOfMonth()).roundToInt().coerceIn(1, 100)
        else -> 100
    }

    private suspend fun recapByTheRules(today: LocalDate): RecapAvailability {
        val thisMonth = StatsRange.monthOf(today)
        if (today.dayOfMonth < RecapFirstDay) {
            val previous = StatsRange.monthOf(today.minusMonths(1))
            val stats = load(previous)
            if (stats.songCount >= RecapMinSongs) return RecapAvailability.Ready(stats, 100)
            val unlock = today.withDayOfMonth(RecapFirstDay)
            return RecapAvailability.NotYet(
                "on ${unlock.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} $RecapFirstDay, " +
                    "once you've played $RecapMinSongs songs",
            )
        }
        val stats = load(thisMonth)
        if (stats.songCount >= RecapMinSongs) {
            val percent = (today.dayOfMonth * 100f / today.lengthOfMonth()).roundToInt().coerceIn(1, 100)
            return RecapAvailability.Ready(stats, percent)
        }
        val missing = RecapMinSongs - stats.songCount
        return RecapAvailability.NotYet(
            "when you've played $missing more ${if (missing == 1) "song" else "songs"} this month",
        )
    }

    /** First month anything was played, as a fallback join date. */
    fun firstPlayDate(): LocalDate? = AppListening.months().firstOrNull()?.atDay(1)

    /** Everything ever listened to, for the "total time" line. */
    suspend fun allTimeMs(): Long = withContext(Dispatchers.IO) {
        AppListening.exportAll().sumOf { b -> b.tracks.sumOf { it.ms } }
    }

    internal fun aggregate(range: StatsRange, buckets: List<StoredBucket>): ListeningStats {
        class Acc(val entry: TrackEntry, var ms: Long = 0L, var plays: Int = 0)

        val perSong = LinkedHashMap<String, Acc>()
        val artistArt = HashMap<String, String?>()
        val weekday = LongArray(7)
        val hour = LongArray(24)
        val buckets12 = LongArray(range.bucketCount)
        for (b in buckets) {
            val month = YearMonth.parse(b.month)
            for (t in b.tracks) {
                val acc = perSong.getOrPut(t.id) { Acc(t) }
                acc.ms += t.ms
                acc.plays += t.plays
            }
            b.artists.forEach { a -> if (a.art != null) artistArt.putIfAbsent(a.name.trim().lowercase(), a.art) }
            b.hours.forEachIndexed { h, ms -> if (h in 0..23) hour[h] += ms }
            for ((day, ms) in b.days) {
                val date = runCatching { month.atDay(day) }.getOrNull() ?: continue
                weekday[date.dayOfWeek.value - 1] += ms
                val bucket = if (range.kind == StatsRange.Kind.Month) day - 1 else month.monthValue - 1
                if (bucket in buckets12.indices) buckets12[bucket] += ms
            }
        }

        fun artistOf(e: TrackEntry): String =
            AppListening.primaryArtist(e.artist)?.trim()?.takeIf { it.isNotEmpty() } ?: e.artist.trim()

        val songOrder = compareByDescending<RecapSong> { it.plays }.thenByDescending { it.playTimeMs }
        val allSongs = perSong.values.filter { it.plays > 0 || it.ms > 0 }.map { acc ->
            val e = acc.entry
            RecapSong(
                id = e.id,
                title = e.title.ifBlank { "Unknown song" },
                artistName = e.artist.ifBlank { e.album ?: "Unknown artist" },
                artistThumbnailUrl = artistArt[artistOf(e).lowercase()],
                thumbnailUrl = e.art,
                playTimeMs = acc.ms,
                plays = acc.plays,
            )
        }.sortedWith(songOrder)

        // one artist can come back under a few spellings and ids, so they're merged by name
        class ArtistAcc(val id: String, val name: String, var thumb: String?) {
            var ms = 0L
            var plays = 0
            val songs = ArrayList<RecapSong>()
        }

        val perArtist = LinkedHashMap<String, ArtistAcc>()
        val albums = HashSet<String>()
        for (s in allSongs) {
            val e = perSong[s.id]?.entry ?: continue
            (e.albumId ?: e.album?.takeIf { it.isNotBlank() })?.let { albums += it }
            val name = artistOf(e)
            val key = name.lowercase()
            if (key.isEmpty()) continue
            val acc = perArtist.getOrPut(key) { ArtistAcc(e.artistId ?: key, name, artistArt[key]) }
            acc.ms += s.playTimeMs
            acc.plays += s.plays
            acc.songs += s
        }
        val topArtists = perArtist.values
            .sortedByDescending { it.ms }
            .take(ListeningStats.MaxArtists)
            .map { a ->
                val top = a.songs.sortedWith(songOrder).firstOrNull()
                RecapArtist(
                    id = a.id,
                    name = a.name,
                    thumbnailUrl = a.thumb ?: top?.thumbnailUrl,
                    playTimeMs = a.ms,
                    plays = a.plays,
                    topSong = top,
                )
            }

        return ListeningStats(
            range = range,
            totalMs = allSongs.sumOf { it.playTimeMs },
            plays = allSongs.sumOf { it.plays },
            songCount = allSongs.size,
            artistCount = perArtist.size,
            albumCount = albums.size,
            topSongs = allSongs.take(ListeningStats.MaxSongs),
            topArtists = topArtists,
            weekdayMs = weekday.toList(),
            hourMs = hour.toList(),
            bucketMs = buckets12.toList(),
        )
    }
}

internal fun DayOfWeek.displayName(): String = getDisplayName(TextStyle.FULL, Locale.getDefault())

/** "12h 05m" style, the way the recap and Stats spell listening time. */
internal fun formatHoursMinutes(ms: Long): String {
    val minutes = (ms / 60_000L).coerceAtLeast(0L)
    return "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m"
}

/** Hours with one decimal ("3.4"), for the receipt and the Stats rows. */
internal fun formatHoursDecimal(ms: Long): String {
    val tenths = (ms / 360_000L).coerceAtLeast(0L)
    return "${tenths / 10}.${tenths % 10}"
}

/** Morning / afternoon / evening / night, for the hour a peak falls in. */
internal fun timeOfDayName(hour: Int): String = when (hour) {
    in 5..11 -> "mornings"
    in 12..16 -> "afternoons"
    in 17..21 -> "evenings"
    else -> "nights"
}
