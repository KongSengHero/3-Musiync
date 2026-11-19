package io.musiync.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.musiync.app.data.model.Song

/**
 * Which player a video opens in — YouTube's watch page or the music player —
 * remembered per video, so minimizing a video and opening it again brings back
 * the watch page rather than the music player.
 *
 * A track the queue moves on to takes the choice of the one before it, so a
 * run of videos started on the watch page stays there.
 */
object WatchMode {
    /** The watch page open over the app: the video, and the YouTube playlist it is in. */
    var watching by mutableStateOf<Pair<String, String?>?>(null)
        private set

    /** Video id to true for the watch page, false for the music player. */
    private val chosen = mutableStateMapOf<String, Boolean>()

    /** The track playing, as last told by [follow]. */
    private var current: Song? = null

    /** Opens the music player; set by the app. */
    var openMusicPlayer: () -> Unit = {}

    /** Closes the music player; set by the app. */
    var closeMusicPlayer: () -> Unit = {}

    fun watch(videoId: String, playlistId: String? = null) {
        chosen[videoId] = true
        watching = videoId to playlistId
    }

    /** The watch page's chevron: the mini player carries on, and opens the watch page again. */
    fun minimize() {
        watching = null
    }

    /** From the watch page to the music player, for this video from now on. */
    fun toMusicPlayer(videoId: String) {
        chosen[videoId] = false
        watching = null
        openMusicPlayer()
    }

    /** From the music player to the watch page. */
    fun toWatchPage(videoId: String) {
        closeMusicPlayer()
        watch(videoId)
    }

    /**
     * The mini player was tapped or pulled. True when it opened the watch page
     * instead of the music player, because this video was last watched there.
     */
    fun takeOver(): Boolean {
        val song = current ?: return false
        if (!song.isVideo || chosen[song.videoId] != true) return false
        if (watching?.first != song.videoId) watching = song.videoId to null
        return true
    }

    /** The player moved to [song]: it inherits the previous track's player when it has none. */
    fun follow(song: Song?) {
        val previous = current
        current = song
        if (song == null || previous == null || song.videoId in chosen) return
        chosen[previous.videoId]?.let { chosen[song.videoId] = it && song.isVideo }
    }
}
