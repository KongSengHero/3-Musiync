package io.musiync.app.ui.components

import io.musiync.app.ui.theme.AppCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.musiync.app.data.model.artworkAt

/*
 * Project-Musiync's HomeCard, one composable per variant, in Compose units.
 * Tailwind's scale: 1 unit = 4dp; text-sm 14sp, text-xs 12sp, text-xxs 0.65rem
 * (10.4sp), text-xxs50 0.5rem (8sp). Overlay colours are Tailwind's slate and
 * red, kept literal because they sit on artwork, not on the theme.
 */

private val Slate900 = Color(0xFF0F172A)
private val Slate400 = Color(0xFF94A3B8)
private val Red500 = Color(0xFFEF4444)
private val Red400 = Color(0xFFF87171)

private val TextSm = 14.sp
private val TextXs = 12.sp
private val TextXxs = 10.4.sp
private val TextXxs50 = 8.sp

/** Variant 1: a YouTube video. */
@Composable
fun VideoCard(
    title: String,
    channel: String,
    meta: String,
    thumbnailUrl: String?,
    avatarUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    durationText: String? = null,
    isLive: Boolean = false,
    /** 0..1 of the video already watched; null draws no bar. */
    progress: Float? = null,
    isCurrent: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onSwipeToQueue: (() -> Unit)? = null,
    /** Opens the uploader's channel from the avatar or the channel's name. */
    onChannelClick: (() -> Unit)? = null,
) {
    val toChannel = if (onChannelClick != null) Modifier.clickable(onClick = onChannelClick) else Modifier
    SwipeToQueueBox(onSwipeToQueue = onSwipeToQueue, modifier = modifier) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
                .padding(bottom = 24.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(AppCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                if (progress != null && progress > 0f) {
                    Box(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp)
                            .background(Slate400.copy(alpha = 0.5f)),
                    ) {
                        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(Red500))
                    }
                }
                Stamp(
                    durationText = durationText,
                    isLive = isLive,
                    music = false,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(AppCornerShape(6.dp))
                        .background(Slate900)
                        .padding(4.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                AsyncImage(
                    model = avatarUrl ?: thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(toChannel),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = TextSm, lineHeight = 20.sp, letterSpacing = 0.sp),
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // One line, as YouTube writes it: channel · views · age.
                    DimLine(listOf(channel, meta).filter { it.isNotBlank() }.joinToString(" · "), TextXs, 0.7f)
                }
                MoreDots(onLongPress)
            }
        }
    }
}

/** Variant 2: a song, as a row. */
@Composable
fun SongCard(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    durationText: String? = null,
    isCurrent: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onSwipeToQueue: (() -> Unit)? = null,
) {
    SwipeToQueueBox(onSwipeToQueue = onSwipeToQueue, modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .background(MaterialTheme.colorScheme.background)
                .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
                .padding(horizontal = 8.dp),
        ) {
            // shortcut: the original shows a play icon on hover/press; not drawn here, add if missed.
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(112.dp)
                    .aspectRatio(16f / 9f)
                    .clip(AppCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = TextSm,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DimLine(subtitle, TextXs, 0.7f)
                Stamp(durationText = durationText, isLive = false, music = true, alpha = 0.5f)
            }
            MoreDots(onLongPress)
        }
    }
}

/** Variant 5: an album or playlist tile, for a two-column grid. */
@Composable
fun CollectionTile(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPlay: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
) {
    Tile(title, subtitle, thumbnailUrl, onClick, onLongPress, modifier) {
        Icon(
            Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .padding(4.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Slate900.copy(alpha = 0.7f))
                .then(if (onPlay != null) Modifier.clickable(onClick = onPlay) else Modifier)
                .padding(8.dp),
        )
    }
}

/**
 * A playlist the way YouTube's search lists one: the cover full width at 16:9
 * with two lighter edges stacked above it, the count in a corner badge, then
 * the title, who made it, and "View full playlist".
 */
@Composable
fun PlaylistCard(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
) {
    val edge = MaterialTheme.colorScheme.onSurface
    val count = COUNT.find(subtitle)?.value
    // The count is in the badge; the line under the title is the rest.
    val by = subtitle.split(" • ", " · ").map { it.trim() }
        .filter { it.isNotEmpty() && it != count }.joinToString(" · ")
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(bottom = 24.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(4.dp)
                    .clip(AppCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(edge.copy(alpha = 0.15f)),
            )
            Box(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(4.dp)
                    .clip(AppCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(edge.copy(alpha = 0.3f)),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(AppCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(AppCornerShape(6.dp))
                        .background(Slate900.copy(alpha = 0.8f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    Icon(Icons.Rounded.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    if (count != null) {
                        Text(count, style = MaterialTheme.typography.bodyMedium, fontSize = TextXxs, color = Color.White)
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = TextSm, lineHeight = 20.sp, letterSpacing = 0.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                DimLine(by, TextXs, 0.7f)
                DimLine("View full playlist", TextXs, 0.7f)
            }
            MoreDots(onLongPress)
        }
    }
}

/** "25 songs", "1,204 videos" — the count YouTube writes into a playlist's subtitle. */
private val COUNT = Regex("""\d[\d,.]*\s*(songs?|videos?|tracks?|episodes?)""", RegexOption.IGNORE_CASE)

/** YouTube's own 480×360 frame for a video id, sharper than Music's search thumbnails. */
fun videoThumbnail(videoId: String, fallback: String?): String? =
    if (videoId.length == 11) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else fallback.artworkAt(TILE_ART_PX)

/** A cover asked for at a size that stays sharp on a card. */
fun cardArtwork(url: String?): String? = url.artworkAt(TILE_ART_PX)

private const val TILE_ART_PX = 544

@Composable
private fun Tile(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier,
    trailing: @Composable () -> Unit,
) {
    val shape = AppCornerShape(12.dp)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress),
    ) {
        AsyncImage(
            model = thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = Brightness75,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.5f to Slate900.copy(alpha = 0.2f),
                    1f to Slate900,
                ),
            ),
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
        ) {
            Column(
                Modifier.weight(1f).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontSize = TextXs, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = TextXxs50,
                        lineHeight = 10.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailing()
        }
    }
}

@Composable
private fun Stamp(
    durationText: String?,
    isLive: Boolean,
    music: Boolean,
    modifier: Modifier = Modifier,
    alpha: Float = 0.7f,
) {
    if (!isLive && durationText.isNullOrBlank()) return
    val onArt = !music
    val color = if (onArt) Color.White else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLive) {
            Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = Red400, modifier = Modifier.size(12.dp))
            Text("LIVE", style = MaterialTheme.typography.bodyMedium, fontSize = TextXxs, letterSpacing = 1.sp, color = color)
        } else {
            if (music) Icon(Icons.Rounded.MusicNote, null, tint = color.copy(alpha = alpha), modifier = Modifier.size(12.dp))
            Text(durationText.orEmpty(), style = MaterialTheme.typography.bodyMedium, fontSize = TextXxs, letterSpacing = 1.sp, color = color.copy(alpha = alpha))
        }
    }
}

@Composable
private fun DimLine(text: String, size: TextUnit, alpha: Float) {
    if (text.isBlank()) return
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontSize = size,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MoreDots(onClick: (() -> Unit)?) {
    if (onClick == null) return
    Icon(
        Icons.Rounded.MoreVert,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(8.dp),
    )
}

private val Brightness75 = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.75f, 0f, 0f, 0f, 0f,
            0f, 0.75f, 0f, 0f, 0f,
            0f, 0f, 0.75f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

