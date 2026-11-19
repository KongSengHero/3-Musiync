package io.musiync.app.ui.explore

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.musiync.app.R
import io.musiync.app.data.model.ShelfItem
import io.musiync.app.data.model.Song
import io.musiync.app.data.model.TopPick
import io.musiync.app.data.model.TopPickMood
import io.musiync.app.ui.screens.CardText
import io.musiync.app.ui.screens.cardText
import io.musiync.app.ui.components.PullToRefresh

/** The Explore tab: Mochy's Home (hero carousel, then card rows and track grids), fed from BitChord's data. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    rows: List<ExploreRow>,
    hero: List<TopPick>,
    loading: Boolean,
    listState: LazyListState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    onItemClick: (ShelfItem, String) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onSongClick: (List<Song>, Int, String) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onTopPickClick: (TopPick, String) -> Unit,
    onTopPickLongPress: (TopPick) -> Unit,
    modifier: Modifier = Modifier,
    /** Top Picks still building: the hero keeps its bones even once other rows are in. */
    heroLoading: Boolean = false,
    /** Which reveals already played; pass one remembered above the tab to keep it across tab switches. */
    revealSeen: RevealSeenState = rememberRevealSeenState(),
    /** A mood tile was tapped: play that mood's station. */
    onMoodClick: (TopPickMood, String) -> Unit = { _, _ -> },
    /** The list reached its end: fetch Home's next page of shelves, which land here as rows. */
    onLoadMore: () -> Unit = {},
) {
    val heroHeightPx = with(LocalDensity.current) { exploreHeroHeight().toPx() }
    val seen = revealSeen
    val listenLabel = stringResource(R.string.explore_hero_listen)
    // the hero's callbacks index into this same list; each says what Home's Top Picks card says
    val slides = hero.map { it.toSlide(cardText(it, listenerName = null), listenLabel) }

    PullToRefresh(refreshing = refreshing, onRefresh = onRefresh, state = pullState, modifier = modifier) {
        LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
            // no Top Picks and nothing loading: skip the hero rather than leave an empty block
            if (hero.isNotEmpty() || heroLoading || loading) item(key = "hero") {
                ExploreHero(
                    slides = slides,
                    loading = heroLoading || loading,
                    onSlideClick = { onTopPickClick(hero[it], slides[it].title) },
                    onSlideLongClick = { onTopPickLongPress(hero[it]) },
                    scrollProgress = {
                        if (listState.firstVisibleItemIndex == 0) {
                            (listState.firstVisibleItemScrollOffset / heroHeightPx).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                    },
                )
            }
            if (rows.isEmpty()) {
                item(key = "placeholder") {
                    if (loading) {
                        BonesHost(Modifier.padding(top = 24.dp)) {
                            ExploreSectionBones()
                            Spacer(Modifier.height(28.dp))
                            ExploreSectionBones()
                        }
                    } else {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.nothing_to_explore),
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.69f),
                            )
                        }
                    }
                }
            }
            rows.forEach { row ->
                item(key = "${row.id}:title") {
                    ExploreSectionTitle(title = row.heading(), label = (row as? ExploreRow.Cards)?.label, modifier = Modifier.padding(top = 24.dp).semantics(mergeDescendants = true) { heading() })
                }
                item(key = row.id) {
                    val title = row.heading()
                    when (row) {
                        is ExploreRow.Cards ->
                            if (row.kind == ExploreKind.YOUTUBE || row.title == null) {
                                ExploreCardsRow(row, title, seen, onItemClick, onItemLongPress)
                            } else {
                                ExploreYouTubeRow(row, title, seen, onItemClick, onItemLongPress)
                            }
                        is ExploreRow.Tracks -> ExploreTracksGrid(row, title, seen, onSongClick, onSongLongPress)
                        ExploreRow.Moods -> ExploreMoodsRow(onMoodClick)
                    }
                }
            }
            // composed only once scrolled to: Home's next page is asked for as the end comes into view
            if (rows.isNotEmpty()) item(key = "load_more") {
                LaunchedEffect(rows.size) { onLoadMore() }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun TopPick.toSlide(text: CardText, actionLabel: String) = HeroSlide(
    key = title + kind.name,
    title = text.title.ifBlank { text.eyebrow },
    subtitle = if (text.title.isBlank()) "" else text.eyebrow,
    imageUrl = images.firstOrNull(),
    actionLabel = actionLabel,
)

@Composable
private fun ExploreRow.heading(): String = when (kind) {
    ExploreKind.SPEED_DIAL -> stringResource(R.string.explore_speed_dial)
    ExploreKind.RECENTLY_PLAYED -> stringResource(R.string.explore_recently_played)
    ExploreKind.MOST_PLAYED -> stringResource(R.string.explore_most_played)
    ExploreKind.HISTORY -> stringResource(R.string.history)
    ExploreKind.ARTISTS -> stringResource(R.string.artists)
    ExploreKind.MOODS -> stringResource(R.string.find_your_mood)
    ExploreKind.YOUR_PLAYLISTS -> stringResource(R.string.your_playlists)
    ExploreKind.FORGOTTEN_FAVORITES -> stringResource(R.string.explore_forgotten_favorites)
    // YouTube's shelves carry their own heading
    else -> (this as? ExploreRow.Cards)?.title.orEmpty()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExploreCardsRow(
    row: ExploreRow.Cards,
    title: String,
    seen: RevealSeenState,
    onItemClick: (ShelfItem, String) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(ExploreCardSpacing),
        // vertical room for the card highlight, which spills 7dp past the card
        contentPadding = PaddingValues(horizontal = ExploreContentInset, vertical = 8.dp),
    ) {
        // keyed by position: history and liked songs can hold the same track twice
        itemsIndexed(row.items, key = { index, _ -> "${row.id}:$index" }) { index, item ->
            ExploreCoverCard(
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                circular = row.circular,
                modifier = Modifier
                    .revealOnAppear(key = "${row.id}:$index", seenState = seen, enabled = true, cascade = true)
                    .combinedClickable(
                        interactionSource = null,
                        indication = exploreCardHighlight(),
                        onClick = { onItemClick(item, title) },
                        onLongClick = { onItemLongPress(item) },
                    ),
            )
        }
    }
}

@Composable
private fun ExploreTracksGrid(
    row: ExploreRow.Tracks,
    title: String,
    seen: RevealSeenState,
    onSongClick: (List<Song>, Int, String) -> Unit,
    onSongLongPress: (Song) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = ExploreContentInset, vertical = 8.dp),
    ) {
        row.songs.chunked(2).forEachIndexed { line, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(ExploreCardSpacing)) {
                pair.forEachIndexed { column, song ->
                    val index = line * 2 + column
                    ExploreTrackRow(
                        thumbnailUrl = song.thumbnailUrl,
                        title = song.title,
                        subtitle = song.artist,
                        onClick = { onSongClick(row.songs, index, title) },
                        onLongClick = { onSongLongPress(song) },
                        modifier = Modifier
                            .weight(1f)
                            .revealOnAppear(key = "${row.id}:$index", seenState = seen, enabled = true, cascade = true),
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
