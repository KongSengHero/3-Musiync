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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.mutableIntStateOf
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

/** One print in the deck: a photo, or a big figure developing in its place, and the caption written under it. */
private data class PolaroidPage(val photo: Any?, val figure: String?, val caption: String, val line: String?)

private fun hourLabel(hour: Int): String = when {
    hour == 0 -> "12 AM"
    hour < 12 -> "$hour AM"
    hour == 12 -> "12 PM"
    else -> "${hour - 12} PM"
}

/** The month's prints, in the order they are dealt. Nothing played yet: just the cover. */
private fun deckOf(insights: ProfileInsights?, fallbackPhoto: Any?, month: YearMonth): List<PolaroidPage> {
    val cover = PolaroidPage(insights?.topArtist?.artworkUrl ?: fallbackPhoto, null, monthLabel(month), "Your month on Musiync")
    if (insights == null || insights.monthMs <= 0L) return listOf(cover)
    return buildList {
        add(cover)
        insights.topArtist?.let { add(PolaroidPage(it.artworkUrl, null, "On repeat", "${it.title} \u00b7 ${it.plays} plays")) }
        insights.topSongs.firstOrNull()?.let { add(PolaroidPage(it.song.thumbnailUrl, null, "Song of the month", it.song.title)) }
        val minutes = insights.monthMs / 60_000L
        val change = changePercent(insights.monthMs, insights.lastMonthMs)
        add(
            PolaroidPage(
                null,
                if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${minutes % 60}m",
                "Time listening",
                change?.let { if (it >= 0) "$it% more than last month" else "${-it}% less than last month" },
            ),
        )
        insights.peakHour?.let { add(PolaroidPage(null, hourLabel(it), "Your hour", "When you listen most")) }
        if (insights.streak > 0) add(PolaroidPage(null, "${insights.streak}", "Days in a row", "Your listening streak"))
    }
}

@Composable
internal fun PolaroidRecapDialog(
    insights: ProfileInsights?,
    /** Shown when nothing has been played yet, so the photo still develops into something. */
    fallbackPhoto: Any?,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val month = remember { YearMonth.now() }
    val deck = remember(insights) { deckOf(insights, fallbackPhoto, month) }
    var index by remember { mutableIntStateOf(0) }
    val drop = remember { Animatable(0f) }
    val develop = remember { Animatable(0f) }
    val toss = remember { Animatable(0f) }
    val flip = remember { Animatable(0f) }
    var flipped by remember { mutableStateOf(false) }
    val last = index == deck.lastIndex

    // Each print drops in and develops; the first falls out of the card above.
    LaunchedEffect(index) {
        develop.snapTo(0f)
        if (index == 0) drop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        develop.animateTo(1f, tween(if (index == 0) DEVELOP_MS else DEVELOP_MS / 2, easing = LinearOutSlowInEasing))
    }

    fun next() {
        if (develop.value < 1f) {
            // Impatient? A tap finishes it, the way shaking one never did.
            scope.launch { develop.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
            return
        }
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        if (last) {
            flipped = !flipped
            scope.launch { flip.animateTo(if (flipped) 1f else 0f, tween(520, easing = FastOutSlowInEasing)) }
            return
        }
        scope.launch {
            // Tossed onto the pile to the side, and the one under it comes up.
            toss.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            index++
            toss.snapTo(0f)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Which print of how many, as the little dashes along the top.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 26.dp)) {
                    deck.indices.forEach { i ->
                        Box(
                            Modifier.width(if (i == index) 22.dp else 10.dp).height(3.dp)
                                .background(Color.White.copy(alpha = if (i <= index) 0.9f else 0.25f)),
                        )
                    }
                }
                Box(
                    Modifier.widthIn(max = 320.dp).fillMaxWidth(0.78f).aspectRatio(0.82f),
                ) {
                    // The rest of the deck waiting underneath, a little askew.
                    for (behind in minOf(deck.lastIndex, index + 2) downTo index + 1) {
                        val depth = behind - index
                        Box(
                            Modifier.fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = if (depth % 2 == 1) 4f else -6f
                                    translationY = depth * 6.dp.toPx()
                                    alpha = drop.value
                                }
                                .shadow(10.dp, RectangleShape)
                                .background(Paper),
                        )
                    }
                    val page = deck[index]
                    Box(
                        Modifier.fillMaxSize()
                            .graphicsLayer {
                                val d = drop.value
                                val t = toss.value
                                translationY = (1f - d) * -size.height * 0.9f + t * size.height * 0.15f
                                translationX = t * size.width * 1.2f
                                rotationZ = -3f + (1f - d) * -14f + t * 24f
                                alpha = (d * 4f).coerceIn(0f, 1f) * (1f - t * 0.6f)
                                rotationY = flip.value * 180f
                                cameraDistance = 16f * density
                            }
                            .shadow(18.dp, RectangleShape)
                            .background(Paper)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { next() },
                    ) {
                        if (flip.value <= 0.5f) {
                            PolaroidFront(page, develop.value)
                        } else {
                            // Mirrored back so it reads the right way round once turned.
                            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                                PolaroidBack(insights, month)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
                Text(
                    text = when {
                        develop.value < 1f -> stringResource(R.string.polaroid_developing)
                        !last -> "Tap for the next one"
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
private fun PolaroidFront(page: PolaroidPage, develop: Float) {
    Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 14.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RectangleShape)
                .background(Unexposed),
            contentAlignment = Alignment.Center,
        ) {
            if (page.figure != null) {
                // A number develops the way a photo would: out of the murk, warm first.
                Text(
                    page.figure,
                    color = Paper,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = develop
                        scaleX = 0.9f + develop * 0.1f
                        scaleY = 0.9f + develop * 0.1f
                    },
                )
            } else if (page.photo != null) {
                AsyncImage(
                    model = page.photo,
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
                page.caption,
                style = Handwriting.copy(fontSize = 24.sp),
                maxLines = 1,
                modifier = Modifier.graphicsLayer { alpha = develop },
            )
            page.line?.let {
                Text(
                    it,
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
