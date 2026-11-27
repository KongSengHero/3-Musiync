package io.musiync.app.ui.profile

// Musiync's own pull-down from the ID card: a Polaroid drops out, develops into
// the month's top artist, and turns over to the month's numbers written on its back.

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import io.musiync.app.R
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Paper = Color(0xFFF7F4EC)
private val Ink = Color(0xFF1F2A44)
private val Unexposed = Color(0xFF2A2621)
private val Handwriting = TextStyle(fontFamily = FontFamily.Cursive, color = Ink)

/** Seconds a Polaroid takes to come up here; real ones take minutes. */
private const val DEVELOP_MS = 3_400

@Composable
internal fun PolaroidRecapDialog(
    insights: ProfileInsights?,
    /** Shown when nothing has been played yet, so the photo still develops into something. */
    fallbackPhoto: Any?,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val drop = remember { Animatable(0f) }
    val develop = remember { Animatable(0f) }
    val flip = remember { Animatable(0f) }
    var flipped by remember { mutableStateOf(false) }
    val month = remember { YearMonth.now() }
    val artist = insights?.topArtist
    val photo = artist?.artworkUrl ?: fallbackPhoto

    LaunchedEffect(Unit) {
        drop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        develop.animateTo(1f, tween(DEVELOP_MS, easing = LinearOutSlowInEasing))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.86f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth(0.78f)
                        .aspectRatio(0.82f)
                        .graphicsLayer {
                            // Drops out of the card above, swinging, and settles a little crooked.
                            val d = drop.value
                            translationY = (1f - d) * -size.height * 0.9f
                            rotationZ = -3f + (1f - d) * -14f
                            alpha = (d * 4f).coerceIn(0f, 1f)
                            rotationY = flip.value * 180f
                            cameraDistance = 16f * density
                        }
                        .shadow(18.dp, RectangleShape)
                        .background(Paper)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (develop.value < 1f) {
                                // Impatient? A tap finishes it, the way shaking one never did.
                                scope.launch { develop.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
                                return@clickable
                            }
                            flipped = !flipped
                            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            scope.launch { flip.animateTo(if (flipped) 1f else 0f, tween(520, easing = FastOutSlowInEasing)) }
                        },
                ) {
                    if (flip.value <= 0.5f) {
                        PolaroidFront(photo, month, artist?.title, develop.value)
                    } else {
                        // Mirrored back so it reads the right way round once turned.
                        Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                            PolaroidBack(insights, month)
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
                Text(
                    text = when {
                        develop.value < 1f -> stringResource(R.string.polaroid_developing)
                        flipped -> stringResource(R.string.polaroid_tap_front)
                        else -> stringResource(R.string.polaroid_tap_back)
                    },
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Saturation and brightness climbing from nothing, with a warm cast that clears last. */
private fun developFilter(t: Float): ColorFilter {
    val saturation = ColorMatrix().apply { setToSaturation((t * 1.15f).coerceAtMost(1f)) }
    val warm = 1f - t
    val tint = ColorMatrix(
        floatArrayOf(
            1f, 0f, 0f, 0f, 38f * warm,
            0f, 1f, 0f, 0f, 22f * warm,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    saturation.timesAssign(tint)
    return ColorFilter.colorMatrix(saturation)
}

@Composable
private fun PolaroidFront(photo: Any?, month: YearMonth, artist: String?, develop: Float) {
    Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 14.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RectangleShape)
                .background(Unexposed),
        ) {
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = developFilter(develop),
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = (develop * 1.4f).coerceAtMost(1f) },
                )
            }
            // The chemistry's own murk, lifting off last.
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Unexposed, alpha = ((1f - develop) * 0.9f).coerceIn(0f, 1f))
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                monthLabel(month),
                style = Handwriting.copy(fontSize = 24.sp),
                maxLines = 1,
                modifier = Modifier.graphicsLayer { alpha = develop },
            )
            if (artist != null) {
                Text(
                    artist,
                    style = Handwriting.copy(fontSize = 15.sp, color = Ink.copy(alpha = 0.7f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer { alpha = develop },
                )
            }
        }
    }
}

@Composable
private fun PolaroidBack(insights: ProfileInsights?, month: YearMonth) {
    Column(
        Modifier.fillMaxSize().padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(monthLabel(month), style = Handwriting.copy(fontSize = 26.sp))
        if (insights == null || insights.monthMs <= 0L) {
            Text(stringResource(R.string.polaroid_nothing_yet), style = Handwriting.copy(fontSize = 18.sp))
            return@Column
        }
        val hours = insights.monthMs / 3_600_000L
        val minutes = (insights.monthMs / 60_000L) % 60
        BackLine(stringResource(R.string.polaroid_listened, "${hours}h ${minutes}m"))
        insights.topArtist?.let { BackLine(stringResource(R.string.polaroid_top_artist, it.title)) }
        insights.topSongs.firstOrNull()?.let { BackLine(stringResource(R.string.polaroid_top_song, it.song.title)) }
        BackLine(stringResource(R.string.polaroid_songs, insights.monthSongs))
        if (insights.streak > 0) BackLine(stringResource(R.string.polaroid_streak, insights.streak))
        Spacer(Modifier.weight(1f))
        Text(
            "— Musiync",
            style = Handwriting.copy(fontSize = 16.sp, color = Ink.copy(alpha = 0.6f)),
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BackLine(text: String) {
    Box(Modifier.fillMaxWidth()) {
        Text(text, style = Handwriting.copy(fontSize = 18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    // ruled line under each note, as on the back of a print
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.12f)))
}

private fun monthLabel(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("MMMM ''yy", Locale.getDefault()))
