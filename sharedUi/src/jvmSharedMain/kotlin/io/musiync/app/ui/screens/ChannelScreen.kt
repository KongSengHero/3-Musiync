package io.musiync.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.musiync.app.data.innertube.ChannelHeader
import io.musiync.app.data.innertube.ChannelItem
import io.musiync.app.data.innertube.ChannelPage
import io.musiync.app.data.innertube.ChannelSection
import io.musiync.app.data.innertube.ChannelTab
import io.musiync.app.data.innertube.FeedChip
import io.musiync.app.data.innertube.FeedVideo
import io.musiync.app.ui.components.PAGE_GUTTER
import io.musiync.app.ui.components.VideoCard
import io.musiync.app.ui.components.longPressMenuClickable
import kotlinx.coroutines.launch

/** What the channel page needs from the app: its requests and where taps go. */
class ChannelActions(
    /** The page, or one of its tabs by params; null when it could not be had. */
    val load: suspend (channelId: String, params: String?) -> ChannelPage?,
    /** A continuation: more rows, or a sort chip's rows. */
    val loadMore: suspend (token: String) -> ChannelPage?,
    /** True when YouTube took it. */
    val subscribe: suspend (channelId: String, subscribe: Boolean) -> Boolean,
    val onVideo: (FeedVideo) -> Unit,
    val onVideoMore: (FeedVideo) -> Unit,
    val onShort: (videoId: String, title: String) -> Unit,
    val onPlaylist: (ChannelItem.Playlist) -> Unit,
    val onChannel: (channelId: String, title: String) -> Unit,
    /** A video picked from inside a YouTube playlist, so its watch page can show the playlist. */
    val onPlaylistVideo: (FeedVideo, playlistId: String) -> Unit = { video, _ -> onVideo(video) },
    /** The playlist card's ⋮: the app's playlist menu. */
    val onPlaylistMore: (ChannelItem.Playlist) -> Unit = {},
)

private class TabState(
    val sections: List<ChannelSection> = emptyList(),
    val items: List<ChannelItem> = emptyList(),
    val chips: List<FeedChip> = emptyList(),
    val selectedChip: String? = null,
    val continuation: String? = null,
    val loading: Boolean = true,
    val failed: Boolean = false,
    val loadingMore: Boolean = false,
)

/**
 * A YouTube channel the way the YouTube app lays it out: the banner, the
 * avatar beside the name and its numbers, the description and links, the
 * Subscribe pill, then the tabs, each its own list.
 */
@Composable
fun ChannelScreen(
    channelId: String,
    actions: ChannelActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var header by remember(channelId) { mutableStateOf<ChannelHeader?>(null) }
    var tabs by remember(channelId) { mutableStateOf<List<ChannelTab>>(emptyList()) }
    var selected by remember(channelId) { mutableIntStateOf(0) }
    var subscribed by remember(channelId) { mutableStateOf<Boolean?>(null) }
    var firstFailed by remember(channelId) { mutableStateOf(false) }
    val tabStates = remember(channelId) { mutableStateMapOf<Int, TabState>() }

    fun stateOf(page: ChannelPage, chip: String? = null) = TabState(
        sections = page.sections,
        items = page.items,
        chips = page.chips,
        selectedChip = chip ?: page.chips.firstOrNull { it.selected }?.title ?: page.chips.firstOrNull()?.title,
        continuation = page.continuation,
        loading = false,
    )

    fun loadTab(index: Int) {
        val tab = tabs.getOrNull(index) ?: return
        tabStates[index] = TabState()
        scope.launch {
            val page = actions.load(channelId, tab.params)
            tabStates[index] = page?.let { stateOf(it) } ?: TabState(loading = false, failed = true)
        }
    }

    fun loadFirst() {
        firstFailed = false
        scope.launch {
            val page = actions.load(channelId, null)
            if (page == null) {
                firstFailed = true
                return@launch
            }
            header = page.header
            subscribed = page.header?.subscribed
            tabs = page.tabs
            selected = page.tabs.indexOfFirst { it.selected }.coerceAtLeast(0)
            tabStates[selected] = stateOf(page)
        }
    }

    LaunchedEffect(channelId) { if (header == null) loadFirst() }

    val current = tabStates[selected]
    // More rows as the end comes into view.
    LaunchedEffect(listState, selected, current?.continuation) {
        snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 4
        }.collect { nearEnd ->
            val state = tabStates[selected] ?: return@collect
            val token = state.continuation ?: return@collect
            if (!nearEnd || state.loadingMore || state.loading) return@collect
            val tab = selected
            tabStates[tab] = TabState(state.sections, state.items, state.chips, state.selectedChip, token, false, false, true)
            val more = actions.loadMore(token)
            val now = tabStates[tab] ?: return@collect
            tabStates[tab] = TabState(
                now.sections, now.items + more?.items.orEmpty(), now.chips, now.selectedChip,
                more?.continuation, false, false, false,
            )
        }
    }

    LazyColumn(state = listState, modifier = modifier.fillMaxSize(), contentPadding = contentPadding) {
        val head = header
        when {
            head != null -> item(key = "header") {
                HeaderView(head, subscribed) {
                    val want = subscribed != true
                    subscribed = want
                    scope.launch { if (!actions.subscribe(channelId, want)) subscribed = !want }
                }
            }
            firstFailed -> item(key = "retry") { Retry { loadFirst() } }
            else -> item(key = "loading") { Loading() }
        }
        if (tabs.isNotEmpty()) {
            item(key = "tabs") {
                TabsRow(tabs, selected) { index ->
                    selected = index
                    if (tabStates[index]?.failed != false) loadTab(index)
                }
            }
        }
        val state = current ?: return@LazyColumn
        when {
            state.loading -> item(key = "tab-loading") { Loading() }
            state.failed -> item(key = "tab-retry") { Retry { loadTab(selected) } }
            else -> tabContent(
                tabTitle = tabs.getOrNull(selected)?.title.orEmpty(),
                state = state,
                actions = actions,
                onChip = { chip ->
                    val token = chip.token ?: return@tabContent
                    val tab = selected
                    tabStates[tab] = TabState(chips = state.chips, selectedChip = chip.title)
                    scope.launch {
                        val page = actions.loadMore(token)
                        tabStates[tab] = page?.let {
                            TabState(it.sections, it.items, state.chips, chip.title, it.continuation, false)
                        } ?: state
                    }
                },
                onSubscribe = { id, want -> scope.launch { actions.subscribe(id, want) } },
            )
        }
    }
}

private fun LazyListScope.tabContent(
    tabTitle: String,
    state: TabState,
    actions: ChannelActions,
    onChip: (FeedChip) -> Unit,
    onSubscribe: (String, Boolean) -> Unit,
) {
    if (state.chips.isNotEmpty()) {
        item(key = "chips") { SortChips(state.chips, state.selectedChip, onChip) }
    }
    state.sections.forEachIndexed { index, section ->
        section(index, section, actions, onSubscribe)
    }
    val shorts = state.items.filterIsInstance<ChannelItem.Short>()
    if (shorts.isNotEmpty() && shorts.size == state.items.size) {
        shorts.chunked(3).forEachIndexed { row, three ->
            item(key = "shorts:$tabTitle:$row") { ShortsRow(three, actions) }
        }
    } else {
        state.items.forEachIndexed { index, item ->
            item(key = "item:$tabTitle:$index") { ItemRow(item, actions, onSubscribe) }
        }
    }
    if (state.loadingMore) item(key = "more") { Loading() }
    if (state.sections.isEmpty() && state.items.isEmpty()) {
        item(key = "empty") {
            Text(
                "Nothing here yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
        }
    }
}

/** A Home shelf: its heading, then four rows and a chevron for the rest — or a row of Shorts, or channels. */
private fun LazyListScope.section(index: Int, section: ChannelSection, actions: ChannelActions, onSubscribe: (String, Boolean) -> Unit) {
    val featured = section.title == null
    if (featured) {
        val video = (section.items.firstOrNull() as? ChannelItem.Video)?.video ?: return
        item(key = "featured:$index") {
            VideoCard(
                title = video.title,
                channel = video.channel,
                meta = listOfNotNull(video.viewsText, video.publishedText).joinToString(" · "),
                thumbnailUrl = video.thumbnailUrl,
                avatarUrl = null,
                onClick = { actions.onVideo(video) },
                onLongPress = { actions.onVideoMore(video) },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        return
    }
    item(key = "section-title:$index") { SectionTitle(section.title.orEmpty(), section.subtitle) }
    val shorts = section.items.filterIsInstance<ChannelItem.Short>()
    if (shorts.size == section.items.size) {
        item(key = "section-shorts:$index") { ShortsRow(shorts.take(3), actions) }
        return
    }
    item(key = "section-body:$index") {
        var open by remember { mutableStateOf(false) }
        val channels = section.items.all { it is ChannelItem.Channel }
        val shown = if (open || channels) section.items else section.items.take(4)
        Column {
            shown.forEach { ItemRow(it, actions, onSubscribe) }
            if (!channels && section.items.size > 4 && !open) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Show more",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { open = true }
                        .padding(vertical = 12.dp)
                        .size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun ItemRow(item: ChannelItem, actions: ChannelActions, onSubscribe: (String, Boolean) -> Unit) {
    when (item) {
        is ChannelItem.Video -> CompactVideoRow(item.video, actions)
        is ChannelItem.Playlist -> CompactPlaylistRow(item) { actions.onPlaylist(item) }
        is ChannelItem.Channel -> ChannelRow(item, onOpen = { actions.onChannel(item.channelId, item.title) }, onSubscribe = onSubscribe)
        is ChannelItem.Post -> PostCard(item)
        is ChannelItem.Short -> ShortsRow(listOf(item), actions)
    }
}

@Composable
private fun HeaderView(header: ChannelHeader, subscribed: Boolean?, onSubscribe: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    Column(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        header.bannerUrl?.let {
            AsyncImage(
                model = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(3.66f).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            AsyncImage(
                model = header.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(80.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        header.title,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.W700),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (header.verified) {
                        Icon(Icons.Rounded.Verified, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                    }
                }
                header.handle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface) }
                if (header.stats.isNotEmpty()) {
                    Text(header.stats.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = dim)
                }
            }
        }
        header.description?.takeIf { it.isNotBlank() }?.let { text ->
            Text(
                text = if (expanded) text else text.lineSequence().first() + "  ...more",
                style = MaterialTheme.typography.bodyMedium,
                color = dim,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { expanded = !expanded },
            )
        }
        header.links?.let { links ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                Text(links, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            }
        }
        SubscribePill(subscribed == true, wide = true, onClick = onSubscribe)
    }
}

@Composable
private fun SubscribePill(subscribed: Boolean, wide: Boolean, onClick: () -> Unit) {
    val bg = if (subscribed) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.onSurface
    val fg = if (subscribed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .then(if (wide) Modifier.fillMaxWidth().height(44.dp) else Modifier.height(36.dp))
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        if (subscribed) {
            Icon(Icons.Rounded.NotificationsOff, null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(if (subscribed) "Subscribed" else "Subscribe", style = MaterialTheme.typography.titleMedium, color = fg)
        if (subscribed && wide) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = fg, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun TabsRow(tabs: List<ChannelTab>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = PAGE_GUTTER)
            .padding(top = 16.dp),
    ) {
        tabs.forEachIndexed { index, tab ->
            val on = index == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelect(index) },
            ) {
                Text(
                    tab.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 10.dp),
                )
                Box(
                    Modifier.height(2.dp).width(48.dp).clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.onSurface else Color.Transparent),
                )
            }
        }
    }
}

@Composable
private fun SortChips(chips: List<FeedChip>, selected: String?, onChip: (FeedChip) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
    ) {
        chips.forEach { chip ->
            val on = chip.title == selected
            Text(
                chip.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { if (!on) onChip(chip) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String?) {
    Column(Modifier.fillMaxWidth().padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 24.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp))
        }
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), maxLines = 2)
        }
    }
}

/** The compact row YouTube uses on a channel: the thumbnail on the left, words on the right, ⋯. */
@Composable
internal fun CompactVideoRow(video: FeedVideo, actions: ChannelActions) {
    CompactRow(
        thumbnailUrl = video.thumbnailUrl,
        badge = video.durationText ?: if (video.isLive) "LIVE" else null,
        music = video.isMusic,
        stacked = false,
        title = video.title,
        lines = listOfNotNull(
            video.channel.takeIf { it.isNotBlank() },
            listOfNotNull(video.viewsText?.removeSuffix(" views"), video.publishedText).joinToString(" · ").takeIf { it.isNotBlank() },
        ),
        onClick = { actions.onVideo(video) },
        onMore = { actions.onVideoMore(video) },
    )
}

@Composable
private fun CompactPlaylistRow(list: ChannelItem.Playlist, onClick: () -> Unit) {
    CompactRow(
        thumbnailUrl = list.thumbnailUrl,
        badge = list.countText?.substringBefore(' '),
        music = list.isAlbum,
        stacked = true,
        title = list.title,
        lines = listOf(list.subtitle).filter { it.isNotBlank() },
        onClick = onClick,
        onMore = null,
    )
}

@Composable
private fun CompactRow(
    thumbnailUrl: String?,
    badge: String?,
    music: Boolean,
    stacked: Boolean,
    title: String,
    lines: List<String>,
    onClick: () -> Unit,
    onMore: (() -> Unit)?,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .longPressMenuClickable(onClick = onClick, onLongClick = onMore)
            .padding(start = PAGE_GUTTER, end = 4.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Column(Modifier.weight(0.42f)) {
            if (stacked) {
                Box(
                    Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(4.dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)),
                )
            }
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                if (badge != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                            .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        when {
                            stacked && !music -> Icon(Icons.Rounded.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            music -> Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                        Text(badge, style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }
        Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            lines.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onMore != null) {
            Icon(
                Icons.Rounded.MoreHoriz,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onMore).padding(4.dp),
            )
        }
    }
}

/** Shorts three across, edge to edge, at 9:16, the count of views over the bottom. */
@Composable
private fun ShortsRow(shorts: List<ChannelItem.Short>, actions: ChannelActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
        repeat(3) { i ->
            val short = shorts.getOrNull(i)
            Box(Modifier.weight(1f).aspectRatio(9f / 16f)) {
                if (short != null) {
                    AsyncImage(
                        short.thumbnailUrl,
                        null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { actions.onShort(short.videoId, short.title) },
                    )
                    short.viewsText?.let {
                        Text(
                            it,
                            style = TextStyle(
                                fontSize = 14.sp,
                                color = Color.White,
                                shadow = Shadow(Color.Black, blurRadius = 6f),
                            ),
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChannelRow(channel: ChannelItem.Channel, onOpen: () -> Unit, onSubscribe: (String, Boolean) -> Unit) {
    var subscribed by remember(channel.channelId) { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        AsyncImage(
            channel.avatarUrl,
            null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(Modifier.weight(1f)) {
            Text(channel.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            listOfNotNull(channel.handle, channel.subscribersText).forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), maxLines = 1)
            }
        }
        SubscribePill(subscribed, wide = false) {
            subscribed = !subscribed
            onSubscribe(channel.channelId, subscribed)
        }
    }
}

@Composable
private fun PostCard(post: ChannelItem.Post) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        post.publishedText?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
        Text(post.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 8, overflow = TextOverflow.Ellipsis)
        post.imageUrl?.let {
            AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)))
        }
        post.likesText?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.ThumbUp, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
    }
}

@Composable
private fun Retry(onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            "Couldn't load. Tap to retry",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clip(CircleShape).clickable(onClick = onRetry).padding(12.dp),
        )
    }
}

/**
 * A plain youtube.com list — Watch later, watch history: the compact video
 * rows of a channel page, more loaded near the end. [browseId] is the page.
 */
@Composable
fun YouTubeListScreen(
    browseId: String,
    actions: ChannelActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var videos by remember(browseId) { mutableStateOf<List<FeedVideo>?>(null) }
    var failed by remember(browseId) { mutableStateOf(false) }
    var token by remember(browseId) { mutableStateOf<String?>(null) }
    var loadingMore by remember(browseId) { mutableStateOf(false) }

    fun ChannelPage.videos() = (items + sections.flatMap { it.items })
        .filterIsInstance<ChannelItem.Video>().map { it.video }

    fun load() {
        failed = false
        scope.launch {
            val page = actions.load(browseId, null)
            if (page == null) failed = true else {
                videos = page.videos()
                token = page.continuation
            }
        }
    }
    LaunchedEffect(browseId) { if (videos == null) load() }
    LaunchedEffect(listState, token) {
        snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 4
        }.collect { nearEnd ->
            val next = token ?: return@collect
            if (!nearEnd || loadingMore) return@collect
            loadingMore = true
            val more = actions.loadMore(next)
            val seen = videos.orEmpty().mapTo(HashSet()) { it.videoId }
            videos = videos.orEmpty() + more?.videos().orEmpty().filter { it.videoId !in seen }
            token = more?.continuation
            loadingMore = false
        }
    }

    LazyColumn(state = listState, modifier = modifier.fillMaxSize(), contentPadding = contentPadding) {
        val shown = videos
        when {
            failed -> item(key = "retry") { Retry { load() } }
            shown == null -> item(key = "loading") { Loading() }
            shown.isEmpty() -> item(key = "empty") {
                Text(
                    "Nothing here yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
            else -> {
                shown.forEachIndexed { index, video ->
                    item(key = "v:$index:${video.videoId}") { CompactVideoRow(video, actions) }
                }
                if (loadingMore) item(key = "more") { Loading() }
            }
        }
    }
}
