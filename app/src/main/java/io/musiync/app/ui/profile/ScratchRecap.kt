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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Mochy's pull-down from the ID card: the card turns over onto its back, a
 * silver strip hides the barcode, and scratching most of it off sets the
 * scanner going. A good read ([hasRecap]) opens the listening summary
 * through [onRecap]; with nothing listened to yet the read comes back INVALID.
 */
@Composable
internal fun ScratchRecapDialog(
    username: String,
    cardNumber: String,
    hasRecap: Boolean,
    time: () -> Float,
    onRecap: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val scratch = remember { ScratchState() }
    val turn = remember { Animatable(0f) }
    val scan = remember { Animatable(0f) }
    var verdict by remember { mutableStateOf<ScanVerdict?>(null) }
    var scratched by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val payload = remember(today) { recapBarcodePayload(today.year, today.monthValue) }
    val caption = remember(payload, cardNumber) { recapBarcodeCaption(payload, cardNumber) }

    LaunchedEffect(Unit) { turn.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow)) }

    fun onScratched() {
        if (scratched) return
        scratched = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            scratch.dissolve.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
            verdict = if (hasRecap) ScanVerdict.Valid else ScanVerdict.Invalid
            scan.animateTo(1f, tween(1700, easing = LinearEasing))
            delay(450)
            if (hasRecap) {
                onRecap()
                onDismiss()
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.86f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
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
                    text = when (verdict) {
                        ScanVerdict.Invalid -> "Nothing to read yet — listen to some music first"
                        ScanVerdict.Valid -> "Reading your month…"
                        null -> "Scratch the silver strip!"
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
