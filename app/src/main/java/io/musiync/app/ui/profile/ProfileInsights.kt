package io.musiync.app.ui.profile

// The profile page's stats: top-artist banner, three numbers, this month against
// last, the top five songs and the listening clock.

import io.musiync.app.ui.theme.AppCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.musiync.app.R
import io.musiync.app.data.model.Song
import io.musiync.app.data.stats.RankedEntry
import io.musiync.app.data.stats.RankedSong
import io.musiync.app.data.stats.ReplaySummary
import io.musiync.app.ui.icons.SfIcons
import io.musiync.app.ui.theme.chrome
import kotlin.math.roundToInt

private val TileGrey = Color(0xFF111111)
private val Muted = Color(0xFF8A8A8A)
private val Up = Color(0xFF3DDC84)
private val Down = Color(0xFFFF6B6B)
private val Accent = Color(0xFFFA2D48)

/** Everything the profile page's stats draw, worked out from this month, last month and all time. */
@Immutable
internal data class ProfileInsights(
    val topArtist: RankedEntry?,
    val topSongs: List<RankedSong>,
    val hours: List<Long>,
    val peakHour: Int?,
    val streak: Int,
    val allTimeMs: Long,
    val allTimeSongs: Int,
    val monthMs: Long,
    val lastMonthMs: Long,
    val monthSongs: Int,
    val lastMonthSongs: Int,
    /** This month's #1 artist when it isn't last month's #1, else null. */
    val newFavourite: String?,
) {
    companion object {
        fun of(month: ReplaySummary, lastMonth: ReplaySummary?, all: ReplaySummary, streak: Int): ProfileInsights {
            // An empty month (the 1st, say) falls back to all time, so the page is never blank.
            val lead = if (month.isEmpty) all else month
            val monthTop = month.artists.firstOrNull()?.title
            val lastTop = lastMonth?.artists?.firstOrNull()?.title
            return ProfileInsights(
                topArtist = lead.artists.firstOrNull(),
                topSongs = lead.songs.take(5),
                hours = lead.hourOfDay,
                peakHour = lead.peakHour,
                streak = streak,
                allTimeMs = all.totalMs,
                allTimeSongs = all.distinctSongs,
                monthMs = month.totalMs,
                lastMonthMs = lastMonth?.totalMs ?: 0L,
                monthSongs = month.distinctSongs,
                lastMonthSongs = lastMonth?.distinctSongs ?: 0,
                newFavourite = monthTop?.takeIf { lastTop != null && !it.equals(lastTop, ignoreCase = true) },
            )
        }
    }
}

/** Percent change from [before] to [now], or null when there was nothing before to compare with. */
internal fun changePercent(now: Long, before: Long): Int? =
    if (before <= 0L) null else (((now - before) * 100.0) / before).roundToInt()

private val SectionTitle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.04).em, color = Color.White)
private val Label = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 0.06.em, color = Muted)

@Composable
internal fun ProfileSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = SectionTitle, modifier = modifier.padding(start = ProfileInset, end = ProfileInset, bottom = 12.dp))
}

/** The month's #1 artist, blurred big behind the photo and name, fading into the page's black. */
@Composable
internal fun TopArtistBanner(
    artist: RankedEntry?,
    onOpenArtist: (RankedEntry) -> Unit,
    /** For the picture behind only; the photo and name are landing targets and must not move. */
    backdropModifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        if (artist?.artworkUrl != null) {
            AsyncImage(
                model = artist.artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().then(backdropModifier).blur(28.dp),
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.7f to Color.Black.copy(alpha = 0.75f), 1f to Color.Black),
            ),
        )
        Column {
            content()
            if (artist != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = ProfileInset)
                        .clip(chrome(AppCornerShape(50)))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { onOpenArtist(artist) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(stringResource(R.string.profile_most_played), style = Label.copy(color = Color.White.copy(alpha = 0.7f)))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        artist.title,
                        style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.profile_plays, artist.plays), style = Label.copy(color = Color.White.copy(alpha = 0.7f)))
                }
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

/** Fixed at the top left, over the page: back without reaching for the system bar. */
@Composable
internal fun BoxScope.ProfileBackButton(onBack: () -> Unit) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(start = 16.dp, top = top + 8.dp)
            .size(44.dp)
            .clip(chrome(AppCornerShape(50)))
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onBack),
    ) {
        Icon(SfIcons.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

/** Three big numbers: hours, songs, and the day streak. */
@Composable
internal fun ProfileStatRow(insights: ProfileInsights?, modifier: Modifier = Modifier) {
    val hours = ((insights?.allTimeMs ?: 0L) / 3_600_000L).toString()
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = ProfileInset - 12.dp),
    ) {
        StatTile(hours, stringResource(R.string.profile_stat_hours), Modifier.weight(1f))
        StatTile((insights?.allTimeSongs ?: 0).toString(), stringResource(R.string.profile_stat_songs), Modifier.weight(1f))
        StatTile((insights?.streak ?: 0).toString(), stringResource(R.string.profile_stat_streak), Modifier.weight(1f), accent = (insights?.streak ?: 0) >= 3)
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier, accent: Boolean = false) {
    Column(
        modifier
            .clip(chrome(AppCornerShape(18.dp)))
            .background(TileGrey)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        val k = if (value.length >= 5) 0.7f else if (value.length == 4) 0.85f else 1f
        OdometerNumber(value = value, fontSize = figureSp(34f * k), color = if (accent) Accent else Color.White)
        Spacer(Modifier.height(2.dp))
        Text(label, style = Label, maxLines = 1)
    }
}

/** This month against last: time, songs, and a new #1 artist when there is one. */
@Composable
internal fun MonthCompare(insights: ProfileInsights, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = ProfileInset - 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            CompareTile(
                title = stringResource(R.string.profile_listening_time),
                value = formatHoursMinutes(insights.monthMs),
                change = changePercent(insights.monthMs, insights.lastMonthMs),
                modifier = Modifier.weight(1f),
            )
            CompareTile(
                title = stringResource(R.string.profile_stat_songs),
                value = insights.monthSongs.toString(),
                change = changePercent(insights.monthSongs.toLong(), insights.lastMonthSongs.toLong()),
                modifier = Modifier.weight(1f),
            )
        }
        insights.newFavourite?.let { name ->
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chrome(AppCornerShape(18.dp)))
                    .background(TileGrey)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text("★", color = Accent, fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stringResource(R.string.profile_new_favourite), style = Label)
                    Text(name, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CompareTile(title: String, value: String, change: Int?, modifier: Modifier) {
    Column(
        modifier
            .clip(chrome(AppCornerShape(18.dp)))
            .background(TileGrey)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(title, style = Label, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = (-0.03).em, color = Color.White), maxLines = 1)
        Spacer(Modifier.height(2.dp))
        val (text, color) = when {
            change == null -> stringResource(R.string.profile_change_new) to Muted
            change >= 0 -> "▲ $change%" to Up
            else -> "▼ ${-change}%" to Down
        }
        Text(text, style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = color))
        Text(stringResource(R.string.profile_vs_last_month), style = Label.copy(fontSize = 9.sp))
    }
}

private fun formatHoursMinutes(ms: Long): String {
    val minutes = ms / 60_000L
    return if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${minutes % 60}m"
}

/** Ranked top five, with the place drawn big before the cover. */
@Composable
internal fun TopSongsList(songs: List<RankedSong>, onPlay: (Song) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        songs.forEachIndexed { index, ranked ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlay(ranked.song) }
                    .padding(horizontal = ProfileInset - 8.dp, vertical = 6.dp),
            ) {
                Text(
                    (index + 1).toString(),
                    style = TextStyle(fontWeight = FontWeight.Black, fontSize = 30.sp, letterSpacing = (-0.06).em, color = if (index == 0) Accent else Color.White),
                    modifier = Modifier.width(40.dp),
                )
                AsyncImage(
                    model = ranked.song.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(AppCornerShape(8.dp)).background(Color(0xFF222222)),
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(ranked.song.title, style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ranked.song.artist, style = TextStyle(fontSize = 12.sp, color = Color.White.copy(alpha = 0.5f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(stringResource(R.string.profile_plays, ranked.plays), style = Label)
            }
        }
    }
}

/** 24 bars, one per hour, the busiest in the accent colour. */
@Composable
internal fun ListeningClock(hours: List<Long>, peakHour: Int?, modifier: Modifier = Modifier) {
    val max = hours.maxOrNull()?.takeIf { it > 0 } ?: 1L
    Column(modifier.fillMaxWidth().padding(horizontal = ProfileInset)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth().height(72.dp),
        ) {
            repeat(24) { hour ->
                val f = (hours.getOrElse(hour) { 0L }.toFloat() / max).coerceIn(0.04f, 1f)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(f)
                        .clip(AppCornerShape(topStart = 2.dp, topEnd = 2.dp))
                        .background(if (hour == peakHour) Accent else Color.White.copy(alpha = 0.22f)),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12a", "6a", "12p", "6p", "12a").forEach { Text(it, style = Label.copy(fontSize = 9.sp)) }
        }
        peakHour?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.profile_peak_hour, hourLabel(it)),
                style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f)),
            )
        }
    }
}

private fun hourLabel(hour: Int): String = when {
    hour == 0 -> "12 AM"
    hour < 12 -> "$hour AM"
    hour == 12 -> "12 PM"
    else -> "${hour - 12} PM"
}
