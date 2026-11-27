package io.musiync.app.data.stats

import android.content.Context
import io.musiync.app.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Musiync's own watch history: every track or video that started playing on
 * this phone, newest first. Kept here because plays don't always reach the
 * Google account's history, and local files never do.
 */
object PlayHistory {
    @Serializable
    data class Entry(
        val videoId: String,
        val title: String,
        val artist: String,
        val thumbnailUrl: String? = null,
        val durationText: String? = null,
        val isVideo: Boolean = false,
        val localUri: String? = null,
        val albumId: String? = null,
        val albumName: String? = null,
        val artistId: String? = null,
        val playedAt: Long,
    ) {
        fun toSong() = Song(
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            durationText = durationText,
            isVideo = isVideo,
            localUri = localUri,
            albumId = albumId,
            albumName = albumName,
            artistId = artistId,
        )
    }

    private const val LIMIT = 500
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var file: File? = null

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    fun init(context: Context) {
        val f = File(context.filesDir, "play_history.json").also { file = it }
        scope.launch {
            _entries.value = runCatching {
                json.decodeFromString(ListSerializer(Entry.serializer()), f.readText())
            }.getOrDefault(emptyList())
        }
    }

    /** Call when [song] starts playing. The same track again straight after is one play, not two. */
    fun record(song: Song, now: Long = System.currentTimeMillis()) {
        if (song.videoId.isBlank() || song.title.isBlank()) return
        val next = add(_entries.value, song.toEntry(now))
        if (next === _entries.value) return
        _entries.value = next
        val f = file ?: return
        scope.launch { runCatching { f.writeText(json.encodeToString(ListSerializer(Entry.serializer()), next)) } }
    }

    fun clear() {
        _entries.value = emptyList()
        scope.launch { file?.delete() }
    }

    internal fun add(current: List<Entry>, entry: Entry): List<Entry> {
        if (current.firstOrNull()?.videoId == entry.videoId) return current
        // An older play of the same track moves up rather than repeating further down.
        return (listOf(entry) + current.filter { it.videoId != entry.videoId }).take(LIMIT)
    }

    private fun Song.toEntry(now: Long) = Entry(
        videoId = videoId,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationText = durationText,
        isVideo = isVideo,
        localUri = localUri,
        albumId = albumId,
        albumName = albumName,
        artistId = artistId,
        playedAt = now,
    )
}
