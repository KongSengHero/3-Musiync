// The top of the Library tab: Mochy Music's ID card on its dotted grey header, leaning with the
// finger and the phone, the total listening time under it, and the profile page that opens out of
// the card. Ported from Mochy's ui/screens/settings/ProfileScreen.kt (GPLv3), wired to our own
// data: the signed-in Google account for the name and photo, ListeningStats for the numbers, and
// YouTube Music's play history for "Listening to".

package io.musiync.app.ui.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.musiync.app.R
import io.musiync.app.data.YtMusicRepository
import io.musiync.app.data.model.Account
import io.musiync.app.data.model.ShelfItem
import io.musiync.app.data.model.Song
import io.musiync.app.data.model.UiState
import io.musiync.app.data.stats.ListeningStats
import io.musiync.app.data.stats.RankedEntry
import io.musiync.app.data.stats.ReplayPeriod
import io.musiync.app.ui.MainViewModel
import io.musiync.app.ui.components.PAGE_GUTTER
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val HeaderGrey = Color(0xFF1C1C1C)
private val HeaderDots = Color(0xFF262626)
private val PageCard = Color(0xFF0F0F0F)

/** The card's morph and the numbers the card and the profile page show, shared by both. */
@Stable
internal class LibraryProfile(val morph: ProfileMorphState) {
    var totals by mutableStateOf<List<ListenTotal>?>(null)
    var topArtists by mutableStateOf<List<RankedEntry>?>(null)
    var weekSongs by mutableStateOf<List<Song>>(emptyList())
    var firstMonth by mutableStateOf<YearMonth?>(null)

    /** One read of the listening files per visit to Library: the three spans the profile page shows. */
    suspend fun load() {
        val all = ListeningStats.summary(ReplayPeriod.ALL_TIME)
        val month = ListeningStats.summary(ReplayPeriod.THIS_MONTH)
        val week = ListeningStats.summary(ReplayPeriod.THIS_WEEK)
        totals = listOf(
            ListenTotal("ALL TIME", all.distinctSongs, all.totalMs),
            ListenTotal("THIS MONTH", month.distinctSongs, month.totalMs),
            ListenTotal("THIS WEEK", week.distinctSongs, week.totalMs),
        )
        topArtists = all.artists.take(12)
        weekSongs = week.songs.take(20).map { it.song }
        firstMonth = withContext(Dispatchers.IO) { ListeningStats.months().firstOrNull() }
    }
}

@Composable
internal fun rememberLibraryProfile(): LibraryProfile {
    val scope = rememberCoroutineScope()
    return remember { LibraryProfile(ProfileMorphState(scope)) }
}

/** Goes on the Library page's root: it zooms away around the card while the profile page opens. */
internal fun Modifier.libraryProfilePage(profile: LibraryProfile): Modifier = zoomsAwayFor(profile.morph)

/** A stable 11-digit "card number" for the account, since we have no onboarding to deal one out. */
private fun cardNumberOf(account: Account?): String =
    account?.email?.takeIf { it.isNotBlank() }
        ?.let { (10_000_000_000L + abs(it.lowercase().hashCode().toLong() * 7_919L) % 89_999_999_999L).toString() }
        ?: "00000000000"

@Composable
private fun joinedText(profile: LibraryProfile): String {
    val month = profile.firstMonth ?: YearMonth.now()
    return stringResource(R.string.profile_joined, month.format(DateTimeFormatter.ofPattern("MMMM yyyy")))
}

/** The Library's head: the ID card on Mochy's dotted grey header, and the listening time under it. */
@Composable
internal fun LibraryProfileHeader(
    profile: LibraryProfile,
    account: Account?,
    /** The app's player, paused while the recap plays its own snippets. */
    mainPlayer: () -> androidx.media3.common.Player?,
    onViewStats: () -> Unit,
) {
    val morph = profile.morph
    var scratching by remember { mutableStateOf(false) }
    // Where the header sits on screen, for the recap story to shrink back into.
    val headerSlot = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(profile) { profile.load() }

    // the finger's tilt, eased so the card feels weighty rather than glued on
    var tiltTarget by remember { mutableStateOf(Offset.Zero) }
    val tiltX = remember { Animatable(0f) }
    val tiltY = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        snapshotFlow { tiltTarget }.collect { t ->
            val spec = if (t == Offset.Zero) {
                spring<Float>(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)
            } else {
                spring(stiffness = Spring.StiffnessMediumLow)
            }
            launch { tiltX.animateTo(t.y, spec) }
            launch { tiltY.animateTo(t.x, spec) }
        }
    }
    val deviceTilt = rememberDeviceTilt()
    // seconds of drift, read only while drawing; held while the profile page covers the card
    var sway by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            if (morph.holdsPage) {
                snapshotFlow { morph.holdsPage }.first { !it }
                last = 0L
            }
            withInfiniteAnimationFrameNanos { now ->
                if (last != 0L) sway += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }
    val cardPress = remember { MutableInteractionSource() }
    val cardPressed by cardPress.collectIsPressedAsState()

    Column(modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 6.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(HeaderGrey)
                .profileDots(color = { HeaderDots })
                .onPlaced { headerSlot[0] = it }
                .padding(horizontal = 18.dp, vertical = 26.dp),
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .aspectRatio(IdCardAspect)
                    .onPlaced { morph.cardSlot = it }
                    .pointerInputTilt(
                        onTilt = { tiltTarget = it },
                        // Pulled down, as in Mochy: the card turns over onto its scratch-off back.
                        onPullDown = {
                            if (!morph.holdsPage && !scratching) {
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                                scratching = true
                            }
                        },
                    )
                    .graphicsLayer {
                        // under the profile page the card holds still, and eases back into leaning as it closes
                        val follow = morph.cardFollow.value
                        var leanX = morph.heldTiltX
                        var leanY = morph.heldTiltY
                        if (follow > 0f) {
                            val liveY = tiltY.value + deviceTilt.rotationY + sin(sway * 0.9f) * 3f
                            val liveX = tiltX.value + deviceTilt.rotationX + cos(sway * 0.7f) * 2f
                            leanX = lerpF(leanX, liveX, follow)
                            leanY = lerpF(leanY, liveY, follow)
                        }
                        rotationX = leanX
                        rotationY = leanY
                        // the profile page's flying copies lean the same way when they take off or land
                        morph.cardTiltX = leanX
                        morph.cardTiltY = leanY
                        cameraDistance = 14f * density
                    }
                    .clickable(interactionSource = cardPress, indication = null) {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        morph.open()
                    },
            ) {
                ProfileIdCard(
                    username = account?.name.orEmpty(),
                    photo = account?.thumbnailUrl,
                    cardNumber = cardNumberOf(account),
                    joinedText = joinedText(profile),
                    anchors = morph.card,
                    partsAlpha = { if (morph.coversCard) 0f else 1f },
                    marqueeRunning = { !morph.holdsPage },
                    pressed = { cardPressed },
                )
            }
        }
        if (scratching) {
            ScratchRecapDialog(
                username = account?.name.orEmpty(),
                photo = account?.thumbnailUrl,
                cardNumber = cardNumberOf(account),
                joinedText = joinedText(profile),
                time = { sway },
                headerCard = {
                    morph.cardSlot?.takeIf { it.isAttached }?.let { c ->
                        androidx.compose.ui.geometry.Rect(
                            c.positionOnScreen(),
                            androidx.compose.ui.geometry.Size(c.size.width.toFloat(), c.size.height.toFloat()),
                        )
                    } ?: androidx.compose.ui.geometry.Rect.Zero
                },
                headerBottom = {
                    headerSlot[0]?.takeIf { it.isAttached }?.let { it.positionOnScreen().y + it.size.height } ?: 0f
                },
                mainPlayer = mainPlayer,
                onDismiss = { scratching = false },
            )
        }
        Spacer(Modifier.height(12.dp))
        ListeningTimeCard(profile.totals?.firstOrNull()?.playTimeMs ?: 0L, onViewStats)
    }
}

/**
 * Tilt follows the finger; nothing is consumed, so the list still scrolls.
 * Positions are the card's own, so while the list scrolls under the finger
 * they barely move: only a pull at the top of the list, with the card held
 * still, adds up to [onPullDown].
 */
private fun Modifier.pointerInputTilt(onTilt: (Offset) -> Unit, onPullDown: () -> Unit): Modifier =
    this.then(
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var acc = Offset.Zero
                var pulled = false
                val pullPx = 64.dp.toPx()
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    acc += change.positionChange()
                    onTilt(Offset((acc.x * 0.09f).coerceIn(-26f, 26f), (-acc.y * 0.07f).coerceIn(-18f, 18f)))
                    if (!pulled && acc.y > pullPx && acc.y > abs(acc.x) * 1.5f) {
                        pulled = true
                        onPullDown()
                    }
                }
                onTilt(Offset.Zero)
            }
        },
    )

@Composable
private fun ListeningTimeCard(totalMs: Long, onViewStats: () -> Unit) {
    val totalMinutes = (totalMs / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PageCard)
            .clickable(onClick = onViewStats)
            .padding(20.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // long hour counts shrink the figures a step so the label keeps its room
            val k = ((maxWidth.value + 40f) / 320f).coerceIn(0.72f, 1.2f) *
                if (hours >= 1000) 0.8f else if (hours >= 100) 0.9f else 1f
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeValue(hours.toString(), "h", k)
                Box(
                    modifier = Modifier
                        .padding(horizontal = (14 * k).dp)
                        .width(1.dp)
                        .height((34 * k).dp)
                        .background(Color.White.copy(alpha = 0.4f)),
                )
                TimeValue((totalMinutes % 60).toString(), "m", k)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.profile_total_listening_time),
                    style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 18.sp, color = Color(0xFF8A8A8A), textAlign = TextAlign.End),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF474747)))
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.profile_view_stats),
            style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF8A8A8A)),
        )
    }
}

@Composable
private fun TimeValue(value: String, unit: String, k: Float) {
    Row(verticalAlignment = Alignment.Bottom) {
        OdometerNumber(value = value, fontSize = figureSp(44f * k), color = Color.White)
        Text(
            unit,
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = figureSp(18f * k), color = Color.White),
            modifier = Modifier.padding(start = 1.dp, bottom = (6 * k).dp),
        )
    }
}

/**
 * The profile page over the whole app, while it's open. Mount at the app's root, after the
 * tab content, so it covers the bars too.
 */
@Composable
internal fun LibraryProfileOverlay(
    profile: LibraryProfile,
    viewModel: MainViewModel,
    onPlaySong: (Song) -> Unit,
    onOpenArtist: (String?, String) -> Unit,
    onOpenItem: (ShelfItem) -> Unit,
    onViewStats: () -> Unit,
) {
    val morph = profile.morph
    val account by viewModel.account.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    // leaving for another page: drop the overlay at once, it would otherwise sit on top of it
    fun leave(go: () -> Unit) {
        morph.dismiss()
        go()
    }

    val cardNumber = cardNumberOf(account)

    ProfileMorphHost(
        state = morph,
        username = account?.name.orEmpty(),
        photo = account?.thumbnailUrl,
        cardNumber = cardNumber,
    ) { nameStyle ->
        // YouTube Music's own play history, newest first; this device's week while that isn't in
        val recentSongs = (history as? UiState.Success)?.data?.take(20)?.takeIf { it.isNotEmpty() } ?: profile.weekSongs
        val recent = recentSongs.map { song ->
            ProfileCover("s:${song.videoId}", song.title, song.artist, song.thumbnailUrl) { onPlaySong(song) }
        }
        val playlists = (library as? UiState.Success)?.data?.shelves
            ?.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }?.items
            ?.map { item -> ProfileCover("p:${item.browseId ?: item.title}", item.title, item.subtitle, item.thumbnailUrl) { leave { onOpenItem(item) } } }
            ?: emptyList()
        val artists = profile.topArtists?.map { artist ->
            ProfileCover("a:${artist.browseId ?: artist.title}", artist.title, null, artist.artworkUrl) {
                leave { onOpenArtist(artist.browseId, artist.title) }
            }
        }
        UserProfilePage(
            state = morph,
            username = account?.name.orEmpty(),
            photo = account?.thumbnailUrl,
            cardNumber = cardNumber,
            nameStyle = nameStyle,
            totals = profile.totals,
            recent = recent,
            playlists = playlists,
            artists = artists,
            onViewStats = { leave(onViewStats) },
        )
    }
}
