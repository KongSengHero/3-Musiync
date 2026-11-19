// After Mochy Music (GPLv3): ui/player/customize/DiscCover.kt, TurntableArt.kt and PlayerCoverStyles.kt
package io.musiync.app.ui.player.mochy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import io.musiync.app.data.settings.PlayerCoverStyle
import kotlinx.coroutines.isActive

// one turn every eight seconds: a record seen calm, not a 33 rpm blur
private const val DegreesPerSecond = 45f

// the label's share of the disc on the label styles, and the spindle hole's
private const val LabelShare = 0.42f
private const val HoleShare = 0.035f

private val VinylBlack = Color(0xFF111113)

/** The disc's angle, turning while [spinning] and held where it stopped otherwise. */
@Composable
fun rememberDiscAngle(spinning: Boolean): () -> Float {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        var last = -1L
        while (isActive) {
            withFrameNanos { now ->
                if (last >= 0L) angle.floatValue = (angle.floatValue + (now - last) / 1e9f * DegreesPerSecond) % 360f
                last = now
            }
        }
    }
    return { angle.floatValue }
}

/**
 * The cover as one of Mochy's discs: the picture cut round and spinning,
 * with vinyl grooves, a still sheen and a spindle hole. The label styles
 * press the picture into the middle of a black record; the small ones sit the
 * disc back a little. [settle] is 1 with the player open and falls to 0 on the
 * way to the mini player, whose square cover the disc eases back into.
 */
fun Modifier.discCover(style: PlayerCoverStyle, angle: () -> Float, settle: () -> Float): Modifier {
    val label = style == PlayerCoverStyle.DISC_SMALL_LABEL || style == PlayerCoverStyle.DISC_BIG_LABEL ||
        style == PlayerCoverStyle.TURNTABLE
    val small = style == PlayerCoverStyle.DISC_SMALL_FULL || style == PlayerCoverStyle.DISC_SMALL_LABEL
    return graphicsLayer {
        val scale = if (small) 1f - 0.2f * settle().coerceIn(0f, 1f) else 1f
        scaleX = scale
        scaleY = scale
    }.drawWithContent {
        val s = settle().coerceIn(0f, 1f)
        if (s <= 0f) {
            drawContent()
            return@drawWithContent
        }
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        val round = Path().apply { addOval(Rect(c, r)) }
        rotate(angle() * s, c) {
            if (label) {
                drawCircle(VinylBlack, radius = r, center = c)
                val share = 1f - (1f - LabelShare) * s
                scale(share, share, c) {
                    clipPath(round) { this@drawWithContent.drawContent() }
                }
            } else {
                clipPath(round) { this@drawWithContent.drawContent() }
            }
        }
        // grooves: fine rings catching a little light, fading in as the disc settles
        var f = if (label) LabelShare + 0.04f else 0.30f
        while (f < 0.98f) {
            drawCircle(
                Color.White.copy(alpha = (if (label) 0.06f else 0.08f) * s),
                radius = r * f,
                center = c,
                style = Stroke(width = r * 0.004f),
            )
            f += 0.045f
        }
        // the sheen across a record's face, held still while the disc turns under it
        drawCircle(
            Brush.sweepGradient(
                0f to Color.Transparent,
                0.12f to Color.White.copy(alpha = 0.10f * s),
                0.25f to Color.Transparent,
                0.62f to Color.White.copy(alpha = 0.07f * s),
                0.75f to Color.Transparent,
                1f to Color.Transparent,
                center = c,
            ),
            radius = r,
            center = c,
        )
        drawCircle(Color.Black.copy(alpha = 0.85f * s), radius = r * HoleShare, center = c)
    }
}
