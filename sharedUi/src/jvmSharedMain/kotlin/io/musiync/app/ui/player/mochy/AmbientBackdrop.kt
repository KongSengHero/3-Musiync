// Ported from Mochy Music (GPLv3): ui/player/flagship/AmbientBackdrop.kt, ControlsShade.kt,
// CoverVeil.kt and customize/PlayerBackgroundStyles.kt
package io.musiync.app.ui.player.mochy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import io.musiync.app.data.settings.PlayerTheme
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// the clock's loop, in seconds: every drift turns a whole number of times in it, so the wrap never shows
private const val LoopSeconds = 100f

// the colours are soft pools, so a quarter of the pixels scaled back up look the same at a sixteenth of the work
private const val Downscale = 4

// the drift is slow, so 30 steps a second look like 120
private const val StepsPerSecond = 30f

/** The GPU half of the ambient backdrop: AGSL on Android 13+, nothing elsewhere. */
internal interface AmbientShader {
    fun brush(width: Float, height: Float, time: Float, seamLeft: Color, seamRight: Color, deep: Color, accent: Color): Brush
}

internal expect fun createAmbientShader(): AmbientShader?

private val sharedAmbientShader: AmbientShader? by lazy { runCatching { createAmbientShader() }.getOrNull() }

/** The cover's colours drifting under the player; time is in seconds and loops every 100. */
@Composable
fun AmbientBackdrop(
    colors: AmbientColors,
    modifier: Modifier = Modifier,
    time: () -> Float,
) {
    val currentTime by rememberUpdatedState(time)
    // only tells the drawing when the next step is due, however often the clock itself ticks
    val step by remember { derivedStateOf { floor(currentTime() * StepsPerSecond) } }
    val shader = sharedAmbientShader
    Spacer(
        modifier = modifier
            .downscaledLayer()
            .then(
                if (shader != null) {
                    Modifier.drawBehind {
                        drawRect(
                            shader.brush(
                                size.width, size.height, step / StepsPerSecond,
                                colors.tone(ToneSeamLeft), colors.tone(ToneSeamRight),
                                colors.tone(ToneDeep), colors.tone(ToneAccent),
                            ),
                        )
                    }
                } else {
                    Modifier.drawWithCache {
                        val radius = size.maxDimension * 0.55f
                        onDrawBehind {
                            drawRect(colors.tone(ToneDeep))
                            val t = step / StepsPerSecond * (2f * PI.toFloat() / LoopSeconds)
                            listOf(ToneSeamLeft, ToneSeamRight, ToneAccent).forEachIndexed { i, index ->
                                val tone = colors.tone(index)
                                val brush = Brush.radialGradient(
                                    colors = listOf(tone, tone.copy(alpha = 0f)),
                                    center = Offset.Zero,
                                    radius = radius,
                                )
                                val cx = size.width * (0.25f + 0.5f * (i % 2) + 0.14f * sin(t * (i + 1) + i * 1.7f))
                                val cy = size.height * (0.55f + 0.18f * i / 2f + 0.08f * cos(t * (i + 2) + i))
                                translate(cx, cy) { drawCircle(brush, radius = radius, center = Offset.Zero) }
                            }
                        }
                    }
                },
            ),
    )
}

// lays the content out a quarter the size and draws it into a small layer of its own, scaled back up to fill the space
private fun Modifier.downscaledLayer(): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val small = measurable.measure(
        Constraints.fixed(
            ((width + Downscale - 1) / Downscale).coerceAtLeast(1),
            ((height + Downscale - 1) / Downscale).coerceAtLeast(1),
        ),
    )
    layout(width, height) {
        small.placeWithLayer(0, 0) {
            scaleX = Downscale.toFloat()
            scaleY = Downscale.toFloat()
            transformOrigin = TransformOrigin(0f, 0f)
            compositingStrategy = CompositingStrategy.Offscreen
        }
    }
}

/** Its own clock, looping every 100 seconds. */
@Composable
fun rememberAmbientClock(running: Boolean): () -> Float {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (isActive) {
            withFrameNanos { nanos ->
                time.floatValue = ((nanos / 1_000_000L) % (LoopSeconds * 1000f).toLong()) / 1000f
            }
        }
    }
    return { time.floatValue }
}

/**
 * Mochy's player backgrounds. [AMBIENT][PlayerTheme.AMBIENT] is the flagship's
 * drifting colours; the rest are its customize/ background styles.
 * [blurredCover] is the cover's blurred copy, laid over the colours as
 * Mochy's frosted mirror.
 */
@Composable
fun MochyBackdrop(
    theme: PlayerTheme,
    colors: AmbientColors,
    running: Boolean,
    blurredCover: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        when (theme) {
            PlayerTheme.DARK_GRADIENT -> Box(Modifier.fillMaxSize().background(DarkGradient))
            PlayerTheme.SOLID -> Box(
                Modifier.fillMaxSize().drawBehind { drawRect(colors.tone(ToneDeep)) },
            )
            PlayerTheme.COVER_GRADIENT -> {
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        drawRect(
                            Brush.verticalGradient(
                                0f to colors.tone(ToneAccent),
                                0.55f to colors.seam(),
                                1f to colors.tone(ToneDeep),
                            ),
                        )
                    },
                )
                blurredCover(Modifier.fillMaxSize().then(CoverGradientAlpha))
            }
            else -> {
                AmbientBackdrop(
                    colors = colors,
                    time = rememberAmbientClock(running),
                    modifier = Modifier.fillMaxSize(),
                )
                // the blurred mirror, soft enough that the colours still drift through it
                blurredCover(Modifier.fillMaxSize().then(AmbientCoverAlpha))
            }
        }
        // under the controls: the song's own colour rising toward the bottom (Mochy's cover veil)
        if (theme == PlayerTheme.AMBIENT || theme == PlayerTheme.COVER_GRADIENT) {
            Spacer(
                Modifier.fillMaxSize().drawBehind {
                    val seam = colors.seam()
                    drawRect(
                        Brush.verticalGradient(
                            0f to seam.copy(alpha = 0f),
                            VeilFrom to seam.copy(alpha = 0f),
                            1f to seam.copy(alpha = VeilStrength),
                        ),
                    )
                },
            )
        }
        ControlsShade(glare = { colors.glare() })
    }
}

private val AmbientCoverAlpha = Modifier.graphicsLayer { alpha = 0.55f }
private val CoverGradientAlpha = Modifier.graphicsLayer { alpha = 0.35f }
private const val VeilFrom = 0.3f
private const val VeilStrength = 0.7f

private val DarkGradient = Brush.verticalGradient(
    0f to Color(0xFF2A2A2E),
    0.55f to Color(0xFF1A1A1D),
    1f to Color(0xFF0E0E10),
)

// the design's shade starts here on the screen and runs to the bottom
private const val ShadeTop = 0.538f
private const val GlareTop = 0.48f
private const val GlareFull = 0.545f
private const val GlareShade = 0.3f

/** Mochy's dark shade under the controls, deeper when the picture under the title is white. */
@Composable
private fun ControlsShade(glare: () -> Float) {
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val shade = Brush.verticalGradient(
                0f to Color.Transparent,
                0.46f to Color.Black.copy(alpha = 0.24f),
                1f to Color.Black.copy(alpha = 0.24f),
                startY = size.height * ShadeTop,
                endY = size.height,
            )
            val glareDark = Brush.verticalGradient(
                0f to Color.Transparent,
                1f to Color.Black.copy(alpha = GlareShade),
                startY = size.height * GlareTop,
                endY = size.height * GlareFull,
            )
            onDrawBehind {
                drawRect(shade)
                val g = glare().coerceIn(0f, 1f)
                if (g > 0.004f) drawRect(glareDark, alpha = g)
            }
        },
    )
}
