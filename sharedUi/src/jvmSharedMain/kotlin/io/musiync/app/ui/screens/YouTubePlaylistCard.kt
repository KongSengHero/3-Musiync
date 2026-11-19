package io.musiync.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.musiync.app.data.innertube.ChannelItem
import io.musiync.app.data.innertube.FeedVideo
import io.musiync.app.ui.components.PAGE_GUTTER
import kotlinx.coroutines.launch

/**
 * A playlist as YouTube's search lists it: the cover with its stacked edges
 * and count, the owner's avatar, the title and "Channel · Playlist", then a
 * box that opens onto the playlist's videos, side by side.
 */
@Composable
fun YouTubePlaylistCard(list: ChannelItem.Playlist, actions: ChannelActions, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var open by remember(list.playlistId) { mutableStateOf(false) }
    var videos by remember(list.playlistId) { mutableStateOf<List<FeedVideo>?>(null) }
    val edge = MaterialTheme.colorScheme.onSurface
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val count = list.countText?.substringBefore(' ')
    Column(modifier.fillMaxWidth().padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.padding(horizontal = PAGE_GUTTER).clickable { actions.onPlaylist(list) },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(4.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(edge.copy(alpha = 0.15f)),
            )
            Box(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(4.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(edge.copy(alpha = 0.3f)),
            )
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(list.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                list.countText?.let { countText ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                            .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(Icons.Rounded.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text(countText, style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().clickable { actions.onPlaylist(list) }.padding(start = PAGE_GUTTER, end = 4.dp),
        ) {
            list.ownerAvatarUrl?.let { avatar ->
                AsyncImage(
                    avatar, null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(list.title, style = MaterialTheme.typography.bodyLarge, color = edge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    list.subtitle.ifBlank { "Playlist" },
                    style = MaterialTheme.typography.bodyMedium, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.MoreVert, null, tint = edge, modifier = Modifier.size(24.dp))
        }
        // The box that opens onto the videos; closed, it is just its heading.
        Column(
            Modifier
                .padding(horizontal = PAGE_GUTTER)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .animateContentSize(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable {
                    open = !open
                    if (open && videos == null) scope.launch {
                        val page = actions.load("VL" + list.playlistId, null)
                        videos = (page?.items.orEmpty() + page?.sections.orEmpty().flatMap { it.items })
                            .filterIsInstance<ChannelItem.Video>().map { it.video }
                    }
                }.padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    if (count != null) "$count videos in playlist" else "Videos in playlist",
                    style = MaterialTheme.typography.titleMedium, color = edge, modifier = Modifier.weight(1f),
                )
                Icon(if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = edge)
            }
            if (open) {
                val shown = videos
                if (shown == null) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(shown, key = { it.videoId }) { video -> MiniVideo(video) { actions.onPlaylistVideo(video, list.playlistId) } }
                    }
                }
            }
        }
    }
}

/** A video inside the playlist box: the frame with its length, then three short lines. */
@Composable
private fun MiniVideo(video: FeedVideo, onClick: () -> Unit) {
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    Column(Modifier.width(168.dp).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            AsyncImage(video.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            video.durationText?.let {
                Text(
                    it, style = MaterialTheme.typography.labelMedium, color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Text(video.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (video.channel.isNotBlank()) Text(video.channel, style = MaterialTheme.typography.bodySmall, color = dim, maxLines = 1)
        listOfNotNull(video.viewsText, video.publishedText).joinToString(" · ").takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = dim, maxLines = 1)
        }
    }
}
