package io.musiync.app.ui.components

// Appearance > Background: a picture of the user's own behind every page, blurred and
// dimmed, fading into the page colour toward the bottom.

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

object AppBackground {
    private fun file(context: Context) = File(context.filesDir, "app_background.jpg")

    /** Keeps its own copy of the picked picture, so it survives the picker's permission running out. */
    suspend fun save(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@runCatching false
            // A phone screen's worth is plenty for something drawn blurred.
            val scale = (1440f / maxOf(source.width, source.height)).coerceAtMost(1f)
            val sized = Bitmap.createScaledBitmap(source, (source.width * scale).roundToInt().coerceAtLeast(1), (source.height * scale).roundToInt().coerceAtLeast(1), true)
            file(context).outputStream().use { sized.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        }.getOrDefault(false)
    }

    fun clear(context: Context) {
        file(context).delete()
    }

    /**
     * The picture, shrunk so that drawing it back at full size smears it: the
     * cheapest blur there is, and the same on every Android version. [blur]
     * 0..100 picks how small.
     */
    suspend fun load(context: Context, blur: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val f = file(context)
        if (!f.exists()) return@withContext null
        runCatching {
            val full = BitmapFactory.decodeFile(f.path) ?: return@runCatching null
            val width = (720 - blur.coerceIn(0, 100) * 6.9f).roundToInt().coerceAtLeast(24)
            val height = (full.height * width / full.width.toFloat()).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(full, width, height, true).asImageBitmap()
        }.getOrNull()
    }
}

/** Draws [image] across the top of the page, darkened by [dim] (0..100), fading into [floor]. */
fun Modifier.appBackground(image: ImageBitmap?, dim: Int, floor: Color): Modifier =
    if (image == null) this else drawBehind {
        // Crop to fill the width and the top two thirds of the page.
        val target = IntSize(size.width.roundToInt(), (size.height * 0.66f).roundToInt())
        val scale = maxOf(target.width / image.width.toFloat(), target.height / image.height.toFloat())
        val srcW = (target.width / scale).roundToInt().coerceIn(1, image.width)
        val srcH = (target.height / scale).roundToInt().coerceIn(1, image.height)
        drawImage(
            image,
            srcOffset = IntOffset((image.width - srcW) / 2, (image.height - srcH) / 2),
            srcSize = IntSize(srcW, srcH),
            dstSize = target,
            filterQuality = FilterQuality.Low,
        )
        drawRect(Color.Black.copy(alpha = dim.coerceIn(0, 100) / 100f * 0.9f), size = target.toSize())
        drawRect(
            Brush.verticalGradient(0.35f to Color.Transparent, 1f to floor, endY = target.height.toFloat()),
            size = target.toSize(),
        )
    }

private fun IntSize.toSize() = androidx.compose.ui.geometry.Size(width.toFloat(), height.toFloat())
