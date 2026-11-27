// Ported from Mochy Music (GPLv3): ui/screens/setup/onboarding/ProfileIdCard.kt and
// ui/component/DeviceTilt.kt. The dark ID card from the Mochy page, the side strip's sliding
// text, and the phone-tilt reader the card leans with.

package io.musiync.app.ui.profile

import io.musiync.app.ui.theme.AppCornerShape
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.first

/** Width to height of the card, from Mochy's mock (332 x 176). */
internal const val IdCardAspect = 1.89f

/** The name the card shows, shared with the profile page so the two always say the same thing. */
internal fun idCardName(username: String): String = username.trim().ifEmpty { "Listener" }

/** Where the card's photo, name and number are, read only while drawing so the profile page can fly copies. */
internal class IdCardAnchors {
    var root: LayoutCoordinates? = null
    var photo: LayoutCoordinates? = null
    var name: LayoutCoordinates? = null
    var number: LayoutCoordinates? = null
    var nameLayout: TextLayoutResult? = null
    var numberLayout: TextLayoutResult? = null

    val isReady: Boolean
        get() = listOf(root, photo, name, number).all { it?.isAttached == true } && nameLayout != null && numberLayout != null
}

@Composable
internal fun ProfileIdCard(
    username: String,
    photo: Any?,
    cardNumber: String,
    joinedText: String,
    modifier: Modifier = Modifier,
    anchors: IdCardAnchors? = null,
    /** Alpha for just the photo, name and number: the morph hides them while their copies fly. */
    partsAlpha: () -> Float = { 1f },
    /** False holds the side strip's text still while something covers the card. */
    marqueeRunning: () -> Boolean = { true },
    /** True while a finger is down on the card: the whole card lights up a little. */
    pressed: () -> Boolean = { false },
) {
    val name = idCardName(username)
    val mutedText = Color(0xFFB5B5B5)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(IdCardAspect)
            .then(if (anchors != null) Modifier.onPlaced { anchors.root = it } else Modifier)
            .clip(AppCornerShape(22.dp))
            .background(Color(0xFF2F2F2F))
            .drawWithContent {
                drawContent()
                if (pressed()) drawRect(Color.White.copy(alpha = 0.14f))
            },
    ) {
        // everything scales with the card, so it reads the same on a narrow phone and a tablet
        val unit = maxWidth / 332f
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = unit * 22f, top = unit * 20f, end = unit * 12f, bottom = unit * 18f),
            ) {
                Text(
                    text = profileTag(cardNumber),
                    color = mutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = (unit.value * 11f).sp,
                    maxLines = 1,
                    onTextLayout = { anchors?.numberLayout = it },
                    modifier = Modifier.flyingPart(anchors, partsAlpha) { number = it },
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(unit * 96f)
                            .flyingPart(anchors, partsAlpha) { this.photo = it }
                            .clip(CircleShape)
                            .background(Color(0xFF4F4F4F)),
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
                    Spacer(Modifier.width(unit * 18f))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "ID CARD OF",
                            color = mutedText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = (unit.value * 10f).sp,
                        )
                        Text(
                            text = name,
                            color = Color.White,
                            fontSize = (unit.value * 21f).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { anchors?.nameLayout = it },
                            modifier = Modifier.flyingPart(anchors, partsAlpha) { this.name = it },
                        )
                        Text(
                            text = joinedText,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = (unit.value * 10.5f).sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
            }
            MarqueeStrip(
                text = "CARD OF ${name.uppercase()}",
                color = Color(0xFF8A8A8A),
                background = Color(0xFF1B1B1B),
                modifier = Modifier
                    .width(unit * 40f)
                    .fillMaxHeight(),
                fontSizeSp = unit.value * 17f,
                running = marqueeRunning,
            )
        }
    }
}

/** Tracks where a flying part of the card is and lets the morph hide it while its copy is out. */
private fun Modifier.flyingPart(
    anchors: IdCardAnchors?,
    alpha: () -> Float,
    track: IdCardAnchors.(LayoutCoordinates) -> Unit,
): Modifier {
    if (anchors == null) return this
    return onPlaced { anchors.track(it) }.graphicsLayer { this.alpha = alpha() }
}

/** One full pass of the side strip's text. */
private const val MarqueePeriodNanos = 5_200_000_000f

/** Vertical text rotated a quarter turn and sliding downward forever, drawn not recomposed. */
@Composable
internal fun MarqueeStrip(
    text: String,
    color: Color,
    background: Color,
    fontSizeSp: Float,
    modifier: Modifier = Modifier,
    running: () -> Boolean = { true },
) {
    val measurer = rememberTextMeasurer()
    val style = remember(color, fontSizeSp) {
        TextStyle(color = color, fontSize = fontSizeSp.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
    }
    val layout = remember(text, style) { measurer.measure("$text   ·   ", style) }
    var progress by remember { mutableFloatStateOf(0f) }
    val isRunning by rememberUpdatedState(running)
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            if (!isRunning()) {
                snapshotFlow { isRunning() }.first { it }
                last = 0L
            }
            withInfiniteAnimationFrameNanos { now ->
                if (last != 0L) progress = (progress + (now - last) / MarqueePeriodNanos) % 1f
                last = now
            }
        }
    }
    Canvas(modifier = modifier.background(background)) {
        val step = layout.size.width.toFloat().coerceAtLeast(1f)
        // rotated 90 degrees so the text's x-axis runs down the strip; moving it +x scrolls it downward
        rotate(90f, pivot = Offset.Zero) {
            translate(left = 0f, top = -size.width / 2f - layout.size.height / 2f) {
                var x = -step + progress * step
                while (x < size.height) {
                    drawText(layout, topLeft = Offset(x, 0f))
                    x += step
                }
            }
        }
    }
}

// ---- the phone's tilt ----------------------------------------------------------------------------

// how far the card leans per degree the phone is tipped
private const val Follow = 0.9f

// each reading pulls the resting position this much towards how the phone is held now
private const val Recentre = 0.012f

// each reading moves the lean this much of the way to where it's heading
private const val Smooth = 0.22f

/** How far the phone has been tipped from the way it's held, in degrees. Read in graphicsLayer only. */
@Stable
internal class DeviceTilt {
    var rotationX by mutableFloatStateOf(0f)
    var rotationY by mutableFloatStateOf(0f)
}

/** Listens to the game rotation vector while the screen is resumed. Phones without one get no lean. */
@Composable
internal fun rememberDeviceTilt(maxDegrees: Float = 14f): DeviceTilt {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tilt = remember { DeviceTilt() }

    DisposableEffect(context, lifecycleOwner) {
        val sensors = context.getSystemService(SensorManager::class.java)
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensors == null || sensor == null) return@DisposableEffect onDispose { }

        val matrix = FloatArray(9)
        val angles = FloatArray(3)
        var restPitch = Float.NaN
        var restRoll = Float.NaN

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                SensorManager.getOrientation(matrix, angles)
                val pitch = Math.toDegrees(angles[1].toDouble()).toFloat()
                val roll = Math.toDegrees(angles[2].toDouble()).toFloat()
                if (restPitch.isNaN()) {
                    restPitch = pitch
                    restRoll = roll
                }
                val dPitch = pitch - restPitch
                val dRoll = wrapDegrees(roll - restRoll)
                restPitch += dPitch * Recentre
                restRoll = wrapDegrees(restRoll + dRoll * Recentre)

                val targetX = (-dPitch * Follow).coerceIn(-maxDegrees, maxDegrees)
                val targetY = (dRoll * Follow).coerceIn(-maxDegrees, maxDegrees)
                tilt.rotationX += (targetX - tilt.rotationX) * Smooth
                tilt.rotationY += (targetY - tilt.rotationY) * Smooth
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        var listening = false
        fun listen(on: Boolean) {
            if (on == listening) return
            listening = on
            if (on) {
                restPitch = Float.NaN
                sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            } else {
                sensors.unregisterListener(listener)
                tilt.rotationX = 0f
                tilt.rotationY = 0f
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> listen(true)
                Lifecycle.Event.ON_PAUSE -> listen(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) listen(true)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            listen(false)
        }
    }
    return tilt
}

private fun wrapDegrees(d: Float): Float {
    var x = d % 360f
    if (x > 180f) x -= 360f
    if (x < -180f) x += 360f
    return x
}
