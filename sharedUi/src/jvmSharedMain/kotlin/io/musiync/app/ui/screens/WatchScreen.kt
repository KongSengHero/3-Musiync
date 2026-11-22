package io.musiync.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.ui.input.pointer.util.VelocityTracker
import io.musiync.app.ui.player.InlineQueue
import io.musiync.app.ui.player.PLAYER_GUTTER
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.zIndex
import io.musiync.app.data.model.Song
import io.musiync.app.ui.player.videoQualityLabel
import androidx.compose.material.icons.rounded.MusicNote
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.sp
import io.musiync.app.data.innertube.WatchChapter
import kotlinx.coroutines.Job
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
    /** The picture filling the screen, sideways, with the page hidden. */
    val fullscreen: Boolean = false,
    val onFullscreen: (Boolean) -> Unit = {},
    val speed: Float = 1f,
    val onSpeed: (Float) -> Unit = {},
    /** The app's queue, for "Up next" when the video is not from a YouTube playlist. */
    val queue: List<Song> = emptyList(),
    val queueIndex: Int = 0,
    val onJump: (Int) -> Unit = {},
    /** Queue edits, as the music player's queue makes them. */
    val onRemove: (Int) -> Unit = {},
    val onMove: (Int, Int) -> Unit = { _, _ -> },
    val onClearQueue: () -> Unit = {},
    val onQueueDragActive: (Boolean) -> Unit = {},
    val autoplayEnabled: Boolean = false,
    val queueLocked: Boolean = false,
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
    /** The next page of related videos and the token after it; null when it failed. */
    val relatedMore: suspend (token: String) -> Pair<List<FeedVideo>, String?>? = { null },
)

private enum class Panel { DESCRIPTION, COMMENTS, QUEUE, SETTINGS }

/**
 * A YouTube video the way the YouTube app shows it: the picture on top with
 * its controls, then the title and numbers, the channel with Subscribe, the
 * actions, the comments box and what to watch next. The description, the
 * comments (and a comment's replies) and the queue open in a panel under
 * the picture, which keeps playing above it.
 *
 * What it loads is kept in [WatchMode.pages], so minimizing and opening it
 * again shows it at once.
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
    val cached = remember(videoId) { WatchMode.pages[videoId] }
    var info by remember(videoId) { mutableStateOf(cached?.info) }
    var failed by remember(videoId) { mutableStateOf(false) }
    var comments by remember(videoId) { mutableStateOf(cached?.comments) }
    var panel by remember(videoId) { mutableStateOf<Panel?>(null) }
    var rating by remember(videoId) { mutableStateOf(cached?.rating) }
    var subscribed by remember(videoId) { mutableStateOf(cached?.subscribed) }
    var related by remember(videoId) { mutableStateOf(cached?.related.orEmpty()) }
    var relatedToken by remember(videoId) { mutableStateOf(cached?.relatedToken) }
    var relatedLoading by remember(videoId) { mutableStateOf(false) }

    fun load() {
        failed = false
        scope.launch {
            val loaded = actions.load(videoId, playlistId)
            if (loaded == null) failed = true
            info = loaded
            subscribed = loaded?.subscribed
            related = loaded?.related.orEmpty()
            relatedToken = loaded?.relatedToken
            comments = loaded?.commentsToken?.let { actions.comments(it) }
        }
    }
    LaunchedEffect(videoId) { if (info == null) load() }
    // Kept as it is now, for the next time this video's page opens.
    SideEffect {
        info?.let { WatchMode.pages[videoId] = WatchPage(it, comments, rating, subscribed, related, relatedToken) }
    }
    val moreRelated: () -> Unit = more@{
        val token = relatedToken ?: return@more
        if (relatedLoading) return@more
        relatedLoading = true
        scope.launch {
            val page = actions.relatedMore(token)
            related = (related + page?.first.orEmpty()).distinctBy { it.videoId }
            relatedToken = page?.second?.takeIf { it != token && page.first.isNotEmpty() }
            relatedLoading = false
        }
    }

    // How far the page is being dragged: down to minimize (or leave full
    // screen), up to go full screen. The page follows the finger.
    var pull by remember { mutableFloatStateOf(0f) }
    var settle by remember { mutableStateOf<Job?>(null) }
    val density = LocalDensity.current
    // The page's own height, so a minimize carries it all the way off the screen.
    var pageHeight by remember { mutableIntStateOf(0) }
    val travel = if (pageHeight > 0) pageHeight.toFloat() else with(density) { 720.dp.toPx() }
    val swipe = with(density) { 96.dp.toPx() }
    // A quick flick counts even when it travelled less than [swipe].
    val fling = with(density) { 900.dp.toPx() }
    val latest by rememberUpdatedState(player)
    fun springBack() {
        settle?.cancel()
        settle = scope.launch { animate(pull, 0f, animationSpec = spring(dampingRatio = 0.8f)) { v, _ -> pull = v } }
    }
    // Slides away, then hands over to the mini player.
    fun collapse(velocity: Float = 0f) {
        settle?.cancel()
        settle = scope.launch {
            animate(
                pull.coerceAtLeast(0f), travel, initialVelocity = velocity.coerceAtLeast(0f),
                animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = 2f),
            ) { v, _ -> pull = v }
            onCollapse()
        }
    }
    val onPull: (Float) -> Unit = { dy ->
        settle?.cancel()
        pull = if (latest.fullscreen) (pull + dy).coerceAtLeast(0f) else (pull + dy).coerceIn(-swipe * 1.5f, travel)
    }
    val onPullEnd: (Float) -> Unit = { velocity ->
        val p = latest
        val down = pull > swipe || (pull > 0f && velocity > fling)
        val up = pull < -swipe || (pull < 0f && velocity < -fling)
        when {
            down && p.fullscreen -> { p.onFullscreen(false); pull = 0f }
            down -> collapse(velocity)
            up && !p.fullscreen -> { p.onFullscreen(true); pull = 0f }
            else -> springBack()
        }
    }

    BackHandler {
        when {
            player.fullscreen -> player.onFullscreen(false)
            panel != null -> panel = null
            else -> collapse()
        }
    }
    val seekMs: (Long) -> Unit = { ms ->
        if (player.durationMs > 0) player.onSeek((ms.toFloat() / player.durationMs).coerceIn(0f, 1f))
    }

    if (player.fullscreen) {
        VideoArea(
            videoId, thumbnailUrl, player, info?.chapters.orEmpty(), seekMs,
            onCollapse = { player.onFullscreen(false) }, onSettings = { player.onFullscreen(false); panel = Panel.SETTINGS },
            onChapters = { player.onFullscreen(false); panel = Panel.DESCRIPTION },
            onPull = onPull, onPullEnd = onPullEnd,
            modifier = Modifier.fillMaxSize().graphicsLayer { translationY = pull },
        )
        return
    }

    Column(
        Modifier.fillMaxSize()
            .graphicsLayer {
                // Down: the page goes with the finger, shrinking a little toward the mini player.
                val down = (pull / travel).coerceIn(0f, 1f)
                translationY = pull.coerceAtLeast(0f)
                scaleX = 1f - 0.08f * down
                scaleY = 1f - 0.08f * down
                // Solid while held, gone by the bottom, so the hand-over to the mini player has no flash.
                alpha = 1f - down * down
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .onSizeChanged { pageHeight = it.height }
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        VideoArea(
            videoId, thumbnailUrl, player, info?.chapters.orEmpty(), seekMs,
            onCollapse = { collapse() }, onSettings = { panel = Panel.SETTINGS },
            onChapters = { panel = Panel.DESCRIPTION },
            onPull = onPull, onPullEnd = onPullEnd,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).zIndex(1f).graphicsLayer {
                // Up: the picture grows toward full screen.
                val up = (-pull / swipe).coerceIn(0f, 1.5f)
                scaleX = 1f + 0.08f * up
                scaleY = 1f + 0.08f * up
                transformOrigin = TransformOrigin(0.5f, 0f)
            },
        )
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
                    related = related,
                    moreRelated = moreRelated.takeIf { relatedToken != null },
                    upNext = player.queue.getOrNull(player.queueIndex + 1).takeIf { shown.playlist == null },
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
                    onChannel = { id, title ->
                        collapse()
                        actions.channel.onChannel(id, title)
                    },
                )
            }
            val open = panel
            androidx.compose.animation.AnimatedVisibility(
                visible = open != null && (shown != null || open == Panel.SETTINGS || open == Panel.QUEUE),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                val close = { panel = null }
                PanelFrame(onClose = close) {
                    when (open) {
                        Panel.DESCRIPTION -> shown?.let { DescriptionPanel(it, player, seekMs, close) }
                        Panel.COMMENTS -> CommentsPanel(comments, actions, seekMs, close)
                        Panel.QUEUE -> if (shown?.playlist != null) QueuePanel(shown, videoId, actions, close) else AppQueuePanel(player, close)
                        Panel.SETTINGS -> SettingsPanel(player, close)
                        null -> Unit
                    }
                }
            }
        }
    }
}

/**
 * The app's own queue, for a video not played from a YouTube playlist: the
 * music player's queue itself, so rows drag to reorder, swipe away and clear
 * the same way. That list is drawn for the player's dark backdrop, so it
 * keeps one here.
 */
@Composable
private fun AppQueuePanel(player: WatchPlayer, onClose: () -> Unit) {
    PanelHeader("Up next", trailing = "${player.queueIndex + 1}/${player.queue.size}", onClose = onClose)
    Box(Modifier.fillMaxSize().background(Color(0xFF121212)).padding(horizontal = PLAYER_GUTTER)) {
        InlineQueue(
            queue = player.queue,
            currentIndex = player.queueIndex,
            autoplayEnabled = player.autoplayEnabled,
            controlsLocked = player.queueLocked,
            onJumpTo = player.onJump,
            onRemove = player.onRemove,
            onMove = player.onMove,
            onClear = player.onClearQueue,
            onDragActiveChange = player.onQueueDragActive,
            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
        )
    }
}

/**
 * The picture and its controls, as YouTube's player: tap for the controls,
 * double-tap a side to skip ten seconds, swipe down to minimize, swipe up for
 * full screen, pinch (full screen) to fill or fit the screen.
 */
@Composable
private fun VideoArea(
    videoId: String,
    thumbnailUrl: String?,
    player: WatchPlayer,
    chapters: List<WatchChapter>,
    seekMs: (Long) -> Unit,
    onCollapse: () -> Unit,
    onSettings: () -> Unit,
    onChapters: () -> Unit,
    onPull: (Float) -> Unit,
    /** With the finger's speed at let-go, px a second, down positive. */
    onPullEnd: (Float) -> Unit,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    var controls by remember { mutableStateOf(true) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var fill by remember { mutableStateOf(false) }
    // -1 / +1 while the "10 seconds" hint shows on that side.
    var skipHint by remember { mutableIntStateOf(0) }
    var hintJob by remember { mutableStateOf<Job?>(null) }
    val latestPlayer by rememberUpdatedState(player)
    LaunchedEffect(controls, player.isPlaying) {
        if (controls && player.isPlaying) {
            delay(3000)
            controls = false
        }
    }
    LaunchedEffect(player.fullscreen) { if (!player.fullscreen) fill = false }
    // Read in draw and layout only, so the playhead's tick redraws the bar
    // without recomposing the whole player twice a second.
    val fraction = {
        dragFraction ?: latestPlayer.let { p ->
            if (p.durationMs > 0) (p.position.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f) else 0f
        }
    }
    // Held down: 2x until let go, as YouTube does.
    var boosted by remember { mutableStateOf<Float?>(null) }
    val latestPull by rememberUpdatedState(onPull to onPullEnd)
    Box(
        modifier.background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        tryAwaitRelease()
                        boosted?.let { before -> latestPlayer.onSpeed(before) }
                        boosted = null
                    },
                    onLongPress = {
                        val p = latestPlayer
                        if (p.speed < 2f) {
                            boosted = p.speed
                            p.onSpeed(2f)
                        }
                    },
                    onTap = { controls = !controls },
                    onDoubleTap = { offset ->
                        val p = latestPlayer
                        val side = if (offset.x < size.width / 2) -1 else 1
                        seekMs((p.position.positionMs + side * 10_000L).coerceIn(0L, p.durationMs.coerceAtLeast(0L)))
                        skipHint = side
                        hintJob?.cancel()
                        hintJob = scope.launch { delay(650); skipHint = 0 }
                    },
                )
            }
            .pointerInput(Unit) {
                // Tracked on the summed travel: the page moves with the finger, so local positions barely change.
                val tracker = VelocityTracker()
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = { tracker.resetTracking(); travelled = 0f },
                    onDragEnd = { latestPull.second(tracker.calculateVelocity().y) },
                    onDragCancel = { latestPull.second(0f) },
                ) { change, amount ->
                    change.consume()
                    travelled += amount
                    tracker.addPosition(change.uptimeMillis, Offset(0f, travelled))
                    latestPull.first(amount)
                }
            }
            .pointerInput(Unit) {
                // Two fingers only, so a one-finger swipe stays a swipe.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var zoom = 1f
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            zoom *= event.calculateZoom()
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (latestPlayer.fullscreen) {
                        if (zoom > 1.1f) fill = true else if (zoom < 0.9f) fill = false
                    }
                }
            },
    ) {
        AsyncImage(thumbnailUrl ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg", null, contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize())
        PlayerPlatform.host.MusicVideo(videoId = videoId, fit = !fill, onRenderedChanged = {}, modifier = Modifier.matchParentSize())
        if (skipHint != 0) {
            Column(
                Modifier.align(if (skipHint < 0) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(if (skipHint < 0) Icons.Rounded.FastRewind else Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(28.dp))
                Text("10 seconds", fontSize = 12.sp, color = Color.White)
            }
        }
        if (boosted != null) {
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = 12.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("2x", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Icon(Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        AnimatedVisibility(visible = controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.matchParentSize()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown, "Minimize", tint = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(40.dp).clip(CircleShape)
                        .clickable { if (player.fullscreen) player.onFullscreen(false) else onCollapse() }.padding(6.dp),
                )
                Row(
                    Modifier.align(Alignment.TopEnd).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // To the music player, for this video from now on. Bright, so it is found.
                    Row(
                        Modifier.height(32.dp).clip(CircleShape).background(YouTubeRed)
                            .clickable { player.onFullscreen(false); WatchMode.toMusicPlayer(videoId) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Music player", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                    Icon(
                        Icons.Rounded.Settings, "Settings", tint = Color.White,
                        modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onSettings).padding(8.dp),
                    )
                }
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundControl(Icons.Rounded.SkipPrevious, 44, player.onPrevious)
                    RoundControl(if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 56, player.onPlayPause)
                    RoundControl(Icons.Rounded.SkipNext, 44, player.onNext)
                }
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 64.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimePill(player.position, player.durationMs)
                    ChapterPill(chapters, player.position, onChapters)
                }
                Icon(
                    if (player.fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    "Full screen", tint = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 8.dp).size(40.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f)).clickable { player.onFullscreen(!player.fullscreen) }.padding(7.dp),
                )
            }
        }
        // The red bar along the bottom edge, cut at the chapters; dragged or tapped, it seeks.
        BoxWithConstraints(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(16.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset -> latestPlayer.onSeek((offset.x / size.width).coerceIn(0f, 1f)) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> dragFraction = (offset.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { dragFraction?.let(latestPlayer.onSeek); dragFraction = null },
                        onDragCancel = { dragFraction = null },
                    ) { change, _ -> dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) }
                },
        ) {
            val width = maxWidth
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.3f))
                    .drawBehind { drawRect(YouTubeRed, size = size.copy(width = size.width * fraction())) },
            )
            if (player.durationMs > 0) {
                chapters.drop(1).forEach { c ->
                    Box(
                        Modifier.align(Alignment.BottomStart).offset(x = width * (c.startMs.toFloat() / player.durationMs) - 1.dp)
                            .width(2.dp).height(3.dp).background(Color.Black),
                    )
                }
            }
            if (controls || dragFraction != null) {
                Box(
                    Modifier.align(Alignment.BottomStart)
                        .offset { IntOffset((width.toPx() * fraction() - 7.dp.toPx()).roundToInt(), 5.dp.roundToPx()) }
                        .size(14.dp).clip(CircleShape).background(YouTubeRed),
                )
            }
        }
    }
}

/** "1:02 / 4:10". Its own scope: the playhead's tick recomposes this alone. */
@Composable
private fun TimePill(position: PlaybackPosition, durationMs: Long) {
    Text(
        "${clock(position.positionMs)} / ${clock(durationMs)}",
        fontSize = 12.sp, color = Color.White,
        modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** The chapter playing, tapped for the list. Its own scope, as [TimePill]. */
@Composable
private fun ChapterPill(chapters: List<WatchChapter>, position: PlaybackPosition, onClick: () -> Unit) {
    if (chapters.isEmpty()) return
    val chapter = chapters.lastOrNull { it.startMs <= position.positionMs } ?: return
    Row(
        Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable(onClick = onClick)
            .padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(chapter.title, fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.Rounded.ChevronRight, null, tint = Color.White, modifier = Modifier.size(16.dp))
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
    related: List<FeedVideo>,
    moreRelated: (() -> Unit)?,
    upNext: Song?,
    rating: Boolean?,
    subscribed: Boolean?,
    actions: WatchActions,
    onOpen: (Panel) -> Unit,
    onRate: (Boolean?) -> Unit,
    onSubscribe: () -> Unit,
    /** A channel opened from the page: the page minimizes first, so the channel isn't under it. */
    onChannel: (channelId: String, title: String) -> Unit,
) {
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val owner = info.owner
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item(key = "title") {
                Column(
                    Modifier.fillMaxWidth().clickable { onOpen(Panel.DESCRIPTION) }
                        .padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(info.title, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        owner?.let {
                            Text(it.name, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                            if (it.verified) Icon(Icons.Rounded.Verified, null, tint = dim, modifier = Modifier.size(12.dp))
                        }
                        Text(
                            listOfNotNull(info.likesText?.let { "$it likes" }, info.viewsShort, info.dateRelative).joinToString("  "),
                            fontSize = 12.sp, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text("more", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            item(key = "actions") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        owner?.avatarUrl, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { owner?.channelId?.let { id -> onChannel(id, owner.name) } },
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
                    Modifier.padding(horizontal = PAGE_GUTTER, vertical = 14.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .clickable { onOpen(Panel.COMMENTS) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Comments", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        comments?.countText?.let { Text(it, fontSize = 13.sp, color = dim) }
                    }
                    if (first != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(first.avatarUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(24.dp).clip(CircleShape))
                            Text(
                                richText(first.text), fontSize = 13.sp, lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            itemsIndexed(related, key = { i, v -> "related:$i:${v.videoId}" }) { _, video ->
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
                    onChannelClick = video.channelId?.let { id -> { onChannel(id, video.channel) } },
                )
            }
            // Reached the end of what is loaded: the next page, as YouTube does on scroll.
            moreRelated?.let { more ->
                item(key = "related-more:${related.size}") {
                    LaunchedEffect(Unit) { more() }
                    Loading()
                }
            }
        }
        // "Up next" in the app's own queue, when this is not a YouTube playlist.
        if (info.playlist == null && upNext != null) {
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
                    Text("Up next: ${upNext.title}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(upNext.artist, fontSize = 12.sp, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.KeyboardArrowUp, null, tint = MaterialTheme.colorScheme.onSurface)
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
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${list.title} • ${list.currentIndex + 1}/${list.total ?: list.videos.size}",
                        fontSize = 12.sp, color = dim, maxLines = 1,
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
        Modifier.height(32.dp).clip(CircleShape).background(bg).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (subscribed) "Subscribed" else "Subscribe", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = fg)
        if (subscribed) Icon(Icons.Rounded.KeyboardArrowDown, null, tint = fg, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun ActionIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onClick).padding(8.dp))
}

/**
 * The panel under the picture: a handle, then whatever was opened. Pulled
 * down — by the handle, or by a list already at its top — it closes.
 */
@Composable
private fun PanelFrame(onClose: () -> Unit, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    var dragPx by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(0) }
    val latestClose by rememberUpdatedState(onClose)
    val settle: (Float) -> Unit = { velocity ->
        if (dragPx > height * 0.25f || velocity > 1800f) {
            latestClose()
        } else {
            scope.launch { animate(dragPx, 0f) { value, _ -> dragPx = value } }
        }
    }
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && dragPx > 0f) {
                    val used = maxOf(available.y, -dragPx)
                    dragPx += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    dragPx += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragPx > 0f) {
                    settle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    Column(
        Modifier.fillMaxSize()
            .onSizeChanged { height = it.height }
            .graphicsLayer { translationY = dragPx }
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(MaterialTheme.colorScheme.background)
            .draggable(
                state = rememberDraggableState { delta -> dragPx = (dragPx + delta).coerceAtLeast(0f) },
                orientation = Orientation.Vertical,
                onDragStopped = { velocity -> settle(velocity) },
            )
            .nestedScroll(pull),
    ) {
        Box(
            Modifier.padding(top = 8.dp, bottom = 4.dp).align(Alignment.CenterHorizontally).width(36.dp).height(4.dp)
                .clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)),
        )
        content()
    }
}

@Composable
private fun PanelHeader(title: String, onBack: (() -> Unit)? = null, trailing: String? = null, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack).padding(10.dp))
        }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = if (onBack == null) 10.dp else 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)) }
        Icon(Icons.Rounded.Close, "Close", tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose).padding(10.dp))
    }
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
}

/** Playback speed, the one player setting the app can change for a YouTube video. */
@Composable
private fun SettingsPanel(player: WatchPlayer, onClose: () -> Unit) {
    val quality by PlayerPlatform.host.musicVideoQuality.collectAsState()
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    PanelHeader("Settings", onClose = onClose)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "quality") { SettingsHeading("Quality", quality.activeHeight?.let { "Playing ${videoQualityLabel(it)}" }) }
        item(key = "auto") {
            CheckRow("Auto", quality.held == null) { PlayerPlatform.host.setMusicVideoQuality(null); onClose() }
        }
        items(quality.heights, key = { "q$it" }) { height ->
            CheckRow(videoQualityLabel(height), quality.held == height) { PlayerPlatform.host.setMusicVideoQuality(height); onClose() }
        }
        if (quality.heights.isEmpty()) {
            item(key = "none") { Text("Loading qualities…", fontSize = 13.sp, color = dim, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
        }
        item(key = "speed") { SettingsHeading("Playback speed", "Tip: hold the video for 2x") }
        items(listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f), key = { "s$it" }) { speed ->
            CheckRow(if (speed == 1f) "Normal" else "${speed}x".replace(".0x", "x"), speed == player.speed) { player.onSpeed(speed); onClose() }
        }
    }
}

@Composable
private fun SettingsHeading(title: String, note: String?) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp)) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        note?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)) }
    }
}

@Composable
private fun CheckRow(label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp)) {
            if (on) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
        Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun DescriptionPanel(info: WatchInfo, player: WatchPlayer, seekMs: (Long) -> Unit, onClose: () -> Unit) {
    var all by remember { mutableStateOf(false) }
    val on = MaterialTheme.colorScheme.onSurface
    val dim = on.copy(alpha = 0.6f)
    PanelHeader("Description", onClose = onClose)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 16.dp)) {
        item(key = "head") {
            Column(Modifier.padding(horizontal = PAGE_GUTTER)) {
                Text(info.title, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = on)
                Spacer(Modifier.height(14.dp))
                val year = info.dateFull?.takeLast(4)
                val day = info.dateFull?.substringBefore(',')
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat(info.likesText ?: "–", "Likes", Modifier.weight(1f))
                    Stat(info.viewsFull?.removeSuffix(" views") ?: info.viewsShort ?: "–", "Views", Modifier.weight(1.3f))
                    Stat(day ?: "–", year ?: "", Modifier.weight(1f))
                }
            }
        }
        info.description?.takeIf { it.isNotBlank() }?.let { text ->
            item(key = "text") {
                Column(
                    Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        // The whole box opens it, not only "...more"; open, it folds back up.
                        .clickable { all = !all }.animateContentSize().padding(14.dp),
                ) {
                    Text(richText(text), fontSize = 14.sp, lineHeight = 20.sp, color = on,
                        maxLines = if (all) Int.MAX_VALUE else 6, overflow = TextOverflow.Ellipsis)
                    Text(if (all) "Show less" else "...more", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = on,
                        modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        if (info.chapters.isNotEmpty()) {
            item(key = "chapters-title") {
                Row(Modifier.padding(start = PAGE_GUTTER, top = 24.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Chapters", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = on)
                    Icon(Icons.Rounded.ChevronRight, null, tint = on)
                }
            }
            item(key = "chapters") {
                val current = info.chapters.lastOrNull { it.startMs <= player.position.positionMs }
                LazyRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(info.chapters, key = { it.startMs }) { c ->
                        Column(Modifier.width(156.dp).clickable { seekMs(c.startMs) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AsyncImage(
                                c.thumbnailUrl, null, contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .then(if (c == current) Modifier.border(2.dp, on, RoundedCornerShape(8.dp)) else Modifier),
                            )
                            Text(
                                clock(c.startMs), fontSize = 12.sp, color = LinkBlue,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(LinkBlue.copy(alpha = 0.15f)).padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                            Text(c.title, fontSize = 14.sp, lineHeight = 18.sp, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        info.attributeSections.forEachIndexed { index, section ->
            item(key = "attrs:$index") {
                Column(Modifier.padding(top = 24.dp)) {
                    Text(section.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = on, modifier = Modifier.padding(horizontal = PAGE_GUTTER))
                    section.subtitle?.let { Text(it, fontSize = 13.sp, color = dim, modifier = Modifier.padding(horizontal = PAGE_GUTTER)) }
                    Spacer(Modifier.height(12.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(section.items) { a ->
                            Column(
                                Modifier.width(132.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AsyncImage(a.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)))
                                Text(a.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                a.subtitle?.let { Text(it, fontSize = 12.sp, color = dim, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    }
}

/** A list of comments that asks for the next page as it nears its end, so nothing loads before it is scrolled to. */
@Composable
private fun rememberPaged(first: CommentsPage?, load: suspend (String) -> CommentsPage?): Pair<LazyListState, androidx.compose.runtime.State<PagedComments>> {
    val listState = rememberLazyListState()
    val state = remember(first) { mutableStateOf(PagedComments(first?.comments.orEmpty(), first?.continuation, false)) }
    LaunchedEffect(listState, first) {
        snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 3
        }.collect { nearEnd ->
            val now = state.value
            val token = now.continuation ?: return@collect
            if (!nearEnd || now.loading) return@collect
            state.value = now.copy(loading = true)
            val more = load(token)
            state.value = PagedComments(now.comments + more?.comments.orEmpty(), more?.continuation, false)
        }
    }
    return listState to state
}

private data class PagedComments(val comments: List<Comment>, val continuation: String?, val loading: Boolean)

@Composable
private fun CommentsPanel(first: CommentsPage?, actions: WatchActions, seekMs: (Long) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var page by remember(first) { mutableStateOf(first) }
    var sort by remember(first) { mutableStateOf(first?.sorts?.firstOrNull { it.selected }?.title ?: first?.sorts?.firstOrNull()?.title) }
    var thread by remember { mutableStateOf<Comment?>(null) }
    var repliesFirst by remember { mutableStateOf<CommentsPage?>(null) }

    val openThread = thread
    if (openThread != null) {
        BackHandler { thread = null }
        PanelHeader("Replies", onBack = { thread = null }, onClose = onClose)
        val loaded = repliesFirst
        if (loaded == null) { Loading(); return }
        val (listState, paged) = rememberPaged(loaded) { actions.comments(it) }
        val shown = paged.value
        val nested = remember(shown.comments, openThread.author) {
            io.musiync.app.data.innertube.nestedReplies(shown.comments, openThread.author.trim().let { if (it.startsWith("@")) it else "@$it" })
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "parent") { CommentRow(openThread, seekMs, onReplies = null, line = ThreadLine.PARENT) }
            itemsIndexed(shown.comments, key = { i, c -> "r:$i:${c.commentId}" }) { i, reply ->
                val last = i == shown.comments.lastIndex && shown.continuation == null
                CommentRow(reply, seekMs, onReplies = null, line = if (last) ThreadLine.LAST_REPLY else ThreadLine.REPLY, nested = i in nested)
            }
            if (shown.loading) item(key = "more") { Loading() }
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
                    chip.title, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    color = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                            val token = chip.token ?: return@clickable
                            sort = chip.title
                            scope.launch { actions.comments(token)?.let { page = it.copy(sorts = shown.sorts) } }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
    }
    val (listState, paged) = rememberPaged(shown) { actions.comments(it) }
    val list = paged.value
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)) {
        itemsIndexed(list.comments, key = { i, c -> "c:$i:${c.commentId}" }) { _, comment ->
            CommentRow(comment, seekMs, onReplies = comment.repliesToken?.let { token ->
                {
                    thread = comment
                    repliesFirst = null
                    scope.launch { repliesFirst = actions.comments(token) ?: CommentsPage(null, emptyList(), null, emptyList()) }
                }
            })
        }
        if (list.loading) item(key = "more") { Loading() }
    }
}

/** Where a row sits in a thread, for the line YouTube draws down from the parent's avatar. */
private enum class ThreadLine { NONE, PARENT, REPLY, LAST_REPLY }

private val ThreadStart = PAGE_GUTTER
private val ParentAvatar = 24.dp
private val ReplyAvatar = 20.dp
private val ReplyIndent = 30.dp

/** How much further in a reply to a reply sits. */
private val NestedIndent = 28.dp

@Composable
private fun CommentRow(
    comment: Comment,
    seekMs: (Long) -> Unit,
    onReplies: (() -> Unit)?,
    line: ThreadLine = ThreadLine.NONE,
    /** A reply to another reply: one level further in. */
    nested: Boolean = false,
) {
    val on = MaterialTheme.colorScheme.onSurface
    val dim = on.copy(alpha = 0.6f)
    val lineColor = on.copy(alpha = 0.25f)
    val reply = line == ThreadLine.REPLY || line == ThreadLine.LAST_REPLY
    val avatar = if (reply) ReplyAvatar else ParentAvatar
    val hasReplies = onReplies != null && comment.replyCount != null
    // Where the "N replies" row's middle sits, for the elbow into it.
    var repliesY by remember { mutableStateOf<Float?>(null) }
    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                val stroke = 1.dp.toPx()
                val parentX = (ThreadStart + ParentAvatar / 2).toPx()
                val curve = 10.dp.toPx()
                when (line) {
                    ThreadLine.PARENT -> drawLine(lineColor, Offset(parentX, (14.dp + ParentAvatar + 4.dp).toPx()), Offset(parentX, size.height), stroke)
                    ThreadLine.REPLY, ThreadLine.LAST_REPLY -> {
                        val avatarMid = (14.dp + ReplyAvatar / 2).toPx()
                        val avatarLeft = (ThreadStart + ReplyIndent + if (nested) NestedIndent else 0.dp).toPx()
                        val path = Path().apply {
                            moveTo(parentX, 0f)
                            lineTo(parentX, avatarMid - curve)
                            quadraticTo(parentX, avatarMid, parentX + curve, avatarMid)
                            lineTo(avatarLeft - 4.dp.toPx(), avatarMid)
                        }
                        drawPath(path, lineColor, style = Stroke(stroke))
                        if (line == ThreadLine.REPLY) drawLine(lineColor, Offset(parentX, avatarMid - curve), Offset(parentX, size.height), stroke)
                    }
                    ThreadLine.NONE -> repliesY?.let { y ->
                        val top = (14.dp + ParentAvatar + 4.dp).toPx()
                        val path = Path().apply {
                            moveTo(parentX, top)
                            lineTo(parentX, y - curve)
                            quadraticTo(parentX, y, parentX + curve, y)
                            lineTo((ThreadStart + ParentAvatar + 12.dp).toPx() - 4.dp.toPx(), y)
                        }
                        drawPath(path, lineColor, style = Stroke(stroke))
                    }
                }
            },
    ) {
    Row(
        Modifier.fillMaxWidth()
            .padding(start = ThreadStart + (if (reply) ReplyIndent else 0.dp) + (if (nested) NestedIndent else 0.dp), end = 4.dp, top = 14.dp, bottom = if (hasReplies) 4.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(comment.avatarUrl, null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(avatar).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            comment.pinnedText?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.PushPin, null, tint = dim, modifier = Modifier.size(12.dp))
                    Text(it, fontSize = 12.sp, color = dim)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    comment.author, fontSize = 12.sp,
                    color = if (comment.isCreator) MaterialTheme.colorScheme.surface else dim,
                    modifier = if (comment.isCreator) Modifier.clip(CircleShape).background(on).padding(horizontal = 6.dp, vertical = 1.dp) else Modifier,
                )
                comment.publishedText?.let { Text("• $it", fontSize = 12.sp, color = dim) }
            }
            val text = richText(comment.text)
            var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
            Text(
                text, fontSize = 14.sp, lineHeight = 20.sp, color = on, onTextLayout = { layout = it },
                modifier = Modifier.pointerInput(text) {
                    detectTapGestures { pos ->
                        val offset = layout?.getOffsetForPosition(pos) ?: return@detectTapGestures
                        text.getStringAnnotations(TIME_TAG, offset, offset).firstOrNull()?.item?.toLongOrNull()?.let(seekMs)
                    }
                },
            )
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ThumbUp, null, tint = on, modifier = Modifier.size(18.dp))
                Text(comment.likesText.orEmpty(), fontSize = 12.sp, color = on, modifier = Modifier.padding(start = 6.dp).width(36.dp))
                Icon(Icons.Outlined.ThumbDown, null, tint = on, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(36.dp))
                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = on, modifier = Modifier.size(18.dp))
            }
        }
        Icon(Icons.Rounded.MoreVert, null, tint = on, modifier = Modifier.size(20.dp))
    }
    if (hasReplies) {
        Row(
            Modifier.padding(start = ThreadStart + ParentAvatar + 12.dp, bottom = 10.dp)
                .onGloballyPositioned { coords -> repliesY = coords.positionInParent().y + coords.size.height / 2f }
                .clip(CircleShape).clickable(onClick = onReplies!!).padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${comment.replyCount} replies", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = on)
            Icon(Icons.Rounded.ChevronRight, null, tint = on, modifier = Modifier.size(20.dp))
        }
    }
    }
}

private val LinkBlue = Color(0xFF3EA6FF)
private const val TIME_TAG = "time"
private val RichPattern = Regex("""(@[\w.\-]+)|(#[\w]+)|(https?://\S+)|(\b\d{1,2}:\d{2}(?::\d{2})?\b)""")

/** @mentions, #tags, links and timestamps in YouTube's blue; a timestamp carries its time for a tap to seek to. */
private fun richText(text: String): AnnotatedString = buildAnnotatedString {
    var at = 0
    RichPattern.findAll(text).forEach { m ->
        append(text.substring(at, m.range.first))
        val time = m.groups[4]?.value
        if (time != null) {
            val ms = time.split(':').fold(0L) { total, part -> total * 60 + (part.toLongOrNull() ?: 0L) } * 1000
            pushStringAnnotation(TIME_TAG, ms.toString())
        }
        withStyle(SpanStyle(color = LinkBlue)) { append(m.value) }
        if (time != null) pop()
        at = m.range.last + 1
    }
    append(text.substring(at))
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
