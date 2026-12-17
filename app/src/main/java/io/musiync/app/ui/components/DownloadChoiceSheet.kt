package io.musiync.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Image
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import io.musiync.app.download.ThumbnailDownload
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import io.musiync.app.data.model.Song
import io.musiync.app.data.settings.AppSettings
import io.musiync.app.data.settings.DownloadQuality
import io.musiync.app.download.DownloadChoice
import io.musiync.app.download.DownloadTarget
import io.musiync.app.download.Downloads
import kotlinx.coroutines.flow.MutableStateFlow

/** A download tap waiting on the quality sheet: what was tapped, and what to run once a quality is picked. */
object DownloadAsk {
    class Request(
        val songs: List<Song>,
        val from: DownloadTarget?,
        val proceed: (List<Song>, DownloadTarget?) -> Unit,
    )

    val request = MutableStateFlow<Request?>(null)

    fun ask(songs: List<Song>, from: DownloadTarget?, proceed: (List<Song>, DownloadTarget?) -> Unit) {
        if (songs.isNotEmpty()) request.value = Request(songs, from, proceed)
    }
}

/** Heights offered for a video download, with what a four-minute video roughly costs at each. */
private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")

private val VIDEO_HEIGHTS = listOf(1080 to "~110 MB", 720 to "~60 MB", 480 to "~35 MB", 360 to "~20 MB")

/** The sheet a Download tap opens: audio at a chosen quality, or the video with its sound at a chosen height. */
@Composable
fun DownloadChoiceHost(hazeState: HazeState?) {
    val asked by DownloadAsk.request.collectAsStateWithLifecycle()
    val default by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    IosMenuPopover(item = asked, anchor = null, onDismiss = { DownloadAsk.request.value = null }, hazeState = hazeState) { request ->
        val pick = { choice: DownloadChoice ->
            DownloadAsk.request.value = null
            Downloads.choose(request.songs.map { it.videoId }, choice)
            request.proceed(request.songs, request.from)
        }
        val first = request.songs.first()
        val colors = iosMenuColors()
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MenuSheetHeader(
                thumbnailUrl = request.from?.thumbnailUrl ?: first.thumbnailUrl,
                title = request.from?.title ?: first.title,
                subtitle = if (request.songs.size > 1) "${request.songs.size} songs" else first.artist,
                wide = request.from == null && first.isVideo,
            )
            SectionLabel("Audio")
            DownloadQuality.entries.reversed().forEach { quality ->
                IosMenuRow(
                    label = quality.label,
                    icon = Icons.Rounded.MusicNote,
                    onClick = { pick(DownloadChoice(quality)) },
                    description = quality.detail,
                    value = quality.perTrack,
                    trailing = if (quality == default) {
                        { Icon(Icons.Rounded.Check, null, tint = colors.label, modifier = Modifier.padding(start = 8.dp)) }
                    } else null,
                )
            }
            SectionLabel("Video with sound · saved to Movies")
            VIDEO_HEIGHTS.forEach { (height, size) ->
                IosMenuRow(
                    label = "${height}p",
                    icon = Icons.Rounded.Videocam,
                    onClick = { pick(DownloadChoice(DownloadQuality.HIGH, height)) },
                    description = if (height == VIDEO_HEIGHTS.first().first) "Or the best below it" else null,
                    value = size,
                )
            }
            // One YouTube video only: a release's tracks each have their own.
            if (request.songs.size == 1 && YOUTUBE_ID.matches(first.videoId)) {
                SectionLabel("Image")
                IosMenuRow(
                    label = "Thumbnail",
                    icon = Icons.Rounded.Image,
                    onClick = {
                        DownloadAsk.request.value = null
                        scope.launch {
                            val message = runCatching { ThumbnailDownload.save(context.applicationContext, first) }
                                .fold({ "Thumbnail saved to Pictures ($it)" }, { it.message ?: "Couldn't save the thumbnail" })
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    },
                    description = "Largest YouTube has · saved to Pictures",
                    value = "HD",
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = iosMenuColors().secondaryLabel,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 4.dp),
    )
}
