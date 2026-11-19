// Ported from Mochy Music (GPLv3): ui/screens/profile/UserProfilePage.kt and
// ui/component/OdometerText.kt.
//
// The profile page: the photo, the name in big type with the card number on its baseline, then
// listening totals, what you've been playing, your playlists and the artists you play most. It
// opens out of the ID card (see ProfileMorph.kt), so the photo, name and number stay hidden until
// the flying copies have landed on them.

package io.musiync.app.ui.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.musiync.app.R

internal val ProfileInset = 36.dp
internal val ProfilePhotoSize = 98.dp
internal val ProfilePhotoGrey = Color(0xFF4F4F4F)

// both match the ID card's name and number, so the copies flying between them are the same text
internal val ProfileNameStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 60.sp,
    lineHeight = 1.1.em,
    letterSpacing = (-0.05).em,
    color = Color.White,
)

internal val ProfileTagStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    letterSpacing = (-0.05).em,
    color = Color(0xFFB5B5B5),
)

internal fun profileTag(cardNumber: String) = "PROFILE USR#$cardNumber"

private val NameTagGap = 10.dp
private val PillGrey = Color(0xFF2E2E2E)
private val DividerGrey = Color(0xFF262626)
private val ListensCardGrey = Color(0xFF111111)
private val FigureGrey = Color(0xFF707070)
private val CoverSize = 120.dp

private val EmptyStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    color = Color.White.copy(alpha = 0.45f),
)

/** One "Total listens" card: how many different songs, and for how long, over [label]'s span. */
@Immutable
internal data class ListenTotal(val label: String, val songs: Int, val playTimeMs: Long) {
    companion object {
        /** Shown until the first count arrives, so the numbers roll up from zero instead of popping in. */
        val Placeholder = listOf(ListenTotal("ALL TIME", 0, 0L), ListenTotal("THIS MONTH", 0, 0L), ListenTotal("THIS WEEK", 0, 0L))
    }
}

/** One cover in a row on the profile page. */
@Immutable
internal data class ProfileCover(
    val key: String,
    val title: String,
    val subtitle: String?,
    val thumbnailUrl: String?,
    val onClick: () -> Unit,
)

@Composable
internal fun UserProfilePage(
    state: ProfileMorphState,
    username: String,
    photo: Any?,
    cardNumber: String,
    nameStyle: TextStyle,
    totals: List<ListenTotal>?,
    recent: List<ProfileCover>?,
    playlists: List<ProfileCover>?,
    artists: List<ProfileCover>?,
    onViewStats: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val name = idCardName(username)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(statusBarTop + 64.dp))
        Box(
            modifier = Modifier
                .padding(start = ProfileInset)
                .size(ProfilePhotoSize)
                .onPlaced { state.target.photo = it }
                .landedOnly(state)
                .clip(CircleShape)
                .background(ProfilePhotoGrey),
        ) {
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        NameLine(
            modifier = Modifier.padding(horizontal = ProfileInset),
            name = {
                Text(
                    text = name,
                    style = nameStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { state.target.nameLayout = it },
                    modifier = Modifier
                        .onPlaced { state.target.name = it }
                        .landedOnly(state),
                )
            },
            tag = {
                Text(
                    text = profileTag(cardNumber),
                    style = ProfileTagStyle,
                    maxLines = 1,
                    softWrap = false,
                    onTextLayout = { state.target.numberLayout = it },
                    modifier = Modifier
                        .onPlaced { state.target.number = it }
                        .landedOnly(state),
                )
            },
        )
        Spacer(Modifier.height(18.dp))
        // Mochy's "Edit profile" pill; the name and photo here are the Google account's, so it opens the stats instead
        Pill(
            text = stringResource(R.string.profile_view_stats),
            onClick = onViewStats,
            modifier = Modifier
                .padding(start = ProfileInset)
                .reveal(state, row = 0),
        )
        Spacer(Modifier.height(40.dp))
        Box(
            modifier = Modifier
                .reveal(state, row = 1)
                .padding(horizontal = 30.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(DividerGrey),
        )
        Spacer(Modifier.height(24.dp))
        ListensRow(state, totals, onViewStats)
        Spacer(Modifier.height(30.dp))
        ProfileSection(stringResource(R.string.profile_listening_to), state, row = 3, recent, stringResource(R.string.profile_nothing_played))
        Spacer(Modifier.height(24.dp))
        ProfileSection(stringResource(R.string.your_playlists), state, row = 4, playlists, "")
        Spacer(Modifier.height(24.dp))
        ProfileSection(stringResource(R.string.top_artists), state, row = 5, artists, stringResource(R.string.profile_nothing_played), circular = true)
        // room to scroll the last row clear of the nav bar
        Spacer(Modifier.height(180.dp))
    }
}

/** Hidden until the flying copy of this part has landed on it. */
private fun Modifier.landedOnly(state: ProfileMorphState): Modifier = graphicsLayer {
    alpha = if (state.isOpen) 1f else 0f
}

/** The name with the card number on its baseline beside it, or tucked under it when there isn't room. */
@Composable
private fun NameLine(
    name: @Composable () -> Unit,
    tag: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(name, tag), modifier = modifier) { (nameMeasurables, tagMeasurables), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val namePlaceable = nameMeasurables.first().measure(loose)
        val tagPlaceable = tagMeasurables.first().measure(loose)
        val gap = NameTagGap.roundToPx()
        val nameBaseline = namePlaceable[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: namePlaceable.height
        val tagBaseline = tagPlaceable[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: tagPlaceable.height

        if (namePlaceable.width + gap + tagPlaceable.width <= constraints.maxWidth) {
            val nameY = (tagBaseline - nameBaseline).coerceAtLeast(0)
            val tagY = nameY + nameBaseline - tagBaseline
            val height = maxOf(nameY + namePlaceable.height, tagY + tagPlaceable.height)
            layout(constraints.maxWidth, height) {
                namePlaceable.place(0, nameY)
                tagPlaceable.place(namePlaceable.width + gap, tagY)
            }
        } else {
            layout(constraints.maxWidth, namePlaceable.height + tagPlaceable.height) {
                namePlaceable.place(0, 0)
                tagPlaceable.place(0, namePlaceable.height)
            }
        }
    }
}

@Composable
private fun Pill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, letterSpacing = (-0.03).em, color = Color.White),
        modifier = modifier
            .clip(CircleShape)
            .background(PillGrey)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
    )
}

// ---- Total listens ----------------------------------------------------------------------------

@Composable
private fun ListensRow(state: ProfileMorphState, totals: List<ListenTotal>?, onOpenStats: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // the next card peeks in from the right, so it's clear the row scrolls
        val cardWidth = (maxWidth - ProfileInset - 66.dp).coerceIn(240.dp, 380.dp)
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = ProfileInset),
        ) {
            (totals ?: ListenTotal.Placeholder).forEachIndexed { index, total ->
                ListensCard(
                    total = total,
                    width = cardWidth,
                    onClick = onOpenStats,
                    modifier = Modifier.reveal(state, row = 2, order = index),
                )
            }
        }
    }
}

@Composable
private fun ListensCard(total: ListenTotal, width: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val minutes = total.playTimeMs / 60_000L
    val (timeValue, timeUnit) = if (minutes < 60) {
        minutes.toString() to stringResource(R.string.profile_unit_minutes)
    } else {
        (minutes / 60).toString() to stringResource(R.string.profile_unit_hours)
    }
    Column(
        modifier = modifier
            .width(width)
            .clip(RoundedCornerShape(18.dp))
            .background(ListensCardGrey)
            .clickable(onClick = onClick)
            .padding(start = 22.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
    ) {
        Row {
            Text(
                text = stringResource(R.string.profile_total_listens),
                style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = (-0.04).em, color = Color.White),
                modifier = Modifier.alignByBaseline(),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = total.label,
                style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = Color(0xFF8A8A8A)),
                modifier = Modifier.alignByBaseline(),
            )
        }
        Spacer(Modifier.height(4.dp))
        Row {
            ListensFigure(total.songs.toString(), stringResource(R.string.profile_unit_songs), Modifier.weight(1f))
            ListensFigure(timeValue, timeUnit, Modifier.weight(1f))
        }
    }
}

/** A big grey number with its unit. Long numbers step down a size so the unit keeps its room. */
@Composable
private fun ListensFigure(value: String, unit: String, modifier: Modifier = Modifier) {
    val k = when {
        value.length >= 5 -> 0.7f
        value.length == 4 -> 0.8f
        value.length == 3 -> 0.9f
        else -> 1f
    }
    Row(verticalAlignment = Alignment.Bottom, modifier = modifier) {
        OdometerNumber(value = value, fontSize = figureSp(46f * k), color = FigureGrey)
        Text(
            text = unit,
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = figureSp(19f * k), letterSpacing = (-0.6).sp, color = FigureGrey),
            maxLines = 1,
            modifier = Modifier.padding(start = 4.dp, bottom = (7 * k).dp),
        )
    }
}

/** Font size that stays [dp] tall whatever the system font scale, as Mochy's figures do. */
@Composable
internal fun figureSp(dp: Float): TextUnit = with(LocalDensity.current) { dp.dp.toSp() }

// ---- Rows of covers ---------------------------------------------------------------------------

@Composable
private fun ProfileSection(
    title: String,
    state: ProfileMorphState,
    row: Int,
    items: List<ProfileCover>?,
    emptyText: String,
    circular: Boolean = false,
) {
    Text(
        text = title,
        style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.04).em, color = Color.White),
        modifier = Modifier
            .reveal(state, row)
            .padding(start = ProfileInset, end = ProfileInset, bottom = 10.dp),
    )
    when {
        // not loaded yet: hold the row's height so nothing under it jumps when it arrives
        items == null -> Spacer(Modifier.height(CoverSize + 44.dp))
        items.isEmpty() -> Text(
            text = emptyText,
            style = EmptyStyle,
            modifier = Modifier
                .reveal(state, row, order = 1)
                .padding(horizontal = ProfileInset, vertical = 6.dp),
        )
        else -> LazyRow(
            contentPadding = PaddingValues(horizontal = ProfileInset),
            horizontalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                CoverCard(item, circular, Modifier.reveal(state, row, order = index))
            }
        }
    }
}

@Composable
private fun CoverCard(item: ProfileCover, circular: Boolean, modifier: Modifier = Modifier) {
    val shape = if (circular) CircleShape else RoundedCornerShape(12.dp)
    Column(modifier = modifier.width(CoverSize).clickable(onClick = item.onClick)) {
        AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(CoverSize)
                .clip(shape)
                .background(Color(0xFF1E1E1E)),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = (-0.03).em),
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (circular) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!item.subtitle.isNullOrEmpty()) {
            Text(
                text = item.subtitle,
                style = TextStyle(fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---- Odometer -----------------------------------------------------------------------------------

/** Mochy's rolling-digit counter: each digit is a reel that rolls to its new value. */
@Composable
internal fun OdometerNumber(
    value: String,
    fontSize: TextUnit,
    color: Color,
    fontWeight: FontWeight = FontWeight.Bold,
    letterSpacing: TextUnit = (-2).sp,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        value.forEach { char ->
            if (char.isDigit()) {
                OdometerDigit(char.digitToInt(), fontSize, fontWeight, color, letterSpacing)
            } else {
                Text(text = char.toString(), fontSize = fontSize, fontWeight = fontWeight, color = color, letterSpacing = letterSpacing)
            }
        }
    }
}

@Composable
private fun OdometerDigit(target: Int, fontSize: TextUnit, fontWeight: FontWeight, color: Color, letterSpacing: TextUnit) {
    val density = LocalDensity.current
    val heightDp = with(density) { fontSize.toDp() * 1.2f }
    val widthDp = with(density) { fontSize.toDp() * 0.62f }
    val heightPx = with(density) { heightDp.toPx() }
    val reel = remember { Animatable(0f) }
    LaunchedEffect(target) { reel.animateTo(target.toFloat(), tween(850, easing = FastOutSlowInEasing)) }

    Box(
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
            .clipToBounds()
            // fade the digits at the reel's edges
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(0f to Color.Transparent, 0.22f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val current = reel.value
        for (i in 0..9) {
            val fromCurrent = i - current
            if (fromCurrent in -1.2f..1.2f) {
                val alpha = (1f - kotlin.math.abs(fromCurrent)).coerceIn(0f, 1f)
                Text(
                    text = i.toString(),
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    color = color.copy(alpha = alpha),
                    letterSpacing = letterSpacing,
                    modifier = Modifier.offset(y = with(density) { (fromCurrent * heightPx).toDp() }),
                )
            }
        }
    }
}
