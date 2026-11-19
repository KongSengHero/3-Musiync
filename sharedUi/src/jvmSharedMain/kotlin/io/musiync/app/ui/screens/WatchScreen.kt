package io.musiync.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.musiync.app.data.innertube.Comment
import io.musiync.app.data.innertube.CommentsPage
import io.musiync.app.data.innertube.FeedChip
import io.musiync.app.data.innertube.FeedVideo
import io.musiync.app.data.innertube.WatchInfo
import io.musiync.app.playback.PlaybackPosition
import io.musiync.app.ui.player.PlayerPlatform
import io.musiync.app.ui.components.PAGE_GUTTER
import io.musiync.app.ui.components.VideoCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The playing state and controls the watch page drives. */
class WatchPlayer(
    val isPlaying: Boolean,
    val position: PlaybackPosition,
    val durationMs: Long,
    val onPlayPause: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    /** 0..1 of the length. */
    val onSeek: (Float) -> Unit,
)

/** The watch page's requests, and where its taps go. */
class WatchActions(
    val load: suspend (videoId: String, playlistId: String?) -> WatchInfo?,
    /** Comments, a sort of them, more of them, or a comment's replies. */
    val comments: suspend (token: String) -> CommentsPage?,
    /** True when YouTube took it; null clears the rating. */
    val rate: suspend (videoId: String, like: Boolean?) -> Boolean,
    val channel: ChannelActions,
    /** Plays [videos] in order from [index], as the queue — a YouTube playlist. */
    val playList: (videos: List<FeedVideo>, index: Int) -> Unit,
    val share: (videoId: String, title: String) -> Unit,
)

private enum class Panel { DESCRIPTION, COMMENTS, QUEUE }

/**
 * A YouTube video the way the YouTube app shows it: the picture on top with
 * its controls, then the title and numbers, the channel with Subscribe, the
 * actions, the comments box and what to watch next. The description, the
 * comments (and a comment's replies) and the playlist open in a panel under
 * the picture, which keeps playing above it.
 */
@Composable
fun WatchScreen(
    videoId: String,
    playlistId: String?,
    thumbnailUrl: String?,
    player: WatchPlayer,
    actions: WatchActions,
    onCollapse: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var info by remember(videoId) { mutableStateOf<WatchInfo?>(null) }
    var failed by remember(videoId) { mutableStateOf(false) }
    var comments by remember(videoId) { mutableStateOf<CommentsPage?>(null) }
    var panel by remember(videoId) { mutableStateOf<Panel?>(null) }
    var rating by remember(videoId) { mutableStateOf<Boolean?>(null) }
    var subscribed by remember(videoId) { mutableStateOf<Boolean?>(null) }

    fun load() {
        failed = false
        scope.launch {
            val loaded = actions.load(videoId, playlistId)
            if (loaded == null) failed = true
            info = loaded
            subscribed = loaded?.subscribed
            comments = loaded?.commentsToken?.let { actions.comments(it) }
        }
    }
    LaunchedEffect(videoId) { if (info == null) load() }

    BackHandler {
        if (panel != null) panel = null else onCollapse()
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        VideoArea(videoId, thumbnailUrl, player, onCollapse)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val shown = info
            when {
                failed -> Retry { load() }
                shown == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    CircularProgressIndicator(Modifier.padding(32.dp).size(28.dp), strokeWidth = 3.dp)
                }
                else -> Details(
                    info = shown,
                    videoId = videoId,
                    comments = comments,
                    rating = rating,
                    subscribed = subscribed,
                    actions = actions,
                    onOpen = { panel = it },
                    onRate = { want ->
                        val before = rating
                        rating = want
                        scope.launch { if (!actions.rate(videoId, want)) rating = before }
                    },
                    onSubscribe = {
                        val channelId = shown.owner?.channelId ?: return@Details
                        val want = subscribed != true
                        subscribed = want
                        scope.launch { if (!actions.channel.subscribe(channelId, want)) subscribed = !want }
                    },
                )
            }
            val open = panel
            androidx.compose.animation.AnimatedVisibility(
                visible = open != null && shown != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                val current = shown ?: return@AnimatedVisibility
                PanelFrame {
                    when (open) {
                        Panel.DESCRIPTION -> DescriptionPanel(current) { panel = null }
                        Panel.COMMENTS -> CommentsPanel(comments, actions) { panel = null }
                        Panel.QUEUE -> QueuePanel(current, videoId, actions) { panel = null }
                        null -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoArea(videoId: String, thumbnailUrl: String?, player: WatchPlayer, onCollapse: () -> Unit) {
    var controls by remember { mutableStateOf(true) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(controls, player.isPlaying) {
        if (controls && player.isPlaying) {
            delay(3000)
            controls = false
        }
    }
    val fraction = dragFraction
        ?: if (player.durationMs > 0) (player.position.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f) else 0f
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { controls = !controls } },
    ) {
        AsyncImage(thumbnailUrl ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg", null, contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize())
        PlayerPlatform.host.MusicVideo(videoId = videoId, fit = true, onRenderedChanged = {}, modifier = Modifier.matchParentSize())
        AnimatedVisibility(visible = controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.matchParentSize()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown, "Minimize", tint = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(40.dp).clip(CircleShape)
                        .clickable(onClick = onCollapse).padding(6.dp),
                )
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundControl(Icons.Rounded.SkipPrevious, 52, player.onPrevious)
                    RoundControl(if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 64, player.onPlayPause)
                    RoundControl(Icons.Rounded.SkipNext, 52, player.onNext)
                }
                Text(
                    "${clock(player.position.positionMs)} / ${clock(player.durationMs)}",
                    style = MaterialTheme.typography.labelMedium, color = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 14.dp)
                        .clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        // The red bar along the bottom edge; dragged or tapped, it seeks.
        BoxWithConstraints(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(16.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset -> player.onSeek((offset.x / size.width).coerceIn(0f, 1f)) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> dragFraction = (offset.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { dragFraction?.let(player.onSeek); dragFraction = null },
                        onDragCancel = { dragFraction = null },
                    ) { change, _ -> dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) }
                },
        ) {
            val width = maxWidth
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.3f)))
            Box(Modifier.align(Alignment.BottomStart).width(width * fraction).height(3.dp).background(YouTubeRed))
            if (controls || dragFraction != null) {
                Box(
                    Modifier.align(Alignment.BottomStart).offset(x = width * fraction - 7.dp, y = 5.dp)
                        .size(14.dp).clip(CircleShape).background(YouTubeRed),
                )
            }
        }
    }
}

@Composable
private fun RoundControl(icon: androidx.compose.ui.graphics.vector.ImageVector, size: Int, onClick: () -> Unit) {
    Icon(
        icon, null, tint = Color.White,
        modifier = Modifier.size(size.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick).padding((size / 5).dp),
    )
}

@Composable
private fun Details(
    info: WatchInfo,
    videoId: String,
    comments: CommentsPage?,
    rating: Boolean?,
    subscribed: Boolean?,
    actions: WatchActions,
    onOpen: (Panel) -> Unit,
    onRate: (Boolean?) -> Unit,
    onSubscribe: () -> Unit,
) {
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val owner = info.owner
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item(key = "title") {
                Column(
                    Modifier.fillMaxWidth().clickable { onOpen(Panel.DESCRIPTION) }
                        .padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(info.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        owner?.let {
                            Text(it.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                            if (it.verified) Icon(Icons.Rounded.Verified, null, tint = dim, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            listOfNotNull(info.likesText?.let { "$it likes" }, info.viewsShort, info.dateRelative).joinToString("  "),
                            style = MaterialTheme.typography.bodyMedium, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text("more", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            item(key = "actions") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        owner?.avatarUrl, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { owner?.channelId?.let { id -> actions.channel.onChannel(id, owner.name) } },
                    )
                    WatchSubscribe(subscribed == true, onSubscribe)
                    Spacer(Modifier.weight(1f))
                    ActionIcon(if (rating == true) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp) { onRate(if (rating == true) null else true) }
                    ActionIcon(if (rating == false) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown) { onRate(if (rating == false) null else false) }
                    ActionIcon(Icons.Rounded.Share) { actions.share(videoId, info.title) }
                    ActionIcon(Icons.Rounded.MoreHoriz) {
                        actions.channel.onVideoMore(
                            FeedVideo(videoId, info.title, owner?.name.orEmpty(), owner?.avatarUrl, null, null, info.viewsShort, info.dateRelative, false, owner?.channelId),
                        )
                    }
                }
            }
            item(key = "comments") {
                val first = comments?.comments?.firstOrNull()
                Column(
                    Modifier.padding(horizontal = PAGE_GUTTER, vertical = 16.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .clickable { onOpen(Panel.COMMENTS) }.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Comments", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        comments?.countText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = dim) }
                    }
                    if (first != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(first.avatarUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(28.dp).clip(CircleShape))
                            Text(
                                "${first.author}  ${first.text}", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            itemsIndexed(info.related, key = { i, v -> "related:$i:${v.videoId}" }) { _, video ->
                VideoCard(
                    title = video.title,
                    channel = video.channel,
                    meta = listOfNotNull(video.viewsText, video.publishedText).joinToString(" · "),
                    thumbnailUrl = video.thumbnailUrl,
                    avatarUrl = video.channelAvatarUrl,
                    durationText = video.durationText,
                    isLive = video.isLive,
                    onClick = { actions.channel.onVideo(video) },
                    onLongPress = { actions.channel.onVideoMore(video) },
                    onChannelClick = video.channelId?.let { id -> { actions.channel.onChannel(id, video.channel) } },
                )
            }
        }
        // "Next" from the playlist being watched, over the foot of the page.
        info.playlist?.let { list ->
            val next = list.videos.getOrNull(list.currentIndex + 1)
            Row(
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(PAGE_GUTTER).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).clickable { onOpen(Panel.QUEUE) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = MaterialTheme.colorScheme.onSurface)
                Column(Modifier.weight(1f)) {
                    Text(
                        next?.let { "Next: ${it.title}" } ?: list.title,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${list.title} • ${list.currentIndex + 1}/${list.total ?: list.videos.size}",
                        style = MaterialTheme.typography.bodySmall, color = dim, maxLines = 1,
                    )
                }
                Icon(Icons.Rounded.KeyboardArrowUp, null, tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun WatchSubscribe(subscribed: Boolean, onClick: () -> Unit) {
    val bg = if (subscribed) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.onSurface
    val fg = if (subscribed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface
    Row(
        Modifier.height(36.dp).clip(CircleShape).background(bg).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (subscribed) "Subscribed" else "Subscribe", style = MaterialTheme.typography.labelLarge, color = fg)
        if (subscribed) Icon(Icons.Rounded.KeyboardArrowDown, null, tint = fg, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ActionIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick).padding(8.dp))
}

/** The panel under the picture: a handle, then whatever was opened. */
@Composable
private fun PanelFrame(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally).width(40.dp).height(4.dp)
                .clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)),
        )
        content()
    }
}

@Composable
private fun PanelHeader(title: String, onBack: (() -> Unit)? = null, trailing: String? = null, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack).padding(10.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = if (onBack == null) 12.dp else 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)) }
        Icon(Icons.Rounded.Close, "Close", tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose).padding(10.dp))
    }
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(MaterialTheme.colorScheme.outline))
}

@Composable
private fun DescriptionPanel(info: WatchInfo, onClose: () -> Unit) {
    var all by remember { mutableStateOf(false) }
    PanelHeader("Description", onClose = onClose)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(PAGE_GUTTER)) {
        item {
            Text(info.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.W700), color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(16.dp))
            val year = info.dateFull?.takeLast(4)
            val day = info.dateFull?.substringBefore(',')
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat(info.likesText ?: "–", "Likes", Modifier.weight(1f))
                Stat(info.viewsFull?.removeSuffix(" views") ?: info.viewsShort ?: "–", "Views", Modifier.weight(1.3f))
                Stat(year ?: "–", day ?: "", Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            info.description?.takeIf { it.isNotBlank() }?.let { text ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).padding(16.dp),
                ) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (all) Int.MAX_VALUE else 6, overflow = TextOverflow.Ellipsis)
                    if (!all) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "See more", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().clip(CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), CircleShape)
                                .clickable { all = true }.padding(vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    }
}

@Composable
private fun CommentsPanel(first: CommentsPage?, actions: WatchActions, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var page by remember(first) { mutableStateOf(first) }
    var sort by remember(first) { mutableStateOf(first?.sorts?.firstOrNull { it.selected }?.title ?: first?.sorts?.firstOrNull()?.title) }
    var thread by remember { mutableStateOf<Comment?>(null) }
    var replies by remember { mutableStateOf<CommentsPage?>(null) }
    var loadingMore by remember { mutableStateOf(false) }

    val openThread = thread
    if (openThread != null) {
        BackHandler { thread = null }
        PanelHeader("Replies", onBack = { thread = null }, onClose = onClose)
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "parent") { CommentRow(openThread, onReplies = null) }
            val shown = replies
            if (shown == null) item(key = "loading") { Loading() }
            else itemsIndexed(shown.comments, key = { i, c -> "r:$i:${c.commentId}" }) { _, reply ->
                Box(Modifier.padding(start = 40.dp)) { CommentRow(reply, onReplies = null) }
            }
        }
        return
    }
    PanelHeader("Comments", onClose = onClose)
    val shown = page
    if (shown == null) { Loading(); return }
    if (shown.sorts.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shown.sorts.forEach { chip: FeedChip ->
                val on = chip.title == sort
                Text(
                    chip.title, style = MaterialTheme.typography.titleMedium,
                    color = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                            val token = chip.token ?: return@clickable
                            sort = chip.title
                            scope.launch { actions.comments(token)?.let { page = it.copy(sorts = shown.sorts) } }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
    LaunchedEffect(listState, shown.continuation) {
        androidx.compose.runtime.snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 3
        }.collect { nearEnd ->
            val now = page ?: return@collect
            val token = now.continuation ?: return@collect
            if (!nearEnd || loadingMore) return@collect
            loadingMore = true
            val more = actions.comments(token)
            page = now.copy(comments = now.comments + more?.comments.orEmpty(), continuation = more?.continuation)
            loadingMore = false
        }
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        itemsIndexed(shown.comments, key = { i, c -> "c:$i:${c.commentId}" }) { _, comment ->
            CommentRow(comment, onReplies = comment.repliesToken?.let { token ->
                {
                    thread = comment
                    replies = null
                    scope.launch { replies = actions.comments(token) }
                }
            })
        }
        if (loadingMore) item(key = "more") { Loading() }
    }
}

@Composable
private fun CommentRow(comment: Comment, onReplies: (() -> Unit)?) {
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    Row(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AsyncImage(comment.avatarUrl, null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            comment.pinnedText?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.PushPin, null, tint = dim, modifier = Modifier.size(14.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = dim)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    comment.author, style = MaterialTheme.typography.bodySmall,
                    color = if (comment.isCreator) MaterialTheme.colorScheme.surface else dim,
                    modifier = if (comment.isCreator) Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface).padding(horizontal = 8.dp, vertical = 2.dp) else Modifier,
                )
                comment.publishedText?.let { Text("• $it", style = MaterialTheme.typography.bodySmall, color = dim) }
            }
            Text(comment.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.ThumbUp, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                    comment.likesText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface) }
                }
                Icon(Icons.Outlined.ThumbDown, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
            }
            if (onReplies != null && comment.replyCount != null) {
                Row(
                    Modifier.clip(CircleShape).clickable(onClick = onReplies).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${comment.replyCount} replies", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun QueuePanel(info: WatchInfo, videoId: String, actions: WatchActions, onClose: () -> Unit) {
    val list = info.playlist ?: return
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (list.currentIndex - 1).coerceAtLeast(0))
    PanelHeader(list.title, trailing = "${list.currentIndex + 1}/${list.total ?: list.videos.size}", onClose = onClose)
    list.owner?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        itemsIndexed(list.videos, key = { i, v -> "q:$i:${v.videoId}" }) { index, video ->
            val current = video.videoId == videoId
            Box(Modifier.fillMaxWidth().background(if (current) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent)) {
                Row(
                    Modifier.fillMaxWidth().clickable { actions.playList(list.videos, index) }
                        .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.width(150.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        AsyncImage(video.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                        video.durationText?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 4.dp, vertical = 1.dp))
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Text(video.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(video.channel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
    }
}

@Composable
private fun Retry(onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text("Couldn't load. Tap to retry", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clip(CircleShape).clickable(onClick = onRetry).padding(12.dp))
    }
}

private val YouTubeRed = Color(0xFFFF0033)

private fun clock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
