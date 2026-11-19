package io.musiync.app.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import io.musiync.app.data.lyrics.LyricLine
import io.musiync.app.data.model.Song
import io.musiync.app.data.settings.PlayerStyle
import io.musiync.app.playback.PlaybackPosition
import io.musiync.app.ui.player.mochy.AlternatePlayerStyle
import io.musiync.app.ui.player.mochy.StyleState

/**
 * One of Mochy's alternate designs laid over the regular player's main page.
 * The player stays underneath: the lyrics and queue it opens are the regular
 * player's, and the sheet's drag and the dock into the mini player carry on
 * through it. Kept out of [NowPlayingScreen] itself, whose body is near the
 * JVM's method size limit.
 */
@Composable
internal fun MochyStyleOverlay(
    style: PlayerStyle,
    song: Song,
    artwork: String?,
    isPlaying: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    lyrics: List<LyricLine>?,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMenu: () -> Unit,
    alpha: () -> Float,
) {
    AlternatePlayerStyle(
        style = style,
        state = StyleState(
            title = song.title,
            artist = song.artist,
            artwork = artwork ?: song.thumbnailUrl,
            isPlaying = isPlaying,
            position = position,
            durationMs = durationMs,
            lyrics = lyrics,
            previousEnabled = previousEnabled,
            nextEnabled = nextEnabled,
            onPlayPause = onPlayPause,
            onPrevious = onPrevious,
            onNext = onNext,
            onSeekFraction = onSeekFraction,
            onOpenLyrics = onOpenLyrics,
            onOpenQueue = onOpenQueue,
            onOpenMenu = onOpenMenu,
        ),
        modifier = Modifier.graphicsLayer { this.alpha = alpha() },
    )
}
