package io.musiync.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.musiync.app.ui.components.IosMenuPopover
import io.musiync.app.ui.components.IosMenuRow
import io.musiync.app.ui.components.LocalMenuStack
import io.musiync.app.ui.components.iosMenuColors
import io.musiync.app.ui.screens.WatchMode
import kotlin.math.roundToInt
import androidx.compose.runtime.produceState
import io.musiync.app.data.innertube.CaptionTrack
import io.musiync.app.data.innertube.YouTubeCaptions
import io.musiync.app.ui.components.backdrop.Backdrop
import java.util.Locale

/**
 * The watch page's settings, as the app's glass menu: Quality, Playback speed
 * and Captions, each opening its own sheet stacked over this one.
 */
@Composable
fun WatchSettingsMenu(
    open: Boolean,
    videoId: String,
    onDismiss: () -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
    backdrop: Backdrop? = null,
) {
    IosMenuPopover(item = if (open) Unit else null, anchor = null, onDismiss = onDismiss, backdrop = backdrop) {
        val stack = LocalMenuStack.current
        val quality by MusicVideoEngine.quality.collectAsState()
        val qualityLabel = when (val held = quality.held) {
            null -> "Auto" + (quality.activeHeight?.let { " (${videoQualityLabel(it)})" } ?: "")
            else -> videoQualityLabel(held)
        }
        Column {
            IosMenuRow("Quality", Icons.Rounded.Tune, onClick = { stack?.push { pop -> QualityPage(pop) } }, value = qualityLabel)
            IosMenuRow("Playback speed", Icons.Rounded.SlowMotionVideo, onClick = { stack?.push { _ -> SpeedPage(speed, onSpeed) } }, value = speedLabel(speed))
            IosMenuRow(
                "Captions", Icons.Rounded.ClosedCaption,
                onClick = { stack?.push { pop -> CaptionsPage(videoId, pop) } },
                value = if (WatchMode.captions) "On" else "Off",
            )
        }
    }
}

@Composable
private fun QualityPage(onDone: () -> Unit) {
    val quality by MusicVideoEngine.quality.collectAsState()
    Column {
        PageTitle("Quality", quality.activeHeight?.let { "Playing ${videoQualityLabel(it)}" })
        CheckRow("Auto", "Adjusts to the connection", quality.held == null) { MusicVideoEngine.setQuality(null); onDone() }
        // Highest first, as YouTube lists them.
        quality.heights.sortedDescending().forEach { height ->
            CheckRow(videoQualityLabel(height), null, quality.held == height) { MusicVideoEngine.setQuality(height); onDone() }
        }
        if (quality.heights.isEmpty()) {
            Text("Loading qualities…", fontSize = 14.sp, color = iosMenuColors().secondaryLabel, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        }
    }
}

/** YouTube's speed sheet: the number, a slider between − and +, and the common speeds. */
@Composable
private fun SpeedPage(initial: Float, onSpeed: (Float) -> Unit) {
    val colors = iosMenuColors()
    var value by remember { mutableFloatStateOf(initial) }
    fun set(v: Float) {
        value = ((v.coerceIn(MIN_SPEED, MAX_SPEED) * 20).roundToInt() / 20f)
        onSpeed(value)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("%.2fx".format(value), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = colors.label)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Rounded.Remove) { set(value - 0.05f) }
            Slider(
                value = value,
                onValueChange = { value = (it * 20).roundToInt() / 20f },
                onValueChangeFinished = { onSpeed(value) },
                valueRange = MIN_SPEED..MAX_SPEED,
                colors = SliderDefaults.colors(thumbColor = colors.label, activeTrackColor = colors.label, inactiveTrackColor = colors.secondaryLabel.copy(alpha = 0.3f)),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            RoundButton(Icons.Rounded.Add) { set(value + 0.05f) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1f, 1.25f, 1.5f, 2f, 3f).forEach { preset ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.fillMaxWidth().height(44.dp).clip(CircleShape)
                            .background(if (value == preset) colors.label else colors.tile)
                            .clickable { set(preset) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (preset == 1f) "1.0" else preset.toString().removeSuffix(".0"),
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            color = if (value == preset) colors.fill else colors.label,
                        )
                    }
                    if (preset == 1f) Text("Normal", fontSize = 12.sp, color = colors.secondaryLabel, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** Off, then the video's tracks as YouTube lists them, auto-generated ones included. */
@Composable
private fun CaptionsPage(videoId: String, onDone: () -> Unit) {
    val tracks by produceState<List<CaptionTrack>?>(null, videoId) { value = YouTubeCaptions.tracks(videoId) }
    val current = tracks?.let { YouTubeCaptions.pick(it, WatchMode.captionTrack, Locale.getDefault().language) }
    Column {
        PageTitle("Captions", null)
        CheckRow("Off", null, !WatchMode.captions) { WatchMode.captions = false; onDone() }
        when {
            tracks == null -> Text("Loading…", fontSize = 14.sp, color = iosMenuColors().secondaryLabel, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            tracks!!.isEmpty() -> Text("This video has no captions", fontSize = 14.sp, color = iosMenuColors().secondaryLabel, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            else -> tracks!!.forEach { track ->
                CheckRow(track.name, null, WatchMode.captions && track == current) {
                    WatchMode.captionTrack = track.key
                    WatchMode.captions = true
                    onDone()
                }
            }
        }
    }
}

@Composable
private fun PageTitle(title: String, note: String?) {
    val colors = iosMenuColors()
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = colors.label)
        note?.let { Text(it, fontSize = 13.sp, color = colors.secondaryLabel) }
    }
}

@Composable
private fun CheckRow(label: String, description: String?, on: Boolean, onClick: () -> Unit) {
    IosMenuRow(
        label = label,
        icon = if (on) Icons.Rounded.Check else null,
        onClick = onClick,
        description = description,
    )
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val colors = iosMenuColors()
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(colors.tile).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = colors.label, modifier = Modifier.size(24.dp))
    }
}

private fun speedLabel(speed: Float): String = if (speed == 1f) "Normal" else "%.2fx".format(speed).replace("0x", "x").replace(".0x", "x")

private const val MIN_SPEED = 0.25f
private const val MAX_SPEED = 3f
