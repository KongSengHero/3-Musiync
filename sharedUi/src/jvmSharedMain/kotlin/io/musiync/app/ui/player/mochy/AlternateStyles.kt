// After Mochy Music (GPLv3): ui/player/styles/AlternatePlayerStyles.kt and StyleKit.kt.
// Mochy's poster, timeline and lyrics-stage designs, redrawn on Musiync's own player state
// rather than Mochy's player connection, carousel and lyrics engine.
package io.musiync.app.ui.player.mochy

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.musiync.app.data.lyrics.LyricLine
import io.musiync.app.data.settings.PlayerStyle
import io.musiync.app.data.settings.PlayerTheme
import io.musiync.app.playback.PlaybackPosition
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Everything an alternate style reads from the player, and the buttons it can press. */
class StyleState(
    val title: String,
    val artist: String,
    val artwork: String?,
    val isPlaying: Boolean,
    val position: PlaybackPosition,
    val durationMs: Long,
    val lyrics: List<LyricLine>?,
    val previousEnabled: Boolean,
    val nextEnabled: Boolean,
    val onPlayPause: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onSeekFraction: (Float) -> Unit,
    val onOpenLyrics: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onOpenMenu: () -> Unit,
    val onCollapse: () -> Unit,
)

/** Mochy's alternate player designs, full screen. */
@Composable
fun AlternatePlayerStyle(style: PlayerStyle, state: StyleState, modifier: Modifier = Modifier) {
    val colors = rememberAmbientColors(state.artwork)
    val livePosition = rememberLivePositionMs(state.position, state.isPlaying)
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            // a tap anywhere plays or pauses, as on Mochy's styles
            .pointerInput(state.onPlayPause) { detectTapGestures(onDoubleTap = { state.onPlayPause() }) },
    ) {
        when (style) {
            PlayerStyle.POSTER -> PosterStyle(state, colors, livePosition)
            PlayerStyle.TIMELINE -> TimelineStyle(state, colors, livePosition)
            PlayerStyle.LYRICS -> LyricsStageStyle(state, colors, livePosition)
            PlayerStyle.FLAGSHIP, PlayerStyle.CLASSIC -> Unit
        }
        TopBar(state)
    }
}

// the playhead between reports, carried on by the frame clock while it plays
@Composable
private fun rememberLivePositionMs(position: PlaybackPosition, playing: Boolean): () -> Long {
    val now = remember { mutableLongStateOf(System.nanoTime()) }
    LaunchedEffect(playing) {
        while (playing && isActive) withFrameNanos { now.longValue = System.nanoTime() }
    }
    return {
        val base = position.positionMs
        if (playing && position.advancing) base + ((now.longValue - position.sampledAtNanos) / 1_000_000L).coerceAtLeast(0L)
        else base
    }
}

private val Ink = Color.White
private val InkSoft = Color.White.copy(alpha = 0.62f)

@Composable
private fun BoxScope.TopBar(state: StyleState) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(top = top + 8.dp, start = 12.dp, end = 12.dp),
    ) {
        RoundButton(Icons.Rounded.KeyboardArrowDown, null, state.onCollapse)
        Spacer(Modifier.weight(1f))
        RoundButton(Icons.Rounded.Lyrics, null, state.onOpenLyrics)
        Spacer(Modifier.width(8.dp))
        RoundButton(Icons.AutoMirrored.Rounded.QueueMusic, null, state.onOpenQueue)
        Spacer(Modifier.width(8.dp))
        RoundButton(Icons.Rounded.MoreHoriz, null, state.onOpenMenu)
    }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String?, onClick: () -> Unit, size: Dp = 40.dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = Ink, modifier = Modifier.size(size * 0.55f))
    }
}

/** Mochy's three transport circles: back, play and next, each a soft white disc. */
@Composable
private fun TransportCircles(state: StyleState, size: Dp = 56.dp) {
    val scope = rememberCoroutineScope()
    val back = remember { SkipCycleState() }
    val next = remember { SkipCycleState() }
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Circle(size, enabled = state.previousEnabled, onClick = { scope.launch { back.step() }; state.onPrevious() }) {
            AnimatedSkipGlyph(back, backwards = true, color = Ink, width = size * 0.42f)
        }
        Circle(size * 1.25f, fill = Color.White, onClick = state.onPlayPause) {
            AnimatedPlayGlyph(state.isPlaying, color = Color.Black, height = size * 0.42f)
        }
        Circle(size, enabled = state.nextEnabled, onClick = { scope.launch { next.step() }; state.onNext() }) {
            AnimatedSkipGlyph(next, backwards = false, color = Ink, width = size * 0.42f)
        }
    }
}

@Composable
private fun Circle(
    size: Dp,
    fill: Color = Color.White.copy(alpha = 0.14f),
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.36f },
    ) {
        content()
    }
}

// ---- Poster ----------------------------------------------------------------------------

/**
 * The cover cut into a great circle swung in from the top-left corner over the ambient
 * backdrop, and under it the current lyric line (or the title) set big, with the artist and
 * title small beneath.
 */
@Composable
private fun PosterStyle(state: StyleState, colors: AmbientColors, position: () -> Long) {
    MochyBackdrop(
        theme = PlayerTheme.AMBIENT,
        colors = colors,
        running = state.isPlaying,
        blurredCover = {},
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        CircleCover(
            url = state.artwork,
            center = Offset(0.13f, 0.06f),
            radius = 1.14f,
            unit = w,
            modifier = Modifier.fillMaxWidth().height(w * 1.22f),
        )
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 28.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = (w * 1.24f).coerceAtMost(h * 0.56f), start = 28.dp, end = 22.dp, bottom = bottom),
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                BigWords(state, position, baseSize = (w.value * 0.11f).coerceIn(30f, 54f))
            }
            Text(state.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(state.artist, color = InkSoft, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            ThinProgress(state, position)
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TransportCircles(state) }
        }
    }
}

/** The line being sung, big, sliding up as the next one comes in; the title when there are no synced words. */
@Composable
private fun BigWords(state: StyleState, position: () -> Long, baseSize: Float) {
    val lines = state.lyrics?.takeIf { it.isNotEmpty() }
    val index by remember(lines) {
        derivedStateOf { lines?.let { l -> l.indexOfLast { it.timeMs <= position() } } ?: -1 }
    }
    val text = when {
        lines == null -> state.title
        index < 0 -> "♪"
        else -> lines[index].text.ifBlank { "♪" }
    }
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(tween(380)) { it / 3 } + fadeIn(tween(380))) togetherWith
                (slideOutVertically(tween(300)) { -it / 3 } + fadeOut(tween(240)))
        },
        label = "mochyBigWords",
    ) { words ->
        Text(
            text = words,
            color = Ink,
            fontSize = baseSize.sp,
            lineHeight = (baseSize * 1.04f).sp,
            letterSpacing = (-0.035).em,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CircleCover(url: String?, center: Offset, radius: Float, unit: Dp, modifier: Modifier) {
    val unitPx = with(LocalDensity.current) { unit.toPx() }
    val c = Offset(center.x * unitPx, center.y * unitPx)
    val r = radius * unitPx
    val shape = remember(c, r) { GenericShape { _, _ -> addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r)) } }
    Box(
        modifier = modifier.drawBehind {
            val shadow = c + Offset(0f, 10.dp.toPx())
            drawCircle(
                brush = Brush.radialGradient(
                    0.9f to Color.Black.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                    center = shadow,
                    radius = r * 1.06f,
                ),
                radius = r * 1.06f,
                center = shadow,
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Color.White.copy(alpha = 0.06f))
                .drawWithContent {
                    drawContent()
                    // the rim shaded so the disc reads as lifted off the page
                    drawCircle(
                        brush = Brush.radialGradient(0.82f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.28f), center = c, radius = r),
                        radius = r,
                        center = c,
                    )
                },
        ) {
            if (url != null) {
                AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun ThinProgress(state: StyleState, position: () -> Long) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(18.dp)
            .pointerInput(state.onSeekFraction) {
                detectTapGestures { state.onSeekFraction((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .drawBehind {
                val y = size.height / 2f
                val stroke = 4.dp.toPx()
                val f = fraction(position(), state.durationMs)
                drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(Color.White, Offset(0f, y), Offset(size.width * f, y), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            },
    )
}

private fun fraction(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

private fun clock(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

// ---- Timeline and Lyrics stage ---------------------------------------------------------

/**
 * The song as time: the screen split into what has played and what is left, the line between
 * them the playhead running down the screen, with the elapsed and total times riding either side
 * of it in huge type. [header] sits at the top, above where the line starts.
 */
@Composable
private fun RidingTimes(
    state: StyleState,
    colors: AmbientColors,
    position: () -> Long,
    topReserve: Dp,
    header: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 56.dp
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 120.dp
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val runTop = with(density) { (top + topReserve).toPx() }
        val runBottom = with(density) { (maxHeight - bottom).toPx() }
        // played above the line, still to come below it
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val y = runTop + (runBottom - runTop) * fraction(position(), state.durationMs)
                    drawRect(colors.tone(ToneAccent))
                    drawRect(colors.tone(ToneDeep), topLeft = Offset(0f, y), size = androidx.compose.ui.geometry.Size(size.width, size.height - y))
                    drawLine(Color.White.copy(alpha = 0.85f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
                }
                .pointerInput(state.onSeekFraction, runTop, runBottom) {
                    detectTapGestures { tap ->
                        if (tap.y in runTop..runBottom) state.onSeekFraction(((tap.y - runTop) / (runBottom - runTop)).coerceIn(0f, 1f))
                    }
                },
        )
        val timeSize = (maxWidth.value * 0.2f).coerceIn(56f, 110f)
        val timeHeight = with(density) { (timeSize * 1.0f).sp.toPx() }
        // the elapsed time just above the line, the total just below it
        Text(
            text = clock(position()),
            color = Ink,
            fontSize = timeSize.sp,
            lineHeight = timeSize.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.05).em,
            modifier = Modifier
                .padding(start = 22.dp)
                .offset {
                    val y = runTop + (runBottom - runTop) * fraction(position(), state.durationMs)
                    IntOffset(0, (y - timeHeight - 4.dp.toPx()).roundToInt())
                },
        )
        Text(
            text = clock(state.durationMs),
            color = InkSoft,
            fontSize = timeSize.sp,
            lineHeight = timeSize.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.05).em,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 22.dp)
                .offset {
                    val y = runTop + (runBottom - runTop) * fraction(position(), state.durationMs)
                    IntOffset(0, (y + 4.dp.toPx()).roundToInt())
                },
        )
        Box(Modifier.fillMaxWidth().padding(top = top)) { header() }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 36.dp),
        ) { TransportCircles(state) }
    }
}

@Composable
private fun TimelineStyle(state: StyleState, colors: AmbientColors, position: () -> Long) {
    val icon = 64.dp
    RidingTimes(state, colors, position, topReserve = icon + 24.dp) {
        Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = state.artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(icon)
                    .clip(RoundedCornerShape(icon * 0.26f))
                    .background(Color.White.copy(alpha = 0.08f)),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(state.title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.artist, color = InkSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LyricsStageStyle(state: StyleState, colors: AmbientColors, position: () -> Long) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val lyricHeight = maxHeight * 0.3f
        val wordSize = (maxWidth.value * 0.105f).coerceIn(30f, 56f)
        RidingTimes(state, colors, position, topReserve = lyricHeight + 8.dp) {
            Box(Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(lyricHeight)) {
                BigWords(state, position, baseSize = wordSize)
            }
        }
    }
}
