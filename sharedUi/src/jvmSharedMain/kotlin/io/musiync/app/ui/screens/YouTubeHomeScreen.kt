package io.musiync.app.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.musiync.app.data.innertube.FeedChip
import io.musiync.app.data.innertube.FeedVideo
import io.musiync.app.ui.components.PAGE_GUTTER
import io.musiync.app.ui.components.PillSegmentedControl
import io.musiync.app.ui.components.PullToRefresh
import io.musiync.app.ui.components.VideoCard
import io.musiync.app.ui.components.songListSkeleton

/**
 * Home as youtube.com draws it: the topic chips, then one column of video
 * cards (Project-Musiync's), more loaded near the end. The feed itself is
 * YouTube's own recommendations; see Innertube.youtubeBrowse.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeHomeScreen(
    videos: List<FeedVideo>,
    chips: List<FeedChip>,
    selectedChip: String?,
    loading: Boolean,
    loadingMore: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    onChip: (FeedChip) -> Unit,
    onVideoClick: (FeedVideo) -> Unit,
    onVideoLongPress: (FeedVideo) -> Unit,
    onChannelClick: (FeedVideo) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    currentVideoId: String? = null,
) {
    LaunchedEffect(listState, videos.size) {
        snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) to layout.totalItemsCount
        }.collect { (last, total) -> if (total > 0 && last >= total - 4) onLoadMore() }
    }
    PullToRefresh(refreshing = refreshing, onRefresh = onRefresh, state = pullState, modifier = modifier) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
            if (chips.isNotEmpty()) {
                item(key = "chips") {
                    val selected = chips.indexOfFirst { it.title == selectedChip }
                        .takeIf { it >= 0 } ?: chips.indexOfFirst { it.selected }.coerceAtLeast(0)
                    PillSegmentedControl(
                        options = chips.map { it.title },
                        selectedIndex = selected,
                        onSelect = { onChip(chips[it]) },
                        modifier = Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 12.dp),
                    )
                }
            }
            if (loading) {
                songListSkeleton(count = 4, keyPrefix = "skeleton:yt-home")
            } else {
                items(videos, key = { "yt:${it.videoId}" }) { video ->
                    VideoCard(
                        title = video.title,
                        channel = video.channel,
                        meta = listOfNotNull(video.viewsText, video.publishedText).joinToString(" ~ "),
                        thumbnailUrl = video.thumbnailUrl,
                        avatarUrl = video.channelAvatarUrl,
                        durationText = video.durationText,
                        isLive = video.isLive,
                        isCurrent = video.videoId == currentVideoId,
                        onClick = { onVideoClick(video) },
                        onLongPress = { onVideoLongPress(video) },
                        onChannelClick = video.channelId?.let { { onChannelClick(video) } },
                    )
                }
                if (loadingMore) songListSkeleton(count = 2, keyPrefix = "skeleton:yt-home:more")
            }
        }
    }
}
