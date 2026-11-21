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
import io.musiync.app.data.innertube.FeedVideo
import io.musiync.app.ui.components.PAGE_GUTTER
import io.musiync.app.ui.components.PullToRefresh
import io.musiync.app.ui.components.VideoCard
import io.musiync.app.ui.components.videoCardSkeleton

/**
 * Home as youtube.com draws it: the topic chips, then one column of video
 * cards (Project-Musiync's), more loaded near the end. The feed itself is
 * YouTube's own recommendations; see Innertube.youtubeBrowse.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeHomeScreen(
    videos: List<FeedVideo>,
    loading: Boolean,
    loadingMore: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    onVideoClick: (FeedVideo) -> Unit,
    onVideoLongPress: (FeedVideo) -> Unit,
    onChannelClick: (FeedVideo) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    currentVideoId: String? = null,
    /** Drawn above the videos, scrolling with them (the Subscriptions tab's channel row). */
    header: (@Composable () -> Unit)? = null,
) {
    LaunchedEffect(listState, videos.size) {
        snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) to layout.totalItemsCount
        }.collect { (last, total) -> if (total > 0 && last >= total - 4) onLoadMore() }
    }
    PullToRefresh(refreshing = refreshing, onRefresh = onRefresh, state = pullState, modifier = modifier) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
            header?.let { item(key = "header") { it() } }
            if (loading) {
                videoCardSkeleton(count = 3, keyPrefix = "skeleton:yt-home")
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
                if (loadingMore) videoCardSkeleton(count = 1, keyPrefix = "skeleton:yt-home:more")
            }
        }
    }
}
