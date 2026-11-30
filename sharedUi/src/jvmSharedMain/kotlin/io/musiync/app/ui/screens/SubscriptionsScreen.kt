package io.musiync.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.musiync.app.data.innertube.ChannelItem
import io.musiync.app.data.innertube.FeedChannel
import io.musiync.app.data.innertube.FeedVideo
import io.musiync.app.ui.components.PAGE_GUTTER
import io.musiync.app.ui.components.PullToRefresh
import io.musiync.app.ui.components.VideoCard
import io.musiync.app.ui.components.videoCardSkeleton
import io.musiync.app.ui.theme.AppCornerShape

/** youtube.com's blue, for the "All" link beside the channels. */
private val YouTubeBlue = Color(0xFF3EA6FF)

/** The filter chips over the feed, as YouTube's app shows them. */
private val SUBSCRIPTION_CHIPS = listOf("All", "Today", "Videos", "Shorts", "Live", "Posts")

private val RECENT = Regex("""\b(second|minute|hour)s?\b""", RegexOption.IGNORE_CASE)

private fun FeedVideo.live(): Boolean = isLive || publishedText?.startsWith("Streamed", ignoreCase = true) == true

private fun published(item: ChannelItem): String? = when (item) {
    is ChannelItem.Video -> item.video.publishedText
    is ChannelItem.Post -> item.publishedText
    else -> null
}

/** Which rows a chip keeps. Pure, so the filter is the same however the feed was loaded. */
internal fun subscriptionsFilter(chip: String, items: List<ChannelItem>): List<ChannelItem> = when (chip) {
    "Today" -> items.filter { published(it)?.let(RECENT::containsMatchIn) == true }
    "Videos" -> items.filter { it is ChannelItem.Video && !it.video.live() }
    "Live" -> items.filter { it is ChannelItem.Video && it.video.live() }
    "Posts" -> items.filterIsInstance<ChannelItem.Post>()
    else -> items
}

/**
 * The Subscriptions tab as YouTube's app draws it: the channels' avatars with "All" pinned at
 * the right, the filter chips, then the feed — videos and posts, with a Shorts shelf in it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    channels: List<FeedChannel>,
    items: List<ChannelItem>,
    shorts: List<ChannelItem.Short>,
    loading: Boolean,
    loadingMore: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    actions: ChannelActions,
    onAllChannels: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    currentVideoId: String? = null,
) {
    var chip by rememberSaveable { mutableStateOf("All") }
    LaunchedEffect(listState, items.size) {
        snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) to layout.totalItemsCount
        }.collect { (last, total) -> if (total > 0 && last >= total - 4) onLoadMore() }
    }
    val shown = remember(chip, items) { subscriptionsFilter(chip, items) }
    PullToRefresh(refreshing = false, onRefresh = onRefresh, state = pullState, modifier = modifier) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
            if (channels.isNotEmpty()) item(key = "channels") { ChannelAvatarsRow(channels, actions, onAllChannels) }
            item(key = "chips") { FilterChips(SUBSCRIPTION_CHIPS, chip) { chip = it } }
            when {
                loading -> videoCardSkeleton(count = 3, keyPrefix = "skeleton:subs")
                chip == "Shorts" -> {
                    items(shorts.chunked(2), key = { "shorts:" + it.first().videoId }) { pair ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { ShortTile(it, actions, Modifier.weight(1f)) }
                            if (pair.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                }
                else -> {
                    shown.forEachIndexed { index, entry ->
                        // YouTube deals the Shorts shelf in after the first couple of uploads.
                        if (chip == "All" && index == 2 && shorts.isNotEmpty()) {
                            item(key = "shorts-shelf") { ShortsShelf(shorts, actions) }
                        }
                        when (entry) {
                            is ChannelItem.Video -> item(key = "v:" + entry.video.videoId) {
                                val video = entry.video
                                VideoCard(
                                    title = video.title,
                                    channel = video.channel,
                                    meta = listOfNotNull(video.viewsText, video.publishedText).joinToString(" ~ "),
                                    thumbnailUrl = video.thumbnailUrl,
                                    avatarUrl = video.channelAvatarUrl,
                                    durationText = video.durationText,
                                    isLive = video.isLive,
                                    isCurrent = video.videoId == currentVideoId,
                                    onClick = { actions.onVideo(video) },
                                    onLongPress = { actions.onVideoMore(video) },
                                    onChannelClick = video.channelId?.let { id -> { actions.onChannel(id, video.channel) } },
                                )
                            }
                            is ChannelItem.Post -> item(key = "p:$index:" + entry.text.hashCode()) { PostCard(entry) }
                            else -> Unit
                        }
                    }
                    if (chip == "All" && shown.size <= 2 && shorts.isNotEmpty()) {
                        item(key = "shorts-shelf") { ShortsShelf(shorts, actions) }
                    }
                    if (loadingMore) videoCardSkeleton(count = 1, keyPrefix = "skeleton:subs:more")
                }
            }
        }
    }
}

/** The subscribed channels' avatars, names under them, and "All" held at the right edge. */
@Composable
private fun ChannelAvatarsRow(channels: List<FeedChannel>, actions: ChannelActions, onAll: () -> Unit) {
    val page = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        LazyRow(
            contentPadding = PaddingValues(start = PAGE_GUTTER, end = 72.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(channels, key = { it.channelId }) { channel ->
                Column(
                    Modifier.width(66.dp).clickable { actions.onChannel(channel.channelId, channel.title) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        channel.avatarUrl, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(60.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Text(
                        channel.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        Box(
            Modifier.align(Alignment.CenterEnd).width(72.dp).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(page.copy(alpha = 0f), page, page)))
                .clickable(onClick = onAll),
            contentAlignment = Alignment.Center,
        ) {
            Text("All", color = YouTubeBlue, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 16.dp, bottom = 18.dp))
        }
    }
}

/** YouTube's chips: the chosen one filled light, the rest on a soft grey. */
@Composable
private fun FilterChips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val on = MaterialTheme.colorScheme.onSurface
    LazyRow(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options, key = { it }) { option ->
            val chosen = option == selected
            Text(
                option,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (chosen) MaterialTheme.colorScheme.surface else on,
                modifier = Modifier.clip(AppCornerShape(8.dp))
                    .background(if (chosen) on else on.copy(alpha = 0.1f))
                    .clickable { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/** The Shorts shelf in the feed: tall cards side by side, scrolling sideways. */
@Composable
private fun ShortsShelf(shorts: List<ChannelItem.Short>, actions: ChannelActions) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            "Shorts", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
        )
        LazyRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shorts, key = { it.videoId }) { ShortTile(it, actions, Modifier.width(170.dp)) }
        }
    }
}

@Composable
private fun ShortTile(short: ChannelItem.Short, actions: ChannelActions, modifier: Modifier) {
    Box(
        modifier.aspectRatio(9f / 16f).clip(AppCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { actions.onShort(short.videoId, short.title) },
    ) {
        AsyncImage(short.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            val style = TextStyle(color = Color.White, shadow = Shadow(Color.Black, blurRadius = 6f))
            Text(short.title, style = style.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
            short.viewsText?.let { Text(it, style = style.copy(fontSize = 12.sp)) }
        }
    }
}

/**
 * The page "All" opens: every subscribed channel with its handle and bell, sorted
 * A-Z or in YouTube's own (most relevant) order.
 */
@Composable
fun AllSubscriptionsScreen(
    channels: List<FeedChannel>,
    contentPadding: PaddingValues,
    onOpen: (FeedChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sorts = listOf("A-Z", "Most relevant")
    var sort by rememberSaveable { mutableIntStateOf(0) }
    val sorted = remember(channels, sort) {
        if (sort == 0) channels.sortedBy { it.title.lowercase() } else channels
    }
    val on = MaterialTheme.colorScheme.onSurface
    LazyColumn(modifier.fillMaxSize(), contentPadding = contentPadding) {
        item(key = "sort") {
            Text(
                sorts[sort] + "  ▾", fontSize = 15.sp, color = on,
                modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 10.dp)
                    .clip(AppCornerShape(8.dp)).background(on.copy(alpha = 0.1f))
                    .clickable { sort = (sort + 1) % sorts.size }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        items(sorted, key = { it.channelId }) { channel ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(channel) }.padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AsyncImage(
                    channel.avatarUrl, null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Column(Modifier.weight(1f)) {
                    Text(channel.title, fontSize = 17.sp, color = on, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    channel.handle?.let { Text(it, fontSize = 13.sp, color = on.copy(alpha = 0.6f), maxLines = 1) }
                }
                Row(
                    Modifier.clip(CircleShape).background(on.copy(alpha = 0.1f)).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        when (channel.bell) {
                            "NOTIFICATIONS_ACTIVE" -> Icons.Rounded.NotificationsActive
                            "NOTIFICATIONS_OFF" -> Icons.Rounded.NotificationsOff
                            else -> Icons.Rounded.Notifications
                        },
                        null, tint = on, modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
