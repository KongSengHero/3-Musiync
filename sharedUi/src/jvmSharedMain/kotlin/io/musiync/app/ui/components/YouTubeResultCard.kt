package io.musiync.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.musiync.app.data.model.Song

/**
 * A search hit drawn the way YouTube draws a video: the thumbnail full width
 * at 16:9 with the length stamped in its corner, and under it a round avatar,
 * the title on up to two lines, the channel and the kind of item, and the ⋮.
 *
 * Ported from Project-Musiync's HomeCard (variant 1). The search results carry
 * no channel avatar or view count, so the avatar falls back to the thumbnail
 * the way the original's does, and the meta line is what the result has.
 */
@Composable
fun YouTubeResultCard(
    song: Song,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    onSwipeToQueue: (() -> Unit)?,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
) {
    val art = cardArt(song)
    val accent = MaterialTheme.colorScheme.primary
    SwipeToQueueBox(onSwipeToQueue = onSwipeToQueue, modifier = modifier) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
                .padding(bottom = 20.dp),
        ) {
            Box(
                Modifier
                    .padding(horizontal = PAGE_GUTTER)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                song.durationText?.takeIf { it.isNotBlank() }?.let { length ->
                    Text(
                        text = length,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC0F172A))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth().padding(start = PAGE_GUTTER),
            ) {
                AsyncImage(
                    model = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        song.artist.takeIf { it.isNotBlank() },
                        song.albumName?.takeIf { it.isNotBlank() && !song.isVideo },
                    ).joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onLongPress != null) RowMoreButton(onClick = onLongPress)
            }
        }
    }
}

/**
 * YouTube's own 480×360 frame for a video, which Music's small search
 * thumbnails can't stand in for at full width; a song keeps its cover, asked
 * for at a size that stays sharp across the card.
 */
private fun cardArt(song: Song): String? =
    if (song.isVideo && song.videoId.length == 11) "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg"
    else song.thumbnailUrl?.replace(SIZE_SUFFIX, "=w544-h544")

/** Google image hosts take the size in the URL: `…=w120-h120-l90-rj`. */
private val SIZE_SUFFIX = Regex("""=w\d+-h\d+""")
