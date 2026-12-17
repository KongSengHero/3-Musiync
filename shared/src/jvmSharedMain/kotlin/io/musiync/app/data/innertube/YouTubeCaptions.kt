package io.musiync.app.data.innertube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.util.concurrent.ConcurrentHashMap

/** One of a video's caption tracks: written by the channel, or YouTube's auto-generated one. */
data class CaptionTrack(val name: String, val languageCode: String, val auto: Boolean, val baseUrl: String) {
    /** Stable across loads, for remembering which one was picked. */
    val key: String get() = languageCode + if (auto) ":auto" else ""
}

data class CaptionCue(val startMs: Long, val endMs: Long, val text: String)

/** YouTube's captions for a video, the same tracks its own CC button offers. */
object YouTubeCaptions {
    private val tracks = ConcurrentHashMap<String, List<CaptionTrack>>()
    private val cues = ConcurrentHashMap<String, List<CaptionCue>>()
    private val json = Json { ignoreUnknownKeys = true }

    /** Empty when the video has none, or the request failed. */
    suspend fun tracks(videoId: String): List<CaptionTrack> = tracks[videoId] ?: withContext(Dispatchers.IO) {
        runCatching { parseTracks(Innertube.captionTracks(videoId)) }.getOrNull()
            ?.also { tracks[videoId] = it }
            .orEmpty()
    }

    suspend fun cues(track: CaptionTrack): List<CaptionCue> = cues[track.baseUrl] ?: withContext(Dispatchers.IO) {
        runCatching { parseCues(Innertube.timedText(track.baseUrl)) }.getOrNull()
            ?.also { cues[track.baseUrl] = it }
            .orEmpty()
    }

    /**
     * [chosen] (a [CaptionTrack.key]) when the video has it; else the viewer's
     * language, written before auto-generated; else whatever the channel wrote.
     */
    fun pick(tracks: List<CaptionTrack>, chosen: String?, language: String): CaptionTrack? =
        tracks.firstOrNull { it.key == chosen }
            ?: tracks.firstOrNull { !it.auto && it.languageCode.startsWith(language) }
            ?: tracks.firstOrNull { it.auto && it.languageCode.startsWith(language) }
            ?: tracks.firstOrNull { !it.auto }
            ?: tracks.firstOrNull()

    fun parseTracks(player: JsonObject): List<CaptionTrack> {
        val list = (player["captions"] as? JsonObject)
            ?.get("playerCaptionsTracklistRenderer")?.let { it as? JsonObject }
            ?.get("captionTracks") as? JsonArray ?: return emptyList()
        return list.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val url = o.str("baseUrl") ?: return@mapNotNull null
            val lang = o.str("languageCode") ?: return@mapNotNull null
            val auto = o.str("kind") == "asr"
            val name = (o["name"] as? JsonObject)?.let { n ->
                n.str("simpleText") ?: (n["runs"] as? JsonArray)?.joinToString("") { (it as? JsonObject)?.str("text").orEmpty() }
            }?.takeIf { it.isNotBlank() } ?: lang
            CaptionTrack(name, lang, auto, url)
        }
    }

    /** YouTube's json3: events with a start, a length and text segments; blank ones only lay out the window. */
    fun parseCues(text: String): List<CaptionCue> {
        val root = json.parseToJsonElement(text) as? JsonObject ?: return emptyList()
        val events = root["events"] as? JsonArray ?: return emptyList()
        return events.mapNotNull { element ->
            val e = element as? JsonObject ?: return@mapNotNull null
            val start = e.long("tStartMs") ?: return@mapNotNull null
            val length = e.long("dDurationMs") ?: return@mapNotNull null
            val line = (e["segs"] as? JsonArray).orEmpty()
                .joinToString("") { (it as? JsonObject)?.str("utf8").orEmpty() }
                .trim()
            line.takeIf { it.isNotEmpty() }?.let { CaptionCue(start, start + length, it) }
        }
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
}
