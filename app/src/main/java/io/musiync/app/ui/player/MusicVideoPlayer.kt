package io.musiync.app.ui.player

import android.content.Context
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.metrolist.innertubex.sabr.SabrVideoStream
import com.metrolist.innertubex.sabr.findSabrProtocolException
import io.musiync.app.data.Http
import io.musiync.app.data.TrackLog
import io.musiync.app.data.innertube.InnerTubeXResolver
import io.musiync.app.data.model.Song
import io.musiync.app.data.settings.AppSettings
import io.musiync.app.playback.ChunkedDataSource
import io.musiync.app.playback.MusicOnlyPlayback
import io.musiync.app.playback.toSong
import io.musiync.app.ui.rememberIsForeground
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A music video's picture, the way the web player's videoDeck plays one: a
 * second ExoPlayer, video only and silent, held to the main player's clock.
 *
 * The audio is untouched — it stays in [io.musiync.app.playback.PlaybackService]
 * with everything that runs on it (the cache, the EQ, crossfade, Listen
 * Together) — and stays the clock. The picture follows it: its rate nudged a
 * few percent for small drift, a seek for a large one. It streams only while a
 * surface wants it, so a music video playing with the screen off or the player
 * shut costs no more data than the song.
 *
 * Surfaces take turns holding the one decoder, the last one mounted in front —
 * the full player over the mini player, the landscape player over either — as
 * only one of them is ever on screen at a time.
 */
@OptIn(UnstableApi::class)
object MusicVideoEngine {

    private const val TAG = "MusicVideo"

    /** Past this the picture jumps to the audio; under it, its rate is nudged. */
    private const val SEEK_DRIFT_MS = 450L
    private const val IGNORE_DRIFT_MS = 25L
    private const val SYNC_EVERY_MS = 250L

    /** No drift correction this soon after the audio's rate changed. */
    private const val SPEED_SETTLE_MS = 700L

    /** The longest the sound waits for the picture's first frame. */
    private const val HOLD_MAX_MS = 8_000L

    /** Buffered before the picture starts, and again after running dry (ExoPlayer's are 2.5 s and 5 s). */
    private const val START_BUFFER_MS = 500
    private const val REBUFFER_MS = 1_500

    /** No second seek inside this, while the first is still landing. */
    private const val SEEK_COOLDOWN_MS = 1_500L

    /** How long the picture outlives its last surface: a rotation, a sheet reopened. */
    private const val RELEASE_GRACE_MS = 4_000L

    /** Bounded ranges, for the same reason as the audio — see [ChunkedDataSource]. */
    private const val CHUNK_BYTES = 1L * 1024 * 1024

    /** A googlevideo URL lives about six hours; a resolved stream is reused well inside that. */
    private const val STREAM_TTL_MS = 60 * 60 * 1000L

    private val scope = MainScope()

    private var controller: Player? = null
    private var player: ExoPlayer? = null
    private var appContext: Context? = null

    /** The SABR byte stream behind the loaded picture, when YouTube serves it only that way. */
    private var sabrInput: SabrInputStream? = null
    private class Surface(val view: TextureView, val priority: Int)

    private val surfaces = ArrayList<Surface>()

    /** The surface in front: the highest priority, the latest of equals. */
    private fun top(): TextureView? = surfaces.lastOrNull { s -> surfaces.none { it.priority > s.priority } }?.view

    /** The video loaded (or loading) into [player]. */
    private var loadedId: String? = null
    private var loadJob: Job? = null
    private var syncJob: Job? = null
    private var releaseJob: Job? = null
    private var lastSeekAt = 0L
    private var seekStartedAt = 0L

    /** How far ahead of the audio a seek is aimed: what the last one took to land. */
    private var seekLeadMs = 250L

    /** When the audio's rate last changed, so drift read off it is not trusted at once. */
    private var speedChangedAt = 0L

    /** Resolved streams by video: the stream, the height it was asked at, and when. */
    private val streams = LinkedHashMap<String, Triple<InnerTubeXResolver.VideoStream, Int, Long>>()

    /**
     * Tracks with no picture to show, so a track change back to one doesn't ask
     * again — until the session changes, which can open an age gate.
     */
    private val noPicture = HashSet<String>()

    /** Videos the age gate stopped, asked as age-restricted from the start. */
    private val ageGated = HashSet<String>()

    /** Stream errors in a row, by video, each answered by a reload until [MAX_FAILURE_RELOADS]. */
    private val failures = HashMap<String, Int>()

    /** Pictures given up mid-playback (not ones that have none), for [revive]. */
    private val givenUp = HashSet<String>()

    /** Times each picture has been asked afresh after giving up; see [revive]. */
    private val revivals = HashMap<String, Int>()

    /** The picture's seek after a burst of audio seeks settles. */
    private var pendingSeek: Job? = null

    /** The timed retry of a picture given up mid-playback. */
    private var reviveJob: Job? = null

    /** Clients whose picture googlevideo refused mid-playback, by video. */
    private val refused = HashMap<String, MutableSet<String>>()

    /** The client that minted the loaded picture, for [refused]. */
    private var loadedProfile: String? = null

    init {
        // Signing in is what opens an age gate, so every "no picture" verdict
        // and every URL minted for the old session is owed a fresh ask.
        scope.launch {
            InnerTubeXResolver.sessionGeneration.drop(1).collect {
                noPicture.clear()
                streams.clear()
                refused.clear()
                prefetching.clear()
                refresh()
            }
        }
        scope.launch {
            AppSettings.preferMusicOnly.drop(1).collect { refresh() }
        }
    }

    private val _shownVideoId = MutableStateFlow<String?>(null)

    /** The video whose frames are on screen now, once its first one has landed. */
    val shownVideoId: StateFlow<String?> = _shownVideoId.asStateFlow()

    private val _frameOn = MutableStateFlow<TextureView?>(null)

    /** The surface the last frame was drawn to. */
    internal val frameOn: StateFlow<TextureView?> = _frameOn.asStateFlow()

    private val _quality = MutableStateFlow(MusicVideoQualityUi())

    /** The heights the loaded video offers, the held one, and the one on screen. */
    val quality: StateFlow<MusicVideoQualityUi> = _quality.asStateFlow()

    private var prefs: android.content.SharedPreferences? = null

    /** What the loaded stream was asked for, so a failed high one can step down once. */
    private var loadedCap = 0

    /** Videos whose held height wouldn't decode here, played at [AUTO_HEIGHT] instead. */
    private val stepDown = HashSet<String>()

    private val _playing = MutableStateFlow(false)

    /** Whether the audio the picture follows is playing — what keeps the screen awake. */
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private val _aspect = MutableStateFlow(16f / 9f)

    /** The picture's width over its height. */
    val aspect: StateFlow<Float> = _aspect.asStateFlow()

    /** A video opened on the watch page whose sound must wait for its picture, until its track starts. */
    private var holdFor: String? = null

    /** The video whose sound this paused, to be played again at its first frame. */
    private var pausedFor: String? = null
    private var holdJob: Job? = null

    /**
     * [videoId] was just opened on the watch page: its sound starts paused and
     * plays at the picture's first frame (or after [HOLD_MAX_MS]), so the two
     * start together. Nothing is held for a video already running. Main thread.
     */
    fun holdSound(videoId: String) {
        holdFor = videoId
        holdJob?.cancel()
        holdJob = scope.launch {
            delay(HOLD_MAX_MS)
            holdFor = null
            resumeSound()
        }
        checkHold()
    }

    /** Pauses the held track the moment it is the player's and set to play, before it is heard. */
    private fun checkHold() {
        val c = controller ?: return
        val id = holdFor ?: return
        if (c.currentMediaItem?.toSong()?.videoId != id) return
        if (_shownVideoId.value == id || c.currentPosition > 3_000 || !MusicOnlyPlayback.showsPicture(id)) {
            holdFor = null
            return
        }
        if (!c.playWhenReady) return
        holdFor = null
        pausedFor = id
        c.pause()
    }

    /** Plays the sound held for its picture, if the player is still on that track. */
    private fun resumeSound() {
        val id = pausedFor ?: return
        pausedFor = null
        holdJob?.cancel()
        val c = controller ?: return
        if (c.currentMediaItem?.toSong()?.videoId == id && !c.playWhenReady) c.play()
    }

    private val controllerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = checkHold()
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = refresh()
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playing.value = isPlaying
            sync()
        }
        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            // The controller's position estimate settles a moment after a rate change; a seek on it would miss.
            speedChangedAt = System.currentTimeMillis()
            sync()
        }
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            // A seek on the audio: follow it rather than wait for the tick's drift check,
            // even mid-buffer, so a seek that never lands is replaced by this one.
            lastSeekAt = 0L
            if (reason == Player.DISCONTINUITY_REASON_SEEK) controller?.currentMediaItem?.toSong()?.videoId?.let(::revive)
            val exo = player
            if (reason == Player.DISCONTINUITY_REASON_SEEK && exo != null && loadedId != null &&
                oldPosition.mediaItemIndex == newPosition.mediaItemIndex &&
                exo.playbackState != Player.STATE_IDLE
            ) {
                // A burst of seeks (a drag, ±10s tapped again and again) is one jump for the
                // picture, once it settles: each seek is a new stream request, and a storm of
                // them is what gets the stream cut off. Until then the tick's drift seek waits too.
                lastSeekAt = System.currentTimeMillis()
                pendingSeek?.cancel()
                pendingSeek = scope.launch {
                    delay(SEEK_SETTLE_MS)
                    val audio = controller ?: return@launch
                    if (player !== exo || loadedId == null || exo.playbackState == Player.STATE_IDLE) return@launch
                    seek(exo, audio.currentPosition + if (audio.isPlaying) lead(audio.playbackParameters.speed) else 0L)
                    // Already buffering, the seek fires no state change: hold the sound here.
                    if (exo.playbackState == Player.STATE_BUFFERING) holdForPicture()
                }
                return
            }
            sync()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            _frameOn.value = top()
            _shownVideoId.value = loadedId
            if (loadedId == pausedFor) resumeSound()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            val width = videoSize.width * videoSize.pixelWidthHeightRatio
            if (width > 0f && videoSize.height > 0) {
                _aspect.value = width / videoSize.height
                _quality.value = _quality.value.copy(activeHeight = videoSize.height)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _loading.value = playbackState == Player.STATE_BUFFERING && loadedId != null
            player?.let { _bufferedMs.value = it.bufferedPosition }
            when (playbackState) {
                Player.STATE_BUFFERING -> holdForPicture()
                Player.STATE_READY -> {
                    stallJob?.cancel()
                    stallReloads = 0
                    loadedId?.let(failures::remove)
                    if (pausedFor != null && pausedFor == loadedId && _shownVideoId.value == loadedId) resumeSound()
                }
            }
            if (playbackState == Player.STATE_READY) player?.let { sabrInput?.endPlaybackSeek(it.currentPosition) }
            if (playbackState == Player.STATE_READY && seekStartedAt > 0L) {
                val took = System.currentTimeMillis() - seekStartedAt
                seekLeadMs = ((seekLeadMs + took) / 2).coerceIn(0L, 1_500L)
                seekStartedAt = 0L
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val id = loadedId ?: return
            TrackLog.w(TAG, "video: playback failed at ${loadedCap}p (${error.errorCodeName})", about = id)
            streams.remove(id)
            // googlevideo turned this client's URL away: the next client in
            // InnerTubeX's catalog gets a turn, as the audio's probe does.
            val profile = loadedProfile
            if (profile != null && isRefusal(error)) {
                val skip = refused.getOrPut(id) { HashSet() }
                if (skip.add(profile) && skip.size <= MAX_REFUSED_CLIENTS) {
                    TrackLog.w(TAG, "video: $profile refused; asking the next client", about = id)
                    InnerTubeXResolver.onVideoRefused()
                    load(id)
                    return
                }
            }
            // A stream or network error (rapid seeks on a SABR stream throw these) passes:
            // load again from where the sound is, rather than giving up on the picture.
            if (error.errorCode < PlaybackException.ERROR_CODE_DECODER_INIT_FAILED) {
                val tries = (failures[id] ?: 0) + 1
                failures[id] = tries
                if (tries <= MAX_FAILURE_RELOADS) {
                    TrackLog.w(TAG, "video: reloading after ${error.errorCodeName} (try $tries)", about = id)
                    load(id)
                    return
                }
            }
            // Above 1080p YouTube serves VP9 and AV1, which not every phone
            // decodes: one more try on the H.264 ladder before giving up.
            if (loadedCap > AUTO_HEIGHT && stepDown.add(id)) {
                load(id)
                return
            }
            noPicture += id
            giveUpForNow(id)
            unload()
            resumeSound()
        }
    }

    /** [id]'s picture failed mid-playback: shown no more for now, and asked again on a seek or in a while. */
    private fun giveUpForNow(id: String) {
        noPicture += id
        givenUp += id
        reviveJob?.cancel()
        reviveJob = scope.launch {
            delay(REVIVE_AFTER_MS)
            revive(id)
        }
    }

    /**
     * A picture given up mid-playback gets a fresh start: every client asked
     * again, as YouTube's stream protection that turned them away often lifts
     * for a new session. On a seek, or [REVIVE_AFTER_MS] later; at most
     * [MAX_REVIVALS] times a video, so a picture that is really gone stays gone.
     */
    private fun revive(id: String) {
        if (id !in givenUp || id !in noPicture || controller?.currentMediaItem?.toSong()?.videoId != id) return
        val count = revivals[id] ?: 0
        if (count >= MAX_REVIVALS) return
        revivals[id] = count + 1
        givenUp -= id
        TrackLog.w(TAG, "video: asking for the picture afresh (revival ${count + 1})", about = id)
        noPicture -= id
        refused.remove(id)
        failures.remove(id)
        refresh()
    }

    private val _loading = MutableStateFlow(false)

    /** The picture is buffering: after a seek, a speed change, or running dry. */
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _bufferedMs = MutableStateFlow(0L)

    /** How far into the video the picture has loaded. */
    val bufferedMs: StateFlow<Long> = _bufferedMs.asStateFlow()

    private var stallJob: Job? = null

    /** Reloads spent on the current wait; the sound gives up waiting after one. */
    private var stallReloads = 0

    /** The longest a picture may buffer before it is loaded again from where the sound is. */
    private const val STALL_MS = 8_000L

    /**
     * The shown picture ran dry or is landing a seek: the sound waits for it, as
     * one player would, and a picture that never lands is loaded again.
     */
    private fun holdForPicture() {
        val id = loadedId ?: return
        stallJob?.cancel()
        stallJob = scope.launch {
            delay(STALL_MS)
            if (loadedId != id || player?.playbackState != Player.STATE_BUFFERING) return@launch
            if (stallReloads >= 1) {
                // Loaded again and still stuck: the sound goes on, and the picture keeps trying a while.
                TrackLog.w(TAG, "video: still buffering after a reload; playing the sound", about = id)
                resumeSound()
                if (stallReloads < MAX_FAILURE_RELOADS) {
                    stallReloads++
                    load(id)
                }
                return@launch
            }
            // The sound keeps waiting; the reloaded picture's first frame plays it.
            TrackLog.w(TAG, "video: stuck buffering; loading again", about = id)
            stallReloads++
            load(id)
        }
        if (_shownVideoId.value != id || top() == null) return
        val c = controller ?: return
        if (c.currentMediaItem?.toSong()?.videoId != id || !c.playWhenReady) return
        pausedFor = id
        c.pause()
    }

    /** The app's MediaController, whose position the picture follows. Main thread. */
    fun attach(controller: Player?) {
        if (this.controller === controller) return
        this.controller?.removeListener(controllerListener)
        this.controller = controller
        controller?.addListener(controllerListener)
        _playing.value = controller?.isPlaying == true
        refresh()
    }

    /**
     * Puts the picture on [view] until the returned release is called, unless
     * a surface of higher [priority] holds it — the full player's outranks the
     * mini player's, whichever was mounted last. Main thread.
     */
    internal fun claim(view: TextureView, priority: Int): () -> Unit {
        releaseJob?.cancel()
        surfaces.removeAll { it.view === view }
        surfaces += Surface(view, priority)
        val app = view.context.applicationContext
        if (prefs == null) {
            prefs = app.getSharedPreferences("music_video", Context.MODE_PRIVATE).also { stored ->
                val held = stored.getInt(KEY_QUALITY, 0).takeIf { it > 0 }
                _quality.value = _quality.value.copy(held = held)
            }
        }
        val exo = ensurePlayer(app)
        if (top() === view) {
            _frameOn.value = null
            exo.setVideoTextureView(view)
            repaint()
        }
        refresh()
        return release@{
            val wasTop = top() === view
            surfaces.removeAll { it.view === view }
            if (!wasTop) return@release
            if (_frameOn.value === view) _frameOn.value = null
            val next = top()
            if (next != null) {
                exo.setVideoTextureView(next)
                repaint()
            } else {
                exo.clearVideoTextureView(view)
                releaseJob = scope.launch {
                    delay(RELEASE_GRACE_MS)
                    if (surfaces.isEmpty()) unload()
                }
            }
        }
    }

    private fun ensurePlayer(context: Context): ExoPlayer = player ?: ExoPlayer.Builder(context.also { appContext = it })
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 50_000, START_BUFFER_MS, REBUFFER_MS)
                .build(),
        )
        .build()
        .apply {
            volume = 0f
            trackSelectionParameters = trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
            addListener(playerListener)
        }
        .also { player = it }

    /** A paused decoder handed a new surface draws nothing until asked to. */
    private fun repaint() {
        val exo = player ?: return
        if (!exo.playWhenReady && exo.playbackState != Player.STATE_IDLE) {
            exo.seekTo(exo.currentPosition)
        }
    }

    /** The track the picture should be of: the controller's, when it is a music video. */
    private fun wanted(): Song? {
        val song = controller?.currentMediaItem?.toSong() ?: return null
        return song.takeIf {
            it.isVideo && it.videoId !in noPicture && MusicOnlyPlayback.showsPicture(it.videoId)
        }
    }

    private fun refresh() {
        val song = if (surfaces.isEmpty()) null else wanted()
        if (song == null) {
            // The picture is kept through the grace period after its last
            // surface goes; a track change to one with none drops it now.
            if (surfaces.isNotEmpty() || wanted()?.videoId != loadedId) unload()
            return
        }
        if (song.videoId == loadedId) {
            startSync()
            return
        }
        load(song.videoId)
    }

    /**
     * Holds the picture at [height] from now on, or lets it choose with null —
     * the web player's quality box. The playing video reloads at once, at the
     * moment the audio is at.
     */
    fun setQuality(height: Int?) {
        prefs?.edit()?.apply {
            if (height == null) remove(KEY_QUALITY) else putInt(KEY_QUALITY, height)
        }?.apply()
        _quality.value = _quality.value.copy(held = height)
        val id = loadedId ?: return
        streams.remove(id)
        stepDown.remove(id)
        load(id)
    }

    /** The height asked for: the held one, else what Auto opens at for this connection. */
    private fun capFor(videoId: String): Int {
        val metered = AppSettings.meteredConnection.value == true
        val auto = if (metered) METERED_HEIGHT else AUTO_HEIGHT
        val held = _quality.value.held ?: return auto
        return if (videoId in stepDown) minOf(held, AUTO_HEIGHT) else held
    }

    /** A refusal from googlevideo itself or a client's unreadable stream, as opposed to a decoder or network failure. */
    private fun isRefusal(error: PlaybackException): Boolean =
        // A SABR stream that turns protected (attestation wanted, after much seeking) refuses this
        // client as surely as a 403: asking it again fails the same way, the next client may not.
        error.findSabrProtocolException() != null ||
            // Bytes the player can't read are no picture either; another client's may be.
            error.errorCode in PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED..PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ||
            generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                .any { it.responseCode in REFUSAL_CODES }

    /**
     * [videoId]'s picture, asked plainly and then — when that found nothing —
     * as age-restricted, which InnerTubeX needs told: see
     * [InnerTubeXResolver.extractVideo]. A video that needed it is asked that
     * way from the start next time.
     */
    private suspend fun resolve(videoId: String, cap: Int): InnerTubeXResolver.VideoStream? {
        val skip = refused[videoId].orEmpty().toSet()
        if (videoId !in ageGated) {
            val plain = try {
                withContext(Dispatchers.IO) { InnerTubeXResolver.extractVideo(videoId, cap, skip) }
            } catch (e: StreamResolveException) {
                if (e.reason !in ESCALATED_REASONS) throw e
                null
            }
            if (plain != null) return plain
            TrackLog.d(TAG, "video: nothing asked plainly; asking as age-restricted", about = videoId)
        }
        return withContext(Dispatchers.IO) {
            InnerTubeXResolver.extractVideo(videoId, cap, skip, ageRestricted = true)
        }?.also { ageGated += videoId }
    }

    /** Streams being resolved ahead of their track, by video, with the height asked. */
    private val prefetching = HashMap<String, Pair<Int, kotlinx.coroutines.Deferred<InnerTubeXResolver.VideoStream?>>>()

    /** Videos opened on YouTube's watch page: shown whatever their shape. */
    private val watched = HashSet<String>()

    /**
     * [videoId] is open on the watch page: a tall or square picture is still a
     * picture there (not a cover held still), and an earlier failure gets
     * another try. Then [prefetch]. Main thread.
     */
    fun watch(videoId: String) {
        watched += videoId
        noPicture -= videoId
        prefetch(videoId)
        refresh()
    }

    /**
     * Starts resolving [videoId]'s picture now, while the audio is still being
     * resolved, so it is ready when its track starts instead of being asked for
     * only then. Main thread.
     */
    fun prefetch(videoId: String) {
        if (videoId in noPicture || videoId == loadedId) return
        val cap = capFor(videoId)
        if (cachedStream(videoId, cap) != null || prefetching[videoId]?.second?.isActive == true) return
        prefetching[videoId] = cap to scope.async {
            try {
                resolve(videoId, cap)?.also { streams[videoId] = Triple(it, cap, System.currentTimeMillis()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // load() asks again and handles the failure properly.
                null
            }
        }
    }

    /** A prefetch of [videoId] at [cap] still on its way, taken over by [load]. */
    private suspend fun prefetched(videoId: String, cap: Int): InnerTubeXResolver.VideoStream? {
        val (askedFor, pending) = prefetching.remove(videoId) ?: return null
        return if (askedFor == cap) pending.await() else null
    }

    private fun load(videoId: String) {
        unload()
        loadedId = videoId
        val cap = capFor(videoId)
        loadedCap = cap
        loadJob = scope.launch {
            // A downloaded video plays its own file: no network, and the picture it was saved at.
            io.musiync.app.download.Downloads.savedVideoUri(videoId)?.let { local ->
                val exo = player ?: return@launch
                val context = appContext ?: return@launch
                val start = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
                exo.setMediaSource(
                    ProgressiveMediaSource.Factory(androidx.media3.datasource.DefaultDataSource.Factory(context))
                        .createMediaSource(MediaItem.fromUri(local)),
                    start,
                )
                exo.playWhenReady = controller?.isPlaying == true
                exo.prepare()
                lastSeekAt = System.currentTimeMillis()
                seekStartedAt = lastSeekAt
                startSync()
                return@launch
            }
            val stream = try {
                cachedStream(videoId, cap)
                    ?: prefetched(videoId, cap)
                    ?: resolve(videoId, cap)?.also { streams[videoId] = Triple(it, cap, System.currentTimeMillis()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: StreamResolveException) {
                TrackLog.w(TAG, "video: no picture (${e.reason}): ${e.message}", about = videoId)
                if (loadedId != videoId) return@launch
                loadedId = null
                // Settled until something changes it: the age gate by a sign-in
                // (which clears [noPicture]), the rest not at all. A network
                // failure is asked again on the next surface or track change.
                if (e.reason != StreamResolveException.Reason.NETWORK) noPicture += videoId
                // Every client turned away after this picture played: protection, not a
                // video without one. Worth asking again later.
                if (videoId in refused || videoId in failures) giveUpForNow(videoId)
                resumeSound()
                return@launch
            } catch (e: Exception) {
                // Not remembered as pictureless: the next surface or track
                // change asks again.
                TrackLog.w(TAG, "video: couldn't resolve the picture: ${e.message}", about = videoId)
                if (loadedId == videoId) loadedId = null
                resumeSound()
                return@launch
            }
            if (loadedId != videoId) return@launch
            // A catalogue track's "video" is its cover held still; nothing to show.
            if (stream == null || (stream.aspect < MIN_VIDEO_ASPECT && videoId !in watched)) {
                noPicture += videoId
                loadedId = null
                resumeSound()
                return@launch
            }
            val exo = player ?: return@launch
            val start = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
            val sabr = stream.sabr
            val source = if (sabr != null) {
                val input = sabrSource(sabr, start)
                sabrInput = input
                ProgressiveMediaSource.Factory(DataSource.Factory { SeekableMediaDataSource(input) })
                    .createMediaSource(
                        MediaItem.Builder().setUri(stream.url)
                            .apply { stream.mimeType.substringBefore(';').takeIf { it.isNotBlank() }?.let(::setMimeType) }
                            .build(),
                    )
            } else {
                val upstream = OkHttpDataSource.Factory(Http.client)
                    .setDefaultRequestProperties(stream.headers)
                ProgressiveMediaSource.Factory(ChunkedDataSource.Factory(upstream, CHUNK_BYTES))
                    .createMediaSource(MediaItem.fromUri(stream.url))
            }
            if (stream.aspect > 0f) _aspect.value = stream.aspect
            _quality.value = _quality.value.copy(heights = stream.heights, activeHeight = stream.height)
            loadedProfile = stream.profileId
            exo.setMediaSource(source, start + lead(controller?.playbackParameters?.speed ?: 1f))
            exo.playWhenReady = controller?.isPlaying == true
            exo.prepare()
            lastSeekAt = System.currentTimeMillis()
            seekStartedAt = lastSeekAt
            startSync()
        }
    }

    /** InnerTubeX's SABR video, paced by the picture's own position, as a seekable byte stream. */
    @kotlin.OptIn(ExperimentalSabrApi::class)
    private fun sabrSource(bootstrap: SabrBootstrap, startMs: Long): SabrInputStream =
        SabrInputStream(
            mediaSize = bootstrap.selectedVideoContentLengthBytes,
            streamFactory = { initial, position ->
                SabrVideoStream(
                    httpClient = InnerTubeXResolver.sabrHttp,
                    bootstrap = bootstrap,
                    playbackPositionMs = position,
                    initialPlayerTimeMs = initial,
                    logger = InnerTubeXResolver.itxLogger,
                ).chunks()
            },
            expectedDurationMs = bootstrap.durationMs.takeIf { it > 0L },
            startImmediately = false,
            tempDirectory = (appContext ?: error("no context")).cacheDir,
        ).apply { updatePlaybackPosition(startMs) }

    private fun cachedStream(videoId: String, cap: Int): InnerTubeXResolver.VideoStream? {
        val (stream, askedFor, at) = streams[videoId] ?: return null
        if (askedFor != cap || System.currentTimeMillis() - at > STREAM_TTL_MS) {
            streams.remove(videoId)
            return null
        }
        return stream
    }

    private fun unload() {
        loadJob?.cancel()
        loadJob = null
        pendingSeek?.cancel()
        stallJob?.cancel()
        _loading.value = false
        _bufferedMs.value = 0L
        syncJob?.cancel()
        syncJob = null
        loadedId = null
        loadedProfile = null
        _shownVideoId.value = null
        _frameOn.value = null
        _quality.value = _quality.value.copy(heights = emptyList(), activeHeight = null)
        player?.let {
            it.stop()
            it.clearMediaItems()
        }
        sabrInput?.closeAsync()
        sabrInput = null
        while (streams.size > 8) streams.remove(streams.keys.first())
    }

    private fun startSync() {
        if (syncJob?.isActive == true) return
        syncJob = scope.launch {
            while (isActive) {
                sync()
                delay(SYNC_EVERY_MS)
            }
        }
    }

    /** Holds the picture to the audio: same play state, same rate, the same moment. */
    private fun sync() {
        val audio = controller ?: return
        val exo = player ?: return
        if (loadedId == null || exo.playbackState == Player.STATE_IDLE || exo.playbackState == Player.STATE_ENDED) return
        // SABR fetches ahead of where the picture is, not of where the file was opened.
        sabrInput?.updatePlaybackPosition(exo.currentPosition)
        _bufferedMs.value = exo.bufferedPosition
        // The sound held for a picture that has since landed, should its READY have gone unheard.
        if (pausedFor != null && pausedFor == loadedId && _shownVideoId.value == loadedId && exo.playbackState == Player.STATE_READY) {
            resumeSound()
            return
        }
        // A burst of seeks is still settling; its own seek follows it.
        if (pendingSeek?.isActive == true) return
        val speed = audio.playbackParameters.speed
        val audioPos = audio.currentPosition
        val now = System.currentTimeMillis()
        if (!audio.isPlaying) {
            exo.playWhenReady = false
            setSpeed(exo, speed)
            // Paused: the exact frame, so a scrub shows where it lands.
            if (abs(exo.currentPosition - audioPos) > 40L && now - lastSeekAt > 120L) seek(exo, audioPos)
            return
        }
        exo.playWhenReady = true
        // The rate first, before any early return, or a skipped tick leaves the picture at the old speed.
        setSpeed(exo, speed)
        if (exo.playbackState == Player.STATE_BUFFERING) return
        // Just after a rate change the controller's position is a guess at the old rate:
        // correcting to it is what made 2x stutter and crawl. Run at the new rate and wait.
        if (now - speedChangedAt < SPEED_SETTLE_MS) return
        val drift = exo.currentPosition - audioPos
        // A faster clock runs further between ticks; the same window in wall time.
        if (abs(drift) > SEEK_DRIFT_MS * speed.coerceAtLeast(1f)) {
            if (now - lastSeekAt > SEEK_COOLDOWN_MS) seek(exo, audioPos + lead(speed))
            return
        }
        // Catch up (or wait) over about a second, rather than jumping.
        val nudge = if (abs(drift) > IGNORE_DRIFT_MS) (-drift / 1000f).coerceIn(-0.1f, 0.1f) else 0f
        setSpeed(exo, speed * (1f + nudge))
    }

    /** The seek lead is measured in wall time; the audio covers [speed] times that while the seek lands. */
    private fun lead(speed: Float): Long = (seekLeadMs * speed.coerceAtLeast(1f)).toLong()

    private fun seek(exo: ExoPlayer, positionMs: Long) {
        lastSeekAt = System.currentTimeMillis()
        seekStartedAt = lastSeekAt
        sabrInput?.beginPlaybackSeek(positionMs)
        exo.seekTo(positionMs.coerceAtLeast(0L))
    }

    private fun setSpeed(exo: ExoPlayer, speed: Float) {
        if (abs(exo.playbackParameters.speed - speed) > 0.005f) {
            exo.playbackParameters = PlaybackParameters(speed)
        }
    }

    /** Narrower than this is a cover held still, not a picture worth showing. */
    private const val MIN_VIDEO_ASPECT = 1.2f

    /** Where Auto opens: 720p, as YouTube's phone app does, quick to start and steady at 2x. */
    private const val AUTO_HEIGHT = 720
    private const val METERED_HEIGHT = 480
    private const val KEY_QUALITY = "quality"

    /** The same as the audio's: googlevideo's ways of refusing a URL. */
    private val REFUSAL_CODES = setOf(403, 404, 410)

    /** Quiet after the last of a burst of seeks before the picture follows. */
    private const val SEEK_SETTLE_MS = 350L

    /** How long a given-up picture waits before it's asked afresh, unless a seek asks first. */
    private const val REVIVE_AFTER_MS = 20_000L

    /** Fresh starts a picture gets a session before it's left given up. */
    private const val MAX_REVIVALS = 3

    /** Stream errors in a row a picture is reloaded through before it's given up. */
    private const val MAX_FAILURE_RELOADS = 3

    /** How many refused clients a picture is worth before it's given up — the audio's three. */
    private const val MAX_REFUSED_CLIENTS = 3

    /**
     * What the plain ask fails with when the age gate is why: InnerTubeX names
     * the gate only when no client answered at all, and otherwise reports the
     * clients that answered without a picture as no playable stream.
     */
    private val ESCALATED_REASONS = setOf(
        StreamResolveException.Reason.AGE_RESTRICTED,
        StreamResolveException.Reason.NO_PLAYABLE_STREAM,
    )
}

/**
 * Where the playing music video shows: [videoId]'s picture, fitted into or
 * cropped to these bounds. Shows nothing until a frame of that video has
 * landed here, so a caller keeps its still artwork underneath and the picture
 * fades in over it. Holds the picture only while the app is on screen.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun AndroidMusicVideo(
    videoId: String,
    fit: Boolean,
    onRenderedChanged: (Boolean) -> Unit,
    modifier: Modifier,
    /** Which surface wins when two are mounted: the full player's, over the mini player's. */
    priority: Int = 1,
) {
    val foreground = rememberIsForeground()
    var view by remember { mutableStateOf<TextureView?>(null) }
    DisposableEffect(view, foreground, priority) {
        val target = view
        val release = if (target != null && foreground) MusicVideoEngine.claim(target, priority) else null
        onDispose { release?.invoke() }
    }

    val shown by MusicVideoEngine.shownVideoId.collectAsStateWithLifecycle()
    val frameOn by MusicVideoEngine.frameOn.collectAsStateWithLifecycle()
    val aspect by MusicVideoEngine.aspect.collectAsStateWithLifecycle()
    val rendered = view != null && frameOn === view && shown == videoId
    val playing by MusicVideoEngine.playing.collectAsStateWithLifecycle()

    // A video being watched keeps the screen awake, as any video player does —
    // only while it plays, and only on the surface its frames are reaching.
    val awake = rendered && playing
    LaunchedEffect(view, awake) { view?.keepScreenOn = awake }

    val report by rememberUpdatedState(onRenderedChanged)
    LaunchedEffect(rendered) { report(rendered) }
    DisposableEffect(Unit) { onDispose { report(false) } }

    val alpha by animateFloatAsState(
        targetValue = if (rendered) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "musicVideoAlpha",
    )

    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { context ->
                TextureView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    // Blend rather than punch a hole: the still art stays
                    // visible underneath for the length of the fade.
                    isOpaque = false
                    this.alpha = 0f
                    view = this
                }
            },
            update = { it.alpha = alpha },
            onRelease = { if (view === it) view = null },
            // The picture at its own shape: letterboxed into the bounds, or
            // overflowing them and cropped by the clip above.
            modifier = Modifier.layout { measurable, constraints ->
                val width = constraints.maxWidth
                val height = if (constraints.hasBoundedHeight) {
                    constraints.maxHeight
                } else {
                    (width / aspect).roundToInt()
                }
                val boundsAspect = width.toFloat() / height.coerceAtLeast(1)
                val wider = boundsAspect > aspect
                val (w, h) = if (wider == fit) {
                    (height * aspect).roundToInt() to height
                } else {
                    width to (width / aspect).roundToInt()
                }
                val placeable = measurable.measure(Constraints.fixed(w.coerceAtLeast(1), h.coerceAtLeast(1)))
                layout(width, height) {
                    placeable.place((width - w) / 2, (height - h) / 2)
                }
            },
        )
    }
}
