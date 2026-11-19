// Ported from Mochy Music (GPLv3): ui/player/flagship/AmbientColors.kt
package io.musiync.app.ui.player.mochy

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import io.musiync.app.ui.graphics.ColorUtils
import io.musiync.app.ui.graphics.argbPixels
import io.musiync.app.ui.graphics.forPixelAccess
import io.musiync.app.ui.graphics.toImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

// how long the colours take to drift to a new set
private const val FadeMs = 1_400

// a new set that is barely different is let go, so small changes never flicker
private const val MinChange = 0.035f

// how often a fade hands out new colours: soft colours stepping 30 times a second look as smooth as 120
private const val PublishMs = 33L

// the picture is read this small: plenty for four soft colours
private const val PicturePx = 32

internal const val ToneSeamLeft = 0
internal const val ToneSeamRight = 1
internal const val ToneDeep = 2
internal const val ToneAccent = 3

// not a colour you see: a grey whose level says how much of the picture under the text is near white
internal const val ToneGlare = 4
private const val ToneCount = 5

private const val GlareLuma = 194
private const val GlareFrom = 0.35f
private const val GlareTo = 0.75f

private val Start = Color(0xFF2B2A2D)

/** The four colours the flagship's backdrop drifts between, plus how glaring the picture is under the text. */
@Stable
class AmbientColors internal constructor(private val scope: CoroutineScope) {
    private var shownTones by mutableStateOf(List(ToneCount) { if (it == ToneGlare) Color.Black else Start })
    private var target: List<Color>? = null
    private var fade: Job? = null

    fun tone(index: Int): Color = shownTones[index]

    /** 0 on dark and mid covers, up to 1 when the picture under the title is mostly white; read while drawing. */
    fun glare(): Float = shownTones[ToneGlare].red

    /** Where the cover meets what is under it, both halves mixed. */
    fun seam(): Color {
        val a = shownTones[ToneSeamLeft]
        val b = shownTones[ToneSeamRight]
        return Color((a.red + b.red) / 2f, (a.green + b.green) / 2f, (a.blue + b.blue) / 2f)
    }

    fun picture(next: List<Color>) {
        if (next.size < ToneCount) return
        val last = target
        if (last != null && last.indices.all { distance(last[it], next[it]) < MinChange }) return
        target = next
        val from = shownTones
        fade?.cancel()
        fade = scope.launch {
            val start = withFrameMillis { it }
            var handedOut = start
            while (true) {
                val now = withFrameMillis { it }
                val t = ((now - start).toFloat() / FadeMs).coerceIn(0f, 1f)
                if (t >= 1f) break
                if (now - handedOut >= PublishMs) {
                    handedOut = now
                    val k = FastOutSlowInEasing.transform(t)
                    shownTones = List(ToneCount) { lerp(from[it], next[it], k) }
                }
            }
            shownTones = next
        }
    }

    private fun distance(a: Color, b: Color): Float =
        maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
}

@Composable
fun rememberAmbientColors(): AmbientColors {
    val scope = rememberCoroutineScope()
    return remember(scope) { AmbientColors(scope) }
}

/** The colours of [url]'s picture, worked out off the main thread and drifted to on every change. */
@Composable
fun rememberAmbientColors(url: String?): AmbientColors {
    val colors = rememberAmbientColors()
    FollowPicture(colors, url)
    return colors
}

/** Feeds [colors] the picture's colours whenever the song's picture changes, read off the main thread. */
@Composable
fun FollowPicture(colors: AmbientColors, url: String?) {
    val context = LocalPlatformContext.current
    LaunchedEffect(colors, url) {
        val key = url ?: return@LaunchedEffect
        synchronized(pictureCache) { pictureCache[key] }?.let {
            colors.picture(it)
            return@LaunchedEffect
        }
        val request = ImageRequest.Builder(context)
            .data(key)
            .size(PicturePx)
            .forPixelAccess()
            .build()
        val result = SingletonImageLoader.get(context).execute(request)
        val bitmap = (result as? SuccessResult)?.image?.toImageBitmap() ?: return@LaunchedEffect
        val tones = withContext(Dispatchers.Default) {
            if (bitmap.width <= 0 || bitmap.height <= 0) null
            else ambientTones(bitmap.argbPixels(), bitmap.width, bitmap.height)
        } ?: return@LaunchedEffect
        synchronized(pictureCache) {
            pictureCache[key] = tones
            if (pictureCache.size > 48) pictureCache.remove(pictureCache.keys.first())
        }
        colors.picture(tones)
    }
}

private val pictureCache = LinkedHashMap<String, List<Color>>()

/** Four tones and the glare from a frame's pixels. */
internal fun ambientTones(pixels: IntArray, width: Int, height: Int): List<Color> {
    val midX = width / 2
    val seamTop = (height * 0.6f).toInt()
    val accentBottom = (height * 0.4f).toInt()
    val step = if (width * height > 4_000) 3 else 1

    fun average(x0: Int, x1: Int, y0: Int, y1: Int): Color {
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        var y = y0
        while (y < y1) {
            val row = y * width
            var x = x0
            while (x < x1) {
                val c = pixels[row + x]
                r += (c shr 16) and 0xFF
                g += (c shr 8) and 0xFF
                b += c and 0xFF
                n++
                x += step
            }
            y += step
        }
        if (n == 0) return Color.Black
        return Color(red = (r / n).toInt(), green = (g / n).toInt(), blue = (b / n).toInt())
    }

    // the share of near-white pixels, not the average, so white snow beside a black coat still counts as glaring
    fun glare(y0: Int, y1: Int): Color {
        var bright = 0
        var n = 0
        var y = y0
        while (y < y1) {
            val row = y * width
            var x = 0
            while (x < width) {
                val c = pixels[row + x]
                val luma = (54 * ((c shr 16) and 0xFF) + 183 * ((c shr 8) and 0xFF) + 19 * (c and 0xFF)) shr 8
                if (luma >= GlareLuma) bright++
                n++
                x += step
            }
            y += step
        }
        if (n == 0) return Color.Black
        val level = ((bright.toFloat() / n - GlareFrom) / (GlareTo - GlareFrom)).coerceIn(0f, 1f)
        return Color(level, level, level)
    }

    return listOf(
        tone(average(0, midX, seamTop, height), minLight = 0.14f, maxLight = 0.44f, saturation = 1.05f),
        tone(average(midX, width, seamTop, height), minLight = 0.14f, maxLight = 0.44f, saturation = 1.05f),
        tone(average(0, width, 0, height), minLight = 0.08f, maxLight = 0.26f, saturation = 0.9f),
        tone(average(0, width, 0, accentBottom), minLight = 0.16f, maxLight = 0.42f, saturation = 1.25f),
        glare(seamTop, height),
    )
}

// calmer and darker than the picture, so it stays rich without ever fighting the white text over it
private fun tone(color: Color, minLight: Float, maxLight: Float, saturation: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = (hsl[1] * saturation).coerceAtMost(0.62f)
    hsl[2] = hsl[2].coerceIn(minLight, maxLight)
    return Color(ColorUtils.HSLToColor(hsl))
}
