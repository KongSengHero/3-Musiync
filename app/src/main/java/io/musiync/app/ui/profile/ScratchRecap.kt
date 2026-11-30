package io.musiync.app.ui.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.musiync.app.ui.recap.RecapAnchors
import io.musiync.app.ui.recap.RecapAvailability
import io.musiync.app.ui.recap.RecapRepository
import io.musiync.app.ui.recap.RecapStoryData
import io.musiync.app.ui.recap.RecapStoryHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Mochy's pull-down from the ID card: the card turns over onto its back, a
 * silver strip hides the barcode, and scratching most of it off hands over to
 * Mochy's monthly recap story ([RecapStoryHost]), which picks the card up
 * exactly where it lies and scans it. With nothing listened to yet the scan
 * here comes back INVALID instead.
 */
@Composable
internal fun ScratchRecapDialog(
    username: String,
    photo: Any?,
    cardNumber: String,
    joinedText: String,
    time: () -> Float,
    /** Where the Library's own card is on screen, for the story to shrink back into. */
    headerCard: () -> Rect,
    /** The bottom of the Library's card header on screen. */
    headerBottom: () -> Float,
    mainPlayer: () -> androidx.media3.common.Player?,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val localDensity = LocalDensity.current
    val statusTop = WindowInsets.statusBars.getTop(localDensity).toFloat()
    val scratch = remember { ScratchState() }
    val turn = remember { Animatable(0f) }
    val scan = remember { Animatable(0f) }
    var verdict by remember { mutableStateOf<ScanVerdict?>(null) }
    var scratched by remember { mutableStateOf(false) }
    var cardOnScreen by remember { mutableStateOf(Rect.Zero) }
    var story by remember { mutableStateOf<Pair<RecapStoryData, RecapAnchors>?>(null) }
    var covered by remember { mutableStateOf(false) }
    // Read while the strip is being scratched, so the story is ready the moment it's off.
    // Forced: whatever has been played opens a recap (this month, else last month, else the year).
    val availability by produceState<RecapAvailability?>(null) {
        value = RecapRepository.recapFor(LocalDate.now(), force = true)
    }
    val allTimeMs by produceState(0L) { value = RecapRepository.allTimeMs() }
    val today = remember { LocalDate.now() }
    val payload = remember(today) { recapBarcodePayload(today.year, today.monthValue) }
    val caption = remember(payload, cardNumber) { recapBarcodeCaption(payload, cardNumber) }
    var notYet by remember { mutableStateOf<String?>(null) }
    // The barcode the story scans (caption to payload): the recap's own month, which can differ from today's.
    var storyCaption by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(Unit) { turn.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow)) }

    fun onScratched() {
        if (scratched) return
        scratched = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            scratch.dissolve.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
            when (val r = availability ?: snapshotFlow { availability }.filterNotNull().first()) {
                is RecapAvailability.Ready -> {
                    val range = r.stats.range
                    val storyPayload = recapBarcodePayload(range.year, range.month)
                    story = RecapStoryData(
                        stats = r.stats,
                        monthProgress = r.monthProgressPercent,
                        username = username,
                        photo = photo,
                        cardNumber = cardNumber,
                        joinedText = joinedText,
                        joinedDate = RecapRepository.firstPlayDate() ?: today,
                        allTimeMs = allTimeMs,
                    ) to RecapAnchors(
                        expandedCard = cardOnScreen,
                        headerCard = headerCard(),
                        headerHeight = headerBottom(),
                        topInset = statusTop,
                    )
                    storyCaption = recapBarcodeCaption(storyPayload, cardNumber) to storyPayload
                }
                is RecapAvailability.NotYet -> {
                    verdict = ScanVerdict.Invalid
                    notYet = r.comeBack
                    scan.animateTo(1f, tween(1700, easing = LinearEasing))
                    delay(300)
                }
            }
        }
    }

    if (!covered) {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.86f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        if (story == null) onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.padding(horizontal = 24.dp).widthIn(max = 420.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    IdCardBack(
                        username = idCardName(username),
                        payload = payload,
                        caption = caption,
                        scratch = scratch.takeIf { scratch.dissolve.value < 1f },
                        time = time,
                        scan = { scan.value },
                        verdict = { verdict },
                        onScratchProgress = { if (it >= 0.55f) onScratched() },
                        modifier = Modifier
                            // Taps on the card are scratches, not a dismiss.
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                            .onGloballyPositioned {
                                val p = it.positionOnScreen()
                                cardOnScreen = Rect(p, Size(it.size.width.toFloat(), it.size.height.toFloat()))
                            }
                            .graphicsLayer {
                                // Turns over from edge-on, as the card's other face goes away.
                                val t = turn.value
                                rotationY = (1f - t) * -90f
                                scaleX = 0.88f + 0.12f * t
                                scaleY = 0.88f + 0.12f * t
                                alpha = (t * 3f).coerceIn(0f, 1f)
                                cameraDistance = 14f * density
                            },
                    )
                    Text(
                        text = when {
                            verdict == ScanVerdict.Invalid -> "No recap yet. Come back ${notYet.orEmpty()}"
                            scratched -> ""
                            else -> "Scratch the silver strip!"
                        },
                        color = if (verdict == ScanVerdict.Invalid) ScanRed else Color.White.copy(alpha = 0.8f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    story?.let { (data, anchors) ->
        val (storyCaptionText, storyPayload) = storyCaption ?: (caption to payload)
        RecapStoryHost(
            data = data,
            anchors = anchors,
            payload = storyPayload,
            caption = storyCaptionText,
            // The story now hides everything: the scratch card can go.
            onCovered = { covered = true },
            onReturned = {},
            onClosed = onDismiss,
            mainPlayer = mainPlayer(),
        )
    }
}
