// Adapted from Mochy-Music (GPLv3): ui/screens/HomeScreen.kt (CommunityPlaylistCard, AllTimeHitsCard,
// HomeTrackGrid) and ui/component/HomeCards.kt (HomeVideoCard) @ 7e59080

package io.musiync.app.ui.explore

import io.musiync.app.ui.theme.AppCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.musiync.app.data.model.ShelfItem
import io.musiync.app.data.model.TopPickMood
import io.musiync.app.ui.screens.MoodTile

private val CardShape = AppCornerShape(ExploreCardCornerRadius)
private val BigCardSize = 180.dp
private val ReleaseCardSize = 160.dp
private val HitsCardSize = 160.dp
private val CommunityCardWidth = 276.dp
private val CommunityCardHeight = 344.dp
private const val VideoAspect = 16f / 9f
private const val LIST_ROWS = 4

private val Scrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))

/** One YouTube Music shelf, in the card Mochy's Home gives that kind of row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExploreYouTubeRow(
    row: ExploreRow.Cards,
    title: String,
    seen: RevealSeenState,
    onItemClick: (ShelfItem, String) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
) {
    if (row.asList) {
        ExploreListGrid(row, title, seen, ranked = row.kind == ExploreKind.CHARTS, onItemClick, onItemLongPress)
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val videoWidth = minOf(maxWidth * 0.78f, 340.dp)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(ExploreCardSpacing),
            contentPadding = PaddingValues(horizontal = ExploreContentInset, vertical = 8.dp),
        ) {
            itemsIndexed(row.items, key = { index, _ -> "${row.id}:$index" }) { index, item ->
                val modifier = Modifier
                    .revealOnAppear(key = "${row.id}:$index", seenState = seen, enabled = true, cascade = true)
                    .combinedClickable(
                        interactionSource = null,
                        indication = exploreCardHighlight(),
                        onClick = { onItemClick(item, title) },
                        onLongClick = { onItemLongPress(item) },
                    )
                when (row.kind) {
                    ExploreKind.VIDEOS -> ExploreVideoCard(item, videoWidth, modifier)
                    ExploreKind.MIXES -> ExploreOverlayCard(item, BigCardSize, rank = null, modifier)
                    ExploreKind.CHARTS -> ExploreOverlayCard(item, HitsCardSize, rank = index + 1, modifier)
                    ExploreKind.COMMUNITY -> ExploreCommunityCard(item, modifier)
                    ExploreKind.NEW_RELEASES -> ExploreCoverCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                        size = ReleaseCardSize,
                        modifier = modifier,
                    )
                    else -> ExploreCoverCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                        circular = row.circular,
                        modifier = modifier,
                    )
                }
            }
        }
    }
}

/** Quick picks and a chart's songs: track rows four to a column, paging sideways (Mochy's HomeTrackGrid). */
@Composable
private fun ExploreListGrid(
    row: ExploreRow.Cards,
    title: String,
    seen: RevealSeenState,
    ranked: Boolean,
    onItemClick: (ShelfItem, String) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // a song column is 304 of 401 in the Figma, so the next one peeks in from the edge
        val columnWidth = if (maxWidth * 0.475f >= 320.dp) maxWidth * 0.475f else maxWidth * 0.76f
        val rows = minOf(LIST_ROWS, row.items.size)
        val rowSpacing = 6.dp
        LazyHorizontalGrid(
            rows = GridCells.Fixed(rows),
            horizontalArrangement = Arrangement.spacedBy(ExploreCardSpacing),
            verticalArrangement = Arrangement.spacedBy(rowSpacing),
            contentPadding = PaddingValues(horizontal = ExploreContentInset, vertical = 8.dp),
            modifier = Modifier.height(exploreRowHeight() * rows + rowSpacing * (rows - 1) + 16.dp),
        ) {
            itemsIndexed(row.items, key = { index, _ -> "${row.id}:$index" }) { index, item ->
                ExploreTrackRow(
                    thumbnailUrl = item.thumbnailUrl,
                    title = item.title,
                    subtitle = item.subtitle,
                    rank = if (ranked) index + 1 else null,
                    onClick = { onItemClick(item, title) },
                    onLongClick = { onItemLongPress(item) },
                    modifier = Modifier
                        .width(columnWidth)
                        .revealOnAppear(key = "${row.id}:$index", seenState = seen, enabled = true, cascade = true),
                )
            }
        }
    }
}

/** Mixes and charts: the cover fills the card and the name sits on it (Mochy's All Time Hits card). */
@Composable
private fun ExploreOverlayCard(item: ShelfItem, size: Dp, rank: Int?, modifier: Modifier) {
    Box(modifier.size(size).clip(CardShape).background(boneColor())) {
        AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(Scrim))
        if (rank != null) {
            Text(
                text = rank.toString(),
                style = ExploreRankStyle.copy(fontSize = 34.sp),
                color = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 8.dp),
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(
                text = item.title,
                style = ExploreCardTitleStyle.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotEmpty()) {
                Text(
                    text = item.subtitle,
                    style = ExploreCardSubtitleStyle,
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * From the community: Mochy's tall playlist card, big title at the foot. Mochy fans five of the
 * playlist's songs over it; a home shelf carries only the playlist's cover, so that fills it.
 */
@Composable
private fun ExploreCommunityCard(item: ShelfItem, modifier: Modifier) {
    Box(
        modifier
            .width(CommunityCardWidth)
            .height(CommunityCardHeight)
            .clip(CardShape)
            .background(boneColor()),
    ) {
        AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.7f), Color.Black.copy(alpha = 0.9f)),
                ),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 28.dp, end = 16.dp)) {
            Text(
                text = item.title,
                style = ExploreTitleStyle.copy(fontSize = 32.sp, lineHeight = 36.sp),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotEmpty()) {
                Text(
                    text = item.subtitle,
                    style = ExploreCardSubtitleStyle,
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Music videos and live shows: Mochy's wide banner, title over the top of the frame. */
@Composable
private fun ExploreVideoCard(item: ShelfItem, width: Dp, modifier: Modifier) {
    var useFallback by remember(item.videoId) { mutableStateOf(item.videoId == null) }
    Box(
        modifier
            .width(width)
            .height(width / VideoAspect)
            .clip(CardShape)
            .background(boneColor()),
    ) {
        AsyncImage(
            // the shelf's own thumbnail is small and often letterboxed; YouTube's 720p frame first
            model = if (useFallback) item.thumbnailUrl else "https://i.ytimg.com/vi/${item.videoId}/hq720.jpg",
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { if (!useFallback) useFallback = true },
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)),
            ),
        )
        Column(Modifier.padding(start = 18.dp, top = 16.dp, end = 18.dp)) {
            Text(
                text = item.title,
                style = ExploreCardTitleStyle.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 20.sp),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = item.subtitle,
                    style = ExploreCardSubtitleStyle,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Find your mood: every mood and activity tile, each starting that mood's station. */
@Composable
internal fun ExploreMoodsRow(onMoodClick: (TopPickMood, String) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(ExploreCardSpacing),
        contentPadding = PaddingValues(horizontal = ExploreContentInset, vertical = 8.dp),
    ) {
        items(TopPickMood.entries, key = { it.name }) { mood ->
            MoodTile(mood, onMoodClick, Modifier.width(ExploreCardSize))
        }
    }
}
