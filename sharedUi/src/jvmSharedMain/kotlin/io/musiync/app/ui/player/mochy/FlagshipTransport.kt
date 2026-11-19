// Ported from Mochy Music (GPLv3): ui/player/flagship/FlagshipTransport.kt and TransportIcons.kt
package io.musiync.app.ui.player.mochy

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// the design's phone is this many of its units across; one unit is the screen's width over this
private const val DesignWidth = 1172f

// where each button's centre sits across the row, as in the design
private val ThreeCentres = floatArrayOf(0.215f, 0.5f, 0.785f)

private val ButtonTouch = 76.dp

// how small play and pause get before they swap and spring back
private const val SquashLow = 0.5f

// the play triangle and one skip triangle from the design (transport_play.xml, transport_skip.xml), moved to the origin
private val PlayPath: Path by lazy {
    PathParser().parsePathString(
        "M501.5 62.3135C515.5 70.3964 515.5 90.6036 501.5 98.6865L424.25 143.287C410.25 151.37 392.75 141.266 392.75 125.1" +
            "L392.75 35.8997C392.75 19.7339 410.25 9.63025 424.25 17.7132L501.5 62.3135Z",
    ).toPath().apply { translate(Offset(-392.75f, -14.87f)) }
}
private val PlaySize = Size(119.25f, 131.26f)
private val SkipPath: Path by lazy {
    PathParser().parsePathString(
        "M845.767 68.4406C854.832 74.36 854.832 87.64 845.767 93.5594L779.451 136.864C769.474 143.379 756.25 136.22 756.25 124.304" +
            "L756.25 37.6958C756.25 25.78 769.474 18.6214 779.451 25.1364L845.767 68.4406Z",
    ).toPath().apply { translate(Offset(-756.25f, -22.67f)) }
}
private val SkipSize = Size(96.32f, 116.66f)
private const val SkipStep = 61f
private const val PairWidth = 157.32f
private const val PlayShift = 12.88f

/**
 * Mochy's flagship transport: back, play and next wide apart with nothing
 * round them. Play squashes as it swaps to pause; each skip runs its two
 * triangles a step forward.
 */
@Composable
fun FlagshipTransportRow(
    isPlaying: Boolean,
    isLoading: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    previousLabel: String,
    playLabel: String,
    pauseLabel: String,
    nextLabel: String,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // one design unit, so the whole row keeps the design's proportions on any screen
        val unit = (maxWidth / DesignWidth).coerceIn(0.27.dp, 0.42.dp)
        SlotRow(ThreeCentres) {
            SkipButton(unit, backwards = true, enabled = previousEnabled, onClick = onPrevious, description = previousLabel)
            if (isLoading) {
                Box(Modifier.size(ButtonTouch), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                }
            } else {
                PlayButton(unit, playing = isPlaying, onClick = onPlayPause, description = if (isPlaying) pauseLabel else playLabel)
            }
            SkipButton(unit, backwards = false, enabled = nextEnabled, onClick = onNext, description = nextLabel)
        }
    }
}

// each child centred on its share of the width, all on one centre line
@Composable
private fun SlotRow(centres: FloatArray, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        val width = constraints.maxWidth
        layout(width, height) {
            placeables.forEachIndexed { i, p ->
                val x = (width * centres.getOrElse(i) { 0.5f } - p.width / 2f).roundToInt()
                p.place(x, (height - p.height) / 2)
            }
        }
    }
}

// shrinks a little under the finger and springs back, read while drawing only
@Composable
private fun pressScale(source: MutableInteractionSource): () -> Float {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 720f),
        label = "flagshipPress",
    )
    return { scale.value }
}

@Composable
private fun PlayButton(unit: Dp, playing: Boolean, onClick: () -> Unit, description: String) {
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    val glyph = rememberPlayGlyph(playing)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ButtonTouch)
            .graphicsLayer {
                val s = press()
                scaleX = s
                scaleY = s
            }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .semantics {
                contentDescription = description
                role = Role.Button
            },
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind { drawPlayGlyph(glyph, unit.toPx(), Color.White) },
        )
    }
}

@Composable
private fun SkipButton(unit: Dp, backwards: Boolean, enabled: Boolean, onClick: () -> Unit, description: String) {
    val scope = rememberCoroutineScope()
    val cycle = remember { SkipCycleState() }
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ButtonTouch)
            .graphicsLayer {
                val s = press()
                scaleX = s
                scaleY = s
                alpha = if (enabled) 1f else 0.36f
            }
            .clickable(interactionSource = source, indication = null, enabled = enabled) {
                scope.launch { cycle.step() }
                onClick()
            }
            .semantics {
                contentDescription = description
                role = Role.Button
            },
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind { drawSkipGlyph(cycle.phase(), unit.toPx(), Color.White, backwards) },
        )
    }
}

// play and pause swapping: the glyph squeezes small, swaps while it is tiny, then bounces back past full size
@Stable
internal class PlayGlyphState(playing: Boolean) {
    val squash = Animatable(1f)
    var showsPause by mutableStateOf(playing)
        private set

    suspend fun swapTo(playing: Boolean) {
        if (playing == showsPause && squash.value == 1f) return
        squash.animateTo(SquashLow, tween(durationMillis = 110, easing = FastOutLinearInEasing))
        showsPause = playing
        squash.animateTo(1f, spring(dampingRatio = 0.34f, stiffness = 420f))
    }
}

@Composable
internal fun rememberPlayGlyph(playing: Boolean): PlayGlyphState {
    val state = remember { PlayGlyphState(playing) }
    LaunchedEffect(playing) { state.swapTo(playing) }
    return state
}

// play or pause centred on the slot's centre, one design unit being unit px, squashed about that centre
internal fun DrawScope.drawPlayGlyph(glyph: PlayGlyphState, unit: Float, color: Color) {
    val s = glyph.squash.value
    val cx = size.width / 2f
    val cy = size.height / 2f
    withTransform({ scale(s, s, Offset(cx, cy)) }) {
        if (glyph.showsPause) {
            drawPause(cx, cy, PlaySize.height * unit, color)
        } else {
            val w = PlaySize.width * unit
            val h = PlaySize.height * unit
            withTransform({
                translate(cx + PlayShift * unit - w / 2f, cy - h / 2f)
                scale(unit, unit, Offset.Zero)
            }) {
                drawPath(PlayPath, color)
            }
        }
    }
}

// two thick bars with fully round ends, a narrow gap
private fun DrawScope.drawPause(cx: Float, cy: Float, playHeight: Float, color: Color) {
    val barW = playHeight * 0.29f
    val barH = playHeight * 0.86f
    val gap = playHeight * 0.145f
    val radius = CornerRadius(barW / 2f)
    drawRoundRect(color, Offset(cx - gap / 2f - barW, cy - barH / 2f), Size(barW, barH), radius)
    drawRoundRect(color, Offset(cx + gap / 2f, cy - barH / 2f), Size(barW, barH), radius)
}

// a skip button's cycle: each press moves it one step on, a spring carrying it so quick presses run together
@Stable
internal class SkipCycleState {
    val position = Animatable(0f)
    var target by mutableIntStateOf(0)
        private set

    suspend fun step() {
        target += 1
        position.animateTo(target.toFloat(), spring(dampingRatio = 0.6f, stiffness = 320f))
    }

    fun phase(): Float {
        val f = position.value - (target - 1)
        return if (f >= 0f) f else position.value - kotlin.math.floor(position.value)
    }
}

// the two triangles at phase f: the front one runs off and shrinks away, the back one takes its place, a new one grows in behind
internal fun DrawScope.drawSkipGlyph(phase: Float, unit: Float, color: Color, backwards: Boolean) {
    val w = SkipSize.width * unit
    val h = SkipSize.height * unit
    val step = SkipStep * unit
    val left = size.width / 2f - PairWidth * unit / 2f
    val top = size.height / 2f - h / 2f
    val f = phase.coerceAtLeast(0f)
    val gone = f.coerceAtMost(1f)
    withTransform({ if (backwards) scale(-1f, 1f, Offset(size.width / 2f, size.height / 2f)) }) {
        skipTriangle(left, top, w, h, unit, scale = f, alpha = (f * 2.5f).coerceIn(0f, 1f), color = color)
        skipTriangle(left + step * f, top, w, h, unit, scale = 1f, alpha = 1f, color = color)
        if (gone < 1f) {
            skipTriangle(left + step + step * 0.8f * gone, top, w, h, unit, scale = 1f - gone, alpha = 1f - gone, color = color)
        }
    }
}

private fun DrawScope.skipTriangle(x: Float, y: Float, w: Float, h: Float, unit: Float, scale: Float, alpha: Float, color: Color) {
    if (scale <= 0.001f || alpha <= 0.001f) return
    withTransform({
        scale(scale, scale, Offset(x + w / 2f, y + h / 2f))
        translate(x, y)
        scale(unit, unit, Offset.Zero)
    }) {
        drawPath(SkipPath, color, alpha = alpha)
    }
}

/** The flagship's play and pause on its own, for the alternate styles' buttons. */
@Composable
internal fun AnimatedPlayGlyph(playing: Boolean, color: Color, height: Dp, modifier: Modifier = Modifier) {
    val glyph = rememberPlayGlyph(playing)
    Spacer(
        modifier = modifier
            .size(height)
            .drawBehind { drawPlayGlyph(glyph, size.height / PlaySize.height, color) },
    )
}

/** The flagship's two skip triangles on their own, running a step each time [cycle] steps. */
@Composable
internal fun AnimatedSkipGlyph(cycle: SkipCycleState, backwards: Boolean, color: Color, width: Dp, modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier
            .size(width, width * (SkipSize.height / PairWidth))
            .drawBehind { drawSkipGlyph(cycle.phase(), size.width / PairWidth, color, backwards) },
    )
}
