package io.musiync.app.data

import io.musiync.app.data.model.Song
import io.musiync.app.data.model.artworkAt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/**
 * One candidate set of tags for a file, from wherever it was found. YouTube
 * knows a track's title, artist, album and cover; Apple's catalog also knows
 * its year, genre, track and disc numbers and album artist, which is why the
 * tag editor asks both.
 */
data class TagMatch(
    val source: Source,
    val title: String,
    val artist: String,
    val album: String? = null,
    val albumArtist: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val track: Int? = null,
    val disc: Int? = null,
    val artworkUrl: String? = null,
    val youtubeId: String? = null,
    val durationText: String? = null,
) {
    enum class Source(val label: String) { YOUTUBE("YouTube"), APPLE("Apple Music") }

    /**
     * [tags] with this match's fields written in. [fillOnly] keeps every field
     * that already says something, for topping up a match from another source.
     */
    fun applyTo(tags: LocalTags, fillOnly: Boolean = false): LocalTags {
        fun pick(mine: String, theirs: String?): String =
            if (theirs.isNullOrBlank() || (fillOnly && mine.isNotBlank())) mine else theirs
        return tags.copy(
            title = pick(tags.title, title),
            artist = pick(tags.artist, artist),
            album = pick(tags.album, album),
            albumArtist = pick(tags.albumArtist, albumArtist ?: artist.takeIf { !fillOnly }),
            genre = pick(tags.genre, genre),
            year = pick(tags.year, year),
            track = pick(tags.track, track?.toString()),
            disc = pick(tags.disc, disc?.toString()),
            youtubeUrl = pick(tags.youtubeUrl, youtubeId?.let { "https://music.youtube.com/watch?v=$it" }),
        )
    }

    companion object {
        fun of(song: Song) = TagMatch(
            source = Source.YOUTUBE,
            title = song.title,
            artist = song.artist,
            album = song.albumName,
            artworkUrl = song.thumbnailUrl.artworkAt(1200),
            youtubeId = song.videoId,
            durationText = song.durationText,
        )
    }
}

/** Apple's public iTunes Search API: no key, a song's catalog tags by title and artist. */
object ITunesTags {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun search(query: String, limit: Int = 6): List<TagMatch> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        runCatching {
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", query)
                .addQueryParameter("media", "music")
                .addQueryParameter("entity", "song")
                .addQueryParameter("limit", limit.toString())
                .build()
            Http.client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return@runCatching emptyList()
                parse(response.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())
    }

    fun parse(body: String): List<TagMatch> {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return emptyList()
        val results = root["results"] as? JsonArray ?: return emptyList()
        return results.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            fun str(key: String) = (o[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            fun int(key: String) = (o[key] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }
            val title = str("trackName") ?: return@mapNotNull null
            val artist = str("artistName") ?: return@mapNotNull null
            val seconds = int("trackTimeMillis")?.div(1000)
            TagMatch(
                source = TagMatch.Source.APPLE,
                title = title,
                artist = artist,
                album = str("collectionName"),
                albumArtist = str("collectionArtistName") ?: artist,
                genre = str("primaryGenreName"),
                year = str("releaseDate")?.take(4)?.takeIf { it.all(Char::isDigit) },
                track = int("trackNumber"),
                disc = int("discNumber"),
                // 100x100 is what the API lists; the same image is served at any size asked for.
                artworkUrl = str("artworkUrl100")?.replace("100x100bb", "1200x1200bb"),
                durationText = seconds?.let { "%d:%02d".format(it / 60, it % 60) },
            )
        }
    }
}
