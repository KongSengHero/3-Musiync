package io.musiync.app.ui.screens

import io.musiync.app.ui.theme.AppCornerShape
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.ui.graphics.Brush
import io.musiync.app.data.innertube.CaptionCue
import io.musiync.app.data.innertube.CaptionTrack
import io.musiync.app.data.innertube.YouTubeCaptions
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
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
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.draw.clipToBounds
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
    /** Looping this video. */
    val repeatOne: Boolean = false,
    val onRepeatOne: (Boolean) -> Unit = {},
    /** Opens the app's own settings menu (quality, speed, captions); null keeps the panel here. */
    val onSettingsMenu: (() -> Unit)? = null,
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

private enum class Panel { DESCRIPTION, COMMENTS, QUEUE, SETTINGS, CHAPTERS }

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
            onCollapse = { player.onFullscreen(false) },
            onSettings = { player.onSettingsMenu?.invoke() ?: run { player.onFullscreen(false); panel = Panel.SETTINGS } },
            onChapters = { player.onFullscreen(false); panel = Panel.CHAPTERS },
            onPull = onPull, onPullEnd = onPullEnd,
            modifier = Modifier.fillMaxSize().graphicsLayer { translationY = pull },
            title = info?.title, channel = info?.owner?.name, related = related,
            onShare = { actions.share(videoId, info?.title.orEmpty()) },
            onRelated = { video -> actions.channel.onVideo(video) },
        )
        return
    }

    // The video's height: where a panel sits until it is pulled up over the picture.
    var videoHeight by remember { mutableIntStateOf(0) }
    Box(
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
    val shown = info
    Column(Modifier.fillMaxSize()) {
        VideoArea(
            videoId, thumbnailUrl, player, info?.chapters.orEmpty(), seekMs,
            onCollapse = { collapse() }, onSettings = { player.onSettingsMenu?.invoke() ?: run { panel = Panel.SETTINGS } },
            onChapters = { panel = Panel.CHAPTERS },
            onPull = onPull, onPullEnd = onPullEnd,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).zIndex(1f).onSizeChanged { videoHeight = it.height }.graphicsLayer {
                // Up: the picture grows toward full screen.
                val up = (-pull / swipe).coerceIn(0f, 1.5f)
                scaleX = 1f + 0.08f * up
                scaleY = 1f + 0.08f * up
                transformOrigin = TransformOrigin(0.5f, 0f)
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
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
        }
    }
    // Over the whole page, so a panel can be pulled up across the picture to full height.
    val open = panel
    androidx.compose.animation.AnimatedVisibility(
        visible = open != null && (shown != null || open == Panel.SETTINGS || open == Panel.QUEUE),
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        val close = { panel = null }
        PanelFrame(collapsedTop = videoHeight, onClose = close) {
            when (open) {
                Panel.DESCRIPTION -> shown?.let {
                    DescriptionPanel(
                        it, player, seekMs, actions.channel, subscribed,
                        onSubscribe = {
                            val channelId = it.owner?.channelId ?: it.descriptionChannel?.channelId
                            if (channelId != null) {
                                val want = subscribed != true
                                subscribed = want
                                scope.launch { if (!actions.channel.subscribe(channelId, want)) subscribed = !want }
                            }
                        },
                        onChannel = { id, title ->
                            collapse()
                            actions.channel.onChannel(id, title)
                        },
                        onClose = close,
                    )
                }
                Panel.COMMENTS -> CommentsPanel(comments, actions, player.durationMs, seekMs, close)
                Panel.QUEUE -> if (shown?.playlist != null) QueuePanel(shown, videoId, actions, close) else AppQueuePanel(player, close)
                Panel.SETTINGS -> SettingsPanel(player, close)
                Panel.CHAPTERS -> shown?.let { ChaptersPanel(it.chapters, player.position, seekMs, close) }
                null -> Unit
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
            alwaysShowHistory = true,
            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
        )
    }
}

/**
 * The picture and its controls, as YouTube's player: tap for the controls,
 * double-tap a side to skip ten seconds, swipe down to minimize, swipe up for
 * full screen, pinch to zoom and drag to pan while zoomed, as in a photo viewer.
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
    // Full screen only, as YouTube lays it out: the title over the picture, share and More videos under the bar.
    title: String? = null,
    channel: String? = null,
    related: List<FeedVideo> = emptyList(),
    onShare: () -> Unit = {},
    onRelated: (FeedVideo) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var controls by remember { mutableStateOf(true) }
    var moreVideos by remember { mutableStateOf(false) }
    LaunchedEffect(player.fullscreen) { if (!player.fullscreen) moreVideos = false }
    // In full screen the bar and its row ride above the actions, as on YouTube.
    val full = player.fullscreen
    val barLift = if (full) 58.dp else 0.dp
    val barInset = if (full) 24.dp else 0.dp
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    // Pinch zoom (1x-5x) and the pan around the zoomed picture, from the box's centre.
    var zoom by remember(videoId) { mutableFloatStateOf(1f) }
    var pan by remember(videoId) { mutableStateOf(Offset.Zero) }
    // The thumbnail only stands in until the first frame: left under the picture, its edges show past a fitted video.
    var rendered by remember(videoId) { mutableStateOf(false) }
    // -1 / +1 while the "10 seconds" hint shows on that side.
    var skipHint by remember { mutableIntStateOf(0) }
    // Rapid double-taps on one side stack (10, 20, 30 s) from where the first one started.
    var skipSeconds by remember { mutableIntStateOf(0) }
    var skipFrom by remember { mutableLongStateOf(0L) }
    var hintJob by remember { mutableStateOf<Job?>(null) }
    val latestPlayer by rememberUpdatedState(player)
    // The gesture below outlives recompositions; this keeps its seek on the current video's duration.
    val latestSeekMs by rememberUpdatedState(seekMs)
    LaunchedEffect(controls, player.isPlaying) {
        if (controls && player.isPlaying) {
            delay(3000)
            controls = false
        }
    }
    LaunchedEffect(player.fullscreen) { zoom = 1f; pan = Offset.Zero }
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
        modifier.clipToBounds().background(Color.Black)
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
                        if (side != skipHint) {
                            skipFrom = p.position.positionMs
                            skipSeconds = 0
                        }
                        skipSeconds += 10
                        latestSeekMs((skipFrom + side * skipSeconds * 1_000L).coerceIn(0L, p.durationMs.coerceAtLeast(0L)))
                        skipHint = side
                        hintJob?.cancel()
                        hintJob = scope.launch { delay(1_000); skipHint = 0; skipSeconds = 0 }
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
            .pointerInput(videoId) {
                // Two fingers zoom; one finger pans only once zoomed in, so at 1x a swipe stays a swipe.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || (fingers == 1 && zoom > 1f)) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val step = if (fingers >= 2) event.calculateZoom() else 1f
                            val next = (zoom * step).coerceIn(1f, MAX_VIDEO_ZOOM)
                            val focus = event.calculateCentroid(useCurrent = true) - center
                            // Keeps the point under the fingers where it is while scaling, then follows the drag.
                            val moved = (pan - focus) * (next / zoom) + focus + event.calculatePan()
                            val limit = Offset(size.width * (next - 1f) / 2f, size.height * (next - 1f) / 2f)
                            zoom = next
                            pan = Offset(moved.x.coerceIn(-limit.x, limit.x), moved.y.coerceIn(-limit.y, limit.y))
                            if (event.changes.any { it.positionChanged() }) event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        if (!rendered) AsyncImage(thumbnailUrl ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg", null, contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize())
        PlayerPlatform.host.MusicVideo(
            videoId = videoId,
            fit = true,
            onRenderedChanged = { rendered = it },
            modifier = Modifier.matchParentSize().graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = pan.x
                translationY = pan.y
            },
        )
        if (WatchMode.captions) Captions(videoId, player.position, Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp + barLift, start = 24.dp, end = 24.dp))
        if (skipHint != 0) {
            // On a dark disc, so the white stays readable over a bright picture.
            Column(
                Modifier.align(if (skipHint < 0) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 28.dp)
                    .size(96.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(if (skipHint < 0) Icons.Rounded.FastRewind else Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(28.dp))
                Text("$skipSeconds seconds",fontSize = 12.sp, color = Color.White)
            }
        }
        val loading by PlayerPlatform.host.musicVideoLoading.collectAsStateWithLifecycle()
        if (loading) {
            CircularProgressIndicator(
                Modifier.align(Alignment.Center).size(48.dp),
                color = Color.White,
                strokeWidth = 4.dp,
            )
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
                Row(Modifier.align(Alignment.TopStart).padding(8.dp).fillMaxWidth(0.62f), verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown, "Minimize", tint = Color.White,
                        modifier = Modifier.size(40.dp).clip(CircleShape)
                            .clickable { if (player.fullscreen) player.onFullscreen(false) else onCollapse() }.padding(6.dp),
                    )
                    if (full && title != null) {
                        Column(Modifier.padding(start = 8.dp, top = 4.dp)) {
                            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            channel?.let { Text(it, fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 1) }
                        }
                    }
                }
                Row(
                    Modifier.align(Alignment.TopEnd).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // To the music player, for this video from now on: the app's own colours, so it is found.
                    Box(
                        Modifier.padding(horizontal = 4.dp).size(32.dp).clip(CircleShape).background(MusiyncGradient)
                            .clickable { player.onFullscreen(false); WatchMode.toMusicPlayer(videoId) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.MusicNote, "Music player", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Icon(
                        if (player.repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Loop",
                        tint = if (player.repeatOne) Color.White else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(40.dp).clip(CircleShape).clickable { player.onRepeatOne(!player.repeatOne) }.padding(8.dp),
                    )
                    Icon(
                        if (WatchMode.captions) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff, "Captions",
                        tint = if (WatchMode.captions) Color.White else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(40.dp).clip(CircleShape).clickable { WatchMode.captions = !WatchMode.captions }.padding(8.dp),
                    )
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
                    // The spinner takes its place while the picture loads.
                    if (loading) Spacer(Modifier.size(56.dp)) else RoundControl(if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 56, player.onPlayPause)
                    RoundControl(Icons.Rounded.SkipNext, 44, player.onNext)
                }
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = 10.dp + barInset, end = 64.dp, bottom = 14.dp + barLift),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimePill(player.position, player.durationMs)
                    ChapterPill(chapters, player.position, onChapters)
                }
                Icon(
                    if (player.fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    "Full screen", tint = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp + barInset, bottom = 8.dp + barLift).size(40.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f)).clickable { player.onFullscreen(!player.fullscreen) }.padding(7.dp),
                )
                if (full) {
                    // Under the bar: share on the left, the next videos on the right.
                    Icon(
                        Icons.Rounded.Share, "Share", tint = Color.White,
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = barInset, bottom = 8.dp).size(44.dp)
                            .clip(CircleShape).clickable(onClick = onShare).padding(10.dp),
                    )
                    related.firstOrNull()?.let { next ->
                        Row(
                            Modifier.align(Alignment.BottomEnd).padding(end = barInset, bottom = 8.dp).clip(AppCornerShape(12.dp))
                                .clickable { moreVideos = true }.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("More videos", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White)
                            AsyncImage(
                                next.thumbnailUrl, null, contentScale = ContentScale.Crop,
                                modifier = Modifier.width(64.dp).aspectRatio(16f / 9f).clip(AppCornerShape(6.dp))
                                    .border(1.5.dp, Color.White, AppCornerShape(6.dp)),
                            )
                        }
                    }
                }
            }
        }
        // The red bar along the bottom edge, cut at the chapters; dragged or tapped, it seeks.
        if (!full || controls || dragFraction != null) BoxWithConstraints(
            Modifier.align(Alignment.BottomStart).padding(start = barInset, end = barInset, bottom = barLift).fillMaxWidth().height(16.dp)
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
            val buffered by PlayerPlatform.host.musicVideoBufferedMs.collectAsStateWithLifecycle()
            val bufferedFraction = if (player.durationMs > 0) (buffered.toFloat() / player.durationMs).coerceIn(0f, 1f) else 0f
            // Track, then what has loaded in a stronger gray, then what has played in red.
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.25f))
                    .drawBehind {
                        drawRect(BufferedGray, size = size.copy(width = size.width * bufferedFraction))
                        drawRect(YouTubeRed, size = size.copy(width = size.width * fraction()))
                    },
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
        if (moreVideos) {
            MoreVideosOverlay(related, onClose = { moreVideos = false }) { video ->
                moreVideos = false
                onRelated(video)
            }
        }
    }
}

/** Full screen's More videos: the related videos as big cards across the picture. */
@Composable
private fun MoreVideosOverlay(related: List<FeedVideo>, onClose: () -> Unit, onPick: (FeedVideo) -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f))
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(top = 16.dp, bottom = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("More videos", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Color.White, modifier = Modifier.weight(1f))
            Icon(
                Icons.Rounded.Close, "Close", tint = Color.White,
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose).padding(8.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 32.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(related, key = { it.videoId }) { video ->
                Column(Modifier.width(300.dp).clickable { onPick(video) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(AppCornerShape(12.dp)).background(Color.DarkGray)) {
                        AsyncImage(video.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        video.durationText?.let {
                            Text(
                                it, fontSize = 12.sp, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(AppCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AsyncImage(
                            video.channelAvatarUrl, null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(32.dp).clip(CircleShape).background(Color.DarkGray),
                        )
                        Column {
                            Text(video.title, fontSize = 15.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(video.channel.takeIf { it.isNotBlank() }, video.viewsText, video.publishedText).joinToString("  "),
                                fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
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
                        .clip(AppCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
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
                    .padding(PAGE_GUTTER).fillMaxWidth().clip(AppCornerShape(14.dp))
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
                    .padding(PAGE_GUTTER).fillMaxWidth().clip(AppCornerShape(14.dp))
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
 * The panel under the picture: a handle, then whatever was opened. Its list
 * always scrolls first. Dragged by the handle or header it moves: up over the
 * picture to full height, or down to close. A pull down on a list already at
 * its top closes it too, but only when that same drag did not scroll the list,
 * and a flick never does: a hard swipe through the list stays in the list.
 */
@Composable
private fun PanelFrame(collapsedTop: Int, onClose: () -> Unit, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(0) }
    val latestClose by rememberUpdatedState(onClose)
    val base = if (expanded) 0f else collapsedTop.toFloat()
    val latestBase by rememberUpdatedState(base)
    val latestCollapsed by rememberUpdatedState(collapsedTop)
    // Where a drag ends decides it, never how fast the finger was going.
    val settle: () -> Unit = {
        val top = latestBase + drag
        val collapsed = latestCollapsed.toFloat()
        if (top > collapsed + (height - collapsed) * 0.25f) {
            latestClose()
        } else {
            val nowExpanded = top < collapsed * 0.5f
            val newBase = if (nowExpanded) 0f else collapsed
            drag = top - newBase
            expanded = nowExpanded
            scope.launch { animate(drag, 0f) { value, _ -> drag = value } }
        }
    }
    val pull = remember {
        object : NestedScrollConnection {
            /** This drag already scrolled the list, so it may not also move the panel. */
            var scrolled = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && drag > 0f && source == NestedScrollSource.UserInput) {
                    val used = maxOf(available.y, -drag)
                    drag += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (consumed.y != 0f) scrolled = true
                if (available.y > 0f && !scrolled) {
                    drag += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                scrolled = false
                if (drag != 0f) {
                    settle()
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    Box(
        Modifier.fillMaxSize().onSizeChanged { height = it.height }.layout { measurable, constraints ->
            val top = (base + drag).toInt().coerceIn(0, constraints.maxHeight)
            val panelHeight = constraints.maxHeight - top
            val placeable = measurable.measure(constraints.copy(minHeight = panelHeight, maxHeight = panelHeight))
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, top) }
        },
    ) {
        Column(
            Modifier.fillMaxSize()
                .clip(AppCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(MaterialTheme.colorScheme.background)
                .draggable(
                    state = rememberDraggableState { delta -> drag = (drag + delta).coerceAtLeast(-base) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { settle() },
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
private fun DescriptionPanel(
    info: WatchInfo,
    player: WatchPlayer,
    seekMs: (Long) -> Unit,
    actions: ChannelActions,
    subscribed: Boolean?,
    onSubscribe: () -> Unit,
    onChannel: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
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
                    Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 16.dp).fillMaxWidth().clip(AppCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        // The whole box opens it, not only "...more"; open, it folds back up.
                        .clickable { all = !all }.animateContentSize().padding(14.dp),
                ) {
                    Text(remember(text) { richText(text, seekMs) }, fontSize = 14.sp, lineHeight = 20.sp, color = on,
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
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(AppCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .then(if (c == current) Modifier.border(2.dp, on, AppCornerShape(8.dp)) else Modifier),
                            )
                            Text(
                                clock(c.startMs), fontSize = 12.sp, color = LinkBlue,
                                modifier = Modifier.clip(AppCornerShape(4.dp)).background(LinkBlue.copy(alpha = 0.15f)).padding(horizontal = 4.dp, vertical = 1.dp),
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
                                Modifier.width(132.dp).clip(AppCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AsyncImage(a.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(AppCornerShape(8.dp)))
                                Text(a.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                a.subtitle?.let { Text(it, fontSize = 12.sp, color = dim, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
        info.descriptionChannel?.let { ch ->
            item(key = "channel") {
                Column(Modifier.padding(top = 28.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { ch.channelId?.let { onChannel(it, ch.name) } }
                            .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(ch.avatarUrl, null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(ch.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = on, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            ch.subscribersText?.let { Text(it, fontSize = 13.sp, color = dim) }
                        }
                        if (subscribed != null) WatchSubscribe(subscribed, onSubscribe)
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ch.channelId?.let { id ->
                            item(key = "videos") { DescriptionChip("Videos", null) { onChannel(id, ch.name) } }
                            item(key = "about") { DescriptionChip("About", null) { onChannel(id, ch.name) } }
                        }
                        items(ch.links, key = { "l:" + it.url }) { link ->
                            DescriptionChip(link.title, link.iconUrl) { runCatching { uri.openUri(link.url) } }
                        }
                    }
                }
            }
        }
        if (info.descriptionCards.isNotEmpty()) {
            items(info.descriptionCards, key = { "card:" + (it.videoId ?: "") + (it.playlistId ?: "") + (it.url ?: "") + it.title }) { card ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        val video = card.videoId?.let { id ->
                            FeedVideo(id, card.title, info.descriptionChannel?.name.orEmpty(), null, card.thumbnailUrl, card.badge, null, null, false)
                        }
                        val playlistId = card.playlistId
                        val url = card.url
                        when {
                            playlistId != null && video != null -> actions.onPlaylistVideo(video, playlistId)
                            video != null -> actions.onVideo(video)
                            url != null -> runCatching { uri.openUri(url) }
                        }
                    }.padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(128.dp).aspectRatio(16f / 9f).clip(AppCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        AsyncImage(card.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        card.badge?.let {
                            Text(
                                it, fontSize = 11.sp, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(AppCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(card.title, fontSize = 15.sp, lineHeight = 19.sp, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        card.subtitle?.let { Text(it, fontSize = 12.sp, color = dim, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
        item(key = "details") {
            Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 28.dp)) {
                Text("Video details", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = on)
                Spacer(Modifier.height(8.dp))
                info.dateFull?.let { DetailLine(Icons.Rounded.CalendarToday, "Date", it) }
                (info.viewsFull ?: info.viewsShort)?.let { DetailLine(Icons.Rounded.PlayCircleOutline, "Views", it.removeSuffix(" views")) }
                info.likesText?.let { DetailLine(Icons.Outlined.ThumbUp, "Likes", it) }
                info.attributeSections.firstOrNull { it.title == "Music" }?.let { music ->
                    DetailLine(Icons.Rounded.MusicNote, "Music", music.subtitle ?: "${music.items.size} songs")
                }
            }
        }
    }
}

/** One outlined chip under the description's channel: its pages, then its own links. */
@Composable
private fun DescriptionChip(label: String, iconUrl: String?, onClick: () -> Unit) {
    val on = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.clip(AppCornerShape(50)).border(1.dp, on.copy(alpha = 0.25f), AppCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (iconUrl != null) AsyncImage(iconUrl, null, modifier = Modifier.size(18.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = on)
    }
}

@Composable
private fun DetailLine(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    val on = MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = on.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
        Text(label, fontSize = 15.sp, color = on.copy(alpha = 0.8f), modifier = Modifier.weight(1f).padding(start = 14.dp))
        Text(value, fontSize = 15.sp, color = on)
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(AppCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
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
            // The count rides along so a page that still leaves the end in view asks for the next.
            ((layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 3) to state.value.comments.size
        }.collect { (nearEnd, _) ->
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

private const val TIMED = "Timed"
private const val OLDEST = "Oldest"

/** YouTube has no oldest-first order: Newest is read for up to this many pages and turned round. */
private const val OLDEST_PAGES = 25

/** Timed filters the Top order as it pages; it stops looking after this many pages. */
private const val TIMED_PAGES = 15

/** One comment's replies, as far as they have been read. */
private data class ReplyThread(val replies: List<Comment>, val continuation: String?, val loading: Boolean)

/** A level-3 reply whose own replies opened in the side panel. */
private data class DeepThread(val replies: List<Comment>, val children: List<List<Int>>, val anchor: Int)

/** One line of a drawn thread. */
private sealed interface ThreadItem {
    val level: Int
    val key: String
}
private data class CommentItem(
    val comment: Comment,
    override val level: Int,
    override val key: String,
    /** A tap on the comment: opens or folds its replies. */
    val onTap: (() -> Unit)? = null,
) : ThreadItem
private data class ButtonItem(val label: String, val down: Boolean, override val level: Int, override val key: String, val onClick: () -> Unit) : ThreadItem
private data class LoadingItem(override val level: Int, override val key: String) : ThreadItem

private fun repliesLabel(count: Int) = if (count == 1) "1 reply" else "$count replies"
private fun repliesLabel(count: String) = if (count == "1") "1 reply" else "$count replies"

private fun authorHandle(author: String) = author.trim().let { if (it.startsWith("@")) it else "@$it" }

/** Whether [text] names a time inside the video, so the Timed filter keeps it. */
private fun hasTime(text: String, durationMs: Long): Boolean =
    RichPattern.findAll(text).any { m -> m.groups[4]?.value?.let { durationMs <= 0L || timeMs(it) <= durationMs } == true }

private fun timeMs(time: String): Long = time.split(':').fold(0L) { total, part -> total * 60 + (part.toLongOrNull() ?: 0L) } * 1000

@Composable
private fun CommentsPanel(first: CommentsPage?, actions: WatchActions, durationMs: Long, seekMs: (Long) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ytSorts = remember(first) { first?.sorts.orEmpty() }
    var page by remember(first) { mutableStateOf(first) }
    var sort by remember(first) { mutableStateOf(ytSorts.firstOrNull { it.selected }?.title ?: ytSorts.firstOrNull()?.title) }
    var oldestCut by remember(first) { mutableStateOf(false) }
    val threads = remember(first) { mutableStateMapOf<String, ReplyThread>() }
    var deep by remember { mutableStateOf<DeepThread?>(null) }
    var lastDeep by remember { mutableStateOf<DeepThread?>(null) }
    if (deep != null) lastDeep = deep
    // A time past the end of the video is just a number, not a place to go.
    val seek: (Long) -> Unit = { ms -> if (durationMs <= 0L || ms <= durationMs) seekMs(ms) }

    fun loadReplies(comment: Comment, token: String) {
        val key = comment.commentId
        threads[key] = (threads[key] ?: ReplyThread(emptyList(), null, false)).copy(loading = true)
        scope.launch {
            val more = actions.comments(token)
            val now = threads[key] ?: return@launch
            threads[key] = ReplyThread(now.replies + more?.comments.orEmpty(), more?.continuation, false)
        }
    }

    fun rowsFor(top: Comment, index: Int): List<ThreadItem> {
        val token = top.repliesToken
        val count = top.replyCount
        val thread = threads[top.commentId]
        val toggle: (() -> Unit)? = if (token == null || count == null) null else {
            { if (threads[top.commentId] == null) loadReplies(top, token) else threads.remove(top.commentId) }
        }
        val rows = mutableListOf<ThreadItem>(CommentItem(top, 0, "c:$index:${top.commentId}", toggle))
        if (token == null || count == null) return rows
        if (thread == null) {
            rows += ButtonItem(repliesLabel(count), down = true, level = 1, key = "open:$index") { loadReplies(top, token) }
            return rows
        }
        val replies = thread.replies
        val parents = io.musiync.app.data.innertube.replyParents(replies, authorHandle(top.author))
        val children = List(replies.size) { i -> parents.indices.filter { parents[it] == i } }
        fun descendants(i: Int): Int = children[i].sumOf { 1 + descendants(it) }
        fun walk(i: Int, level: Int) {
            rows += CommentItem(replies[i], level, "r:$index:$i")
            if (level == 3 && children[i].isNotEmpty()) {
                // A fourth level goes to the side panel rather than further in.
                rows += ButtonItem(repliesLabel(descendants(i)), down = false, level = 4, key = "deep:$index:$i") {
                    deep = DeepThread(replies, children, i)
                }
            } else {
                children[i].forEach { walk(it, level + 1) }
            }
        }
        parents.indices.filter { parents[it] < 0 }.forEach { walk(it, 1) }
        val more = thread.continuation
        when {
            thread.loading -> rows += LoadingItem(1, "load:$index")
            more != null -> rows += ButtonItem("More replies", down = true, level = 1, key = "more:$index") { loadReplies(top, more) }
        }
        return rows
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            PanelHeader("Comments", onClose = onClose)
            val shown = page
            if (ytSorts.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (ytSorts.map { it.title } + listOf(TIMED, OLDEST)).forEach { title ->
                        val on = title == sort
                        Text(
                            title, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            color = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.clip(AppCornerShape(8.dp))
                                .background(if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    if (title == sort) return@clickable
                                    sort = title
                                    threads.clear()
                                    oldestCut = false
                                    when (title) {
                                        // Timed reads the Top order and keeps the comments that name a time.
                                        TIMED -> page = first
                                        OLDEST -> {
                                            val token = ytSorts.lastOrNull()?.token ?: return@clickable
                                            page = null
                                            scope.launch {
                                                // shortcut: only the newest OLDEST_PAGES pages are read, so on a video with more comments than that these are the oldest of those, not the very first.
                                                val firstPage = actions.comments(token)
                                                var all = firstPage?.comments.orEmpty()
                                                var next = firstPage?.continuation
                                                var read = 1
                                                while (next != null && read < OLDEST_PAGES) {
                                                    val more = actions.comments(next) ?: break
                                                    all = all + more.comments
                                                    next = more.continuation
                                                    read++
                                                }
                                                oldestCut = next != null
                                                if (sort == OLDEST) page = CommentsPage(firstPage?.countText, all.reversed(), null, ytSorts)
                                            }
                                        }
                                        else -> {
                                            val token = ytSorts.firstOrNull { it.title == title }?.token ?: return@clickable
                                            page = null
                                            scope.launch { actions.comments(token)?.let { if (sort == title) page = it.copy(sorts = ytSorts) } }
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
            }
            if (shown == null) {
                Loading()
                return@Column
            }
            var timedPages by remember(shown, sort) { mutableIntStateOf(0) }
            val (listState, paged) = rememberPaged(shown) { token ->
                if (sort == TIMED && ++timedPages > TIMED_PAGES) null else actions.comments(token)
            }
            val list = paged.value
            val visible = if (sort == TIMED) list.comments.filter { hasTime(it.text, durationMs) } else list.comments
            val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)) {
                if (sort == OLDEST && oldestCut) {
                    item(key = "cut") {
                        Text(
                            "The oldest of the latest ${list.comments.size} comments", fontSize = 12.sp, color = dim,
                            modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                        )
                    }
                }
                if (sort == TIMED && visible.isEmpty() && !list.loading) {
                    item(key = "none") {
                        Text(
                            "No comments with a time in the video yet", fontSize = 13.sp, color = dim,
                            modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 16.dp),
                        )
                    }
                }
                visible.forEachIndexed { index, comment ->
                    val rows = rowsFor(comment, index)
                    val decos = threadDecorations(rows)
                    rows.forEachIndexed { i, row ->
                        item(key = row.key) { ThreadRow(row, decos[i], seek) }
                    }
                }
                if (list.loading) item(key = "more") { Loading() }
            }
        }

        // A fourth level of replies slides in over the list, from the left.
        BackHandler(enabled = deep != null) { deep = null }
        androidx.compose.animation.AnimatedVisibility(
            visible = deep != null,
            enter = androidx.compose.animation.slideInHorizontally { -it },
            exit = androidx.compose.animation.slideOutHorizontally { -it },
        ) {
            val open = lastDeep ?: return@AnimatedVisibility
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                PanelHeader("Replies", onBack = { deep = null }, onClose = onClose)
                val rows = remember(open) {
                    val out = mutableListOf<ThreadItem>()
                    fun walk(i: Int, level: Int) {
                        out += CommentItem(open.replies[i], minOf(level, 3), "d:$i")
                        open.children[i].forEach { walk(it, level + 1) }
                    }
                    walk(open.anchor, 0)
                    out
                }
                val decos = remember(rows) { threadDecorations(rows) }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    rows.forEachIndexed { i, row -> item(key = row.key) { ThreadRow(row, decos[i], seek) } }
                }
            }
        }
    }
}

/** The lines a thread row draws: which ancestors' lines pass by it, and whether its own runs on to its replies. */
private data class ThreadDeco(val rails: Set<Int>, val down: Boolean)

/** For each row: the levels whose line runs past it, and whether a reply to it follows. */
private fun threadDecorations(rows: List<ThreadItem>): List<ThreadDeco> = rows.indices.map { i ->
    val level = rows[i].level
    val rails = (0 until level).filter { k ->
        // The line from level k runs on while another row at k + 1 comes before the thread climbs back to k.
        rows.drop(i + 1).firstOrNull { it.level <= k + 1 }?.level == k + 1
    }.toSet()
    ThreadDeco(rails, down = rows.getOrNull(i + 1)?.let { it.level > level } == true)
}

private val ThreadStart = PAGE_GUTTER
private val ThreadIndent = 28.dp
private val TopAvatar = 28.dp
private val ReplyAvatar = 22.dp
private val RowTop = 12.dp

private fun threadStart(level: Int) = ThreadStart + ThreadIndent * level
private fun avatarSize(level: Int) = if (level == 0) TopAvatar else ReplyAvatar
private fun lineX(level: Int) = threadStart(level) + avatarSize(level) / 2

@Composable
private fun ThreadRow(row: ThreadItem, deco: ThreadDeco, seek: (Long) -> Unit) {
    val on = MaterialTheme.colorScheme.onSurface
    val lineColor = on.copy(alpha = 0.25f)
    val level = row.level
    val isComment = row is CommentItem
    Box(
        Modifier.fillMaxWidth().drawBehind {
            val stroke = 1.dp.toPx()
            val curve = 10.dp.toPx()
            val mid = if (isComment) (RowTop + avatarSize(level) / 2).toPx() else size.height / 2
            // Ancestors' lines passing by.
            deco.rails.filter { it < level - 1 }.forEach { k ->
                val x = lineX(k).toPx()
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), stroke)
            }
            if (level > 0) {
                val x = lineX(level - 1).toPx()
                val end = threadStart(level).toPx() - 4.dp.toPx()
                drawPath(
                    Path().apply {
                        moveTo(x, 0f)
                        lineTo(x, mid - curve)
                        quadraticTo(x, mid, x + curve, mid)
                        lineTo(end, mid)
                    },
                    lineColor,
                    style = Stroke(stroke),
                )
                if (level - 1 in deco.rails) drawLine(lineColor, Offset(x, mid - curve), Offset(x, size.height), stroke)
            }
            if (deco.down && isComment) {
                val x = lineX(level).toPx()
                drawLine(lineColor, Offset(x, (RowTop + avatarSize(level) + 4.dp).toPx()), Offset(x, size.height), stroke)
            }
        },
    ) {
        when (row) {
            is CommentItem -> CommentRow(row.comment, level, seek, row.onTap)
            is ButtonItem -> Row(
                Modifier.padding(start = threadStart(level), top = 6.dp, bottom = 10.dp)
                    .clip(AppCornerShape(50)).clickable(onClick = row.onClick).padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(row.label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = on)
                Icon(if (row.down) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight, null, tint = on, modifier = Modifier.size(20.dp))
            }
            is LoadingItem -> Box(Modifier.padding(start = threadStart(level))) { Loading() }
        }
    }
}

@Composable
private fun CommentRow(comment: Comment, level: Int, seek: (Long) -> Unit, onTap: (() -> Unit)? = null) {
    val on = MaterialTheme.colorScheme.onSurface
    val dim = on.copy(alpha = 0.6f)
    Row(
        Modifier.fillMaxWidth().then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier).padding(start = threadStart(level), end = PAGE_GUTTER, top = RowTop, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AsyncImage(
            comment.avatarUrl, null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(avatarSize(level)).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        )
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
            ClampedCommentText(comment.text, seek, onTap)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ThumbUp, null, tint = on, modifier = Modifier.size(18.dp))
                Text(comment.likesText.orEmpty(), fontSize = 12.sp, color = on, modifier = Modifier.padding(start = 6.dp).width(36.dp))
                Icon(Icons.Outlined.ThumbDown, null, tint = on, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * Four lines, then "Read more"; open, "Show less" folds it back. A tap elsewhere on the text
 * is the comment's (its replies). A time in it seeks the video. Not in the translation language, it
 * offers "Translate" at the right of that line.
 */
@Composable
private fun ClampedCommentText(raw: String, seek: (Long) -> Unit, onTap: (() -> Unit)?) {
    val on = MaterialTheme.colorScheme.onSurface
    val preferred by io.musiync.app.ui.player.PlayerSettings.translationLanguage.collectAsStateWithLifecycle()
    val locale = io.musiync.app.ui.player.appLanguageTag()
    val target = remember(locale, preferred) { io.musiync.app.ui.player.translationTarget(locale, preferred) }
    val translation by produceState<String?>(null, raw, target) {
        value = io.musiync.app.data.lyrics.LyricsTranslation.translateText(raw, target)
    }
    var showTranslation by remember(raw) { mutableStateOf(false) }
    val shown = translation?.takeIf { showTranslation } ?: raw
    val text = remember(shown) { richText(shown) }
    var open by remember(raw) { mutableStateOf(false) }
    var clipped by remember(raw) { mutableStateOf(false) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text, fontSize = 14.sp, lineHeight = 20.sp, color = on,
        maxLines = if (open) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis,
        onTextLayout = {
            layout = it
            if (!open) clipped = it.hasVisualOverflow
        },
        modifier = Modifier.animateContentSize().pointerInput(text) {
            detectTapGestures { pos ->
                val offset = layout?.getOffsetForPosition(pos)
                val time = offset?.let { text.getStringAnnotations(TIME_TAG, it, it).firstOrNull()?.item?.toLongOrNull() }
                if (time != null) seek(time) else onTap?.invoke()
            }
        },
    )
    if (clipped || open || translation != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (clipped || open) {
                Text(
                    if (open) "Show less" else "Read more", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = on.copy(alpha = 0.7f),
                    modifier = Modifier.clickable { open = !open }.padding(vertical = 2.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (translation != null) {
                Text(
                    if (showTranslation) "See original" else "Translate", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = LinkBlue,
                    modifier = Modifier.clickable { showTranslation = !showTranslation }.padding(vertical = 2.dp),
                )
            }
        }
    }
}

private val LinkBlue = Color(0xFF3EA6FF)
private const val TIME_TAG = "time"
private val RichPattern = Regex("""(@[\w.\-]+)|(#[\w]+)|(https?://\S+)|(\b\d{1,2}:\d{2}(?::\d{2})?\b)""")

/**
 * @mentions, #tags, links and timestamps in YouTube's blue. A link opens on tap (Text handles
 * [LinkAnnotation]s itself); a timestamp carries its time for a tap to seek to, and seeks
 * straight away when [onTime] is given.
 */
private fun richText(text: String, onTime: ((Long) -> Unit)? = null): AnnotatedString = buildAnnotatedString {
    val blue = SpanStyle(color = LinkBlue)
    var at = 0
    RichPattern.findAll(text).forEach { m ->
        append(text.substring(at, m.range.first))
        val time = m.groups[4]?.value
        val url = m.groups[3]?.value
        when {
            url != null -> {
                // A sentence's closing punctuation is not part of the address.
                val clean = url.trimEnd('.', ',', ')', '!', '?', ';', ':', '"', '\'')
                withLink(LinkAnnotation.Url(clean, TextLinkStyles(blue))) { append(clean) }
                append(url.substring(clean.length))
            }
            time != null -> {
                val ms = timeMs(time)
                pushStringAnnotation(TIME_TAG, ms.toString())
                if (onTime != null) {
                    withLink(LinkAnnotation.Clickable(TIME_TAG, TextLinkStyles(blue)) { onTime(ms) }) { append(m.value) }
                } else {
                    withStyle(blue) { append(m.value) }
                }
                pop()
            }
            else -> withStyle(blue) { append(m.value) }
        }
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
                    Box(Modifier.width(150.dp).aspectRatio(16f / 9f).clip(AppCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        AsyncImage(video.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                        video.durationText?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(AppCornerShape(4.dp))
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
private val BufferedGray = Color(0xFF8C8C8C)

/** The app icon's pink-to-blue. */
val MusiyncGradient = Brush.linearGradient(listOf(Color(0xFFFEA5DC), Color(0xFFBB78FA), Color(0xFF83D0FC)))

/**
 * YouTube's captions (the channel's, else auto-generated), the lines for where
 * the video is. In its own scope so the playhead's tick redraws only this.
 */
@Composable
private fun Captions(videoId: String, position: PlaybackPosition, modifier: Modifier) {
    val tracks by produceState<List<CaptionTrack>?>(null, videoId) { value = YouTubeCaptions.tracks(videoId) }
    val track = tracks?.let { YouTubeCaptions.pick(it, WatchMode.captionTrack, java.util.Locale.getDefault().language) } ?: return
    val cues by produceState<List<CaptionCue>?>(null, track) { value = YouTubeCaptions.cues(track) }
    val list = cues ?: return
    val at = position.positionMs
    // Auto-generated lines overlap as they roll up; the last two showing read as YouTube's.
    val showing = list.filter { at >= it.startMs && at < it.endMs }.takeLast(2)
    if (showing.isEmpty()) return
    Text(
        showing.joinToString("\n") { it.text }, fontSize = 15.sp, lineHeight = 20.sp, color = Color.White, textAlign = TextAlign.Center,
        modifier = modifier.clip(AppCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** The video's chapters as YouTube lists them: picture, title, and the time in its own chip. */
@Composable
private fun ChaptersPanel(chapters: List<WatchChapter>, position: PlaybackPosition, seekMs: (Long) -> Unit, onClose: () -> Unit) {
    PanelHeader("Chapters", onClose = onClose)
    val current = chapters.indexOfLast { it.startMs <= position.positionMs }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (current - 1).coerceAtLeast(0))
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
        itemsIndexed(chapters, key = { i, c -> "ch:$i:${c.startMs}" }) { index, chapter ->
            Row(
                Modifier.fillMaxWidth()
                    .background(if (index == current) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent)
                    .clickable { seekMs(chapter.startMs) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(150.dp).aspectRatio(16f / 9f).clip(AppCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    chapter.thumbnailUrl?.let { AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(chapter.title, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        clock(chapter.startMs), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TimestampBlue,
                        modifier = Modifier.clip(AppCornerShape(4.dp)).background(TimestampBlue.copy(alpha = 0.15f)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

private val TimestampBlue = Color(0xFF3EA6FF)

private fun clock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** How far the watch page's picture pinches in. */
private const val MAX_VIDEO_ZOOM = 5f
