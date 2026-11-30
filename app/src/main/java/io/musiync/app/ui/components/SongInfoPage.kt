package io.musiync.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.musiync.app.R
import io.musiync.app.data.SongInfo
import io.musiync.app.data.SongInfoRepository
import io.musiync.app.data.compactCount
import io.musiync.app.data.model.Song
import io.musiync.app.ui.icons.SfIcons
import io.musiync.app.ui.theme.ArtworkPalette

/**
 * Song or video info as a page of the ⋯ menu itself, swapped in for its rows the
 * way the sleep timer is, rather than an alert window over it. A video shows its
 * channel and upload date; a song its album and release date.
 */
@Composable
internal fun SongInfoPage(song: Song, palette: ArtworkPalette, onBack: () -> Unit) {
    var retry by remember(song.videoId) { mutableIntStateOf(0) }
    val info by produceState<SongInfo?>(null, song, retry) {
        value = null
        value = SongInfoRepository.load(song)
    }
    val unavailable = stringResource(R.string.song_info_unavailable)
    val rows = if (song.isVideo) {
        listOf(
            R.string.song_info_channel to song.artist.takeIf { it.isNotBlank() },
            R.string.song_info_published to info?.published,
            R.string.song_info_views to info?.views?.let(::compactCount),
            R.string.song_info_likes to info?.likes,
            R.string.song_info_comments to info?.comments,
        )
    } else {
        listOf(
            R.string.song_info_album to (info?.album ?: song.albumName),
            R.string.song_info_release_date to (info?.releaseDate ?: info?.releaseYear),
            R.string.song_info_views to info?.views?.let(::compactCount),
            R.string.song_info_likes to info?.likes,
            R.string.song_info_comments to info?.comments,
        )
    }
    Column(Modifier.fillMaxWidth()) {
        SleepTimerHeader(
            title = stringResource(if (song.isVideo) R.string.video_info else R.string.song_info),
            subtitle = song.title,
            onBack = onBack,
        )
        HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
        rows.forEach { (label, value) ->
            InfoRow(stringResource(label), value ?: unavailable.takeIf { info != null }, palette)
        }
        if (info?.failed == true) {
            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
            Text(
                stringResource(R.string.song_info_error),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            ActionRow(SfIcons.Revert, stringResource(R.string.song_info_retry), accent = palette.accent) { retry++ }
        }
    }
}

/** Label on the left, value on the right; a small spinner stands in for the value while it loads. */
@Composable
private fun InfoRow(label: String, value: String?, palette: ArtworkPalette) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 15.sp, color = palette.onBackgroundVariant)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (value == null) {
                CircularProgressIndicator(Modifier.size(14.dp), color = palette.onBackgroundVariant, strokeWidth = 1.75.dp)
            } else {
                Text(value, fontSize = 15.sp, color = palette.onBackground, textAlign = TextAlign.End)
            }
        }
    }
}
