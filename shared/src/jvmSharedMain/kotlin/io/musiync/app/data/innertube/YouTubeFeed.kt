package io.musiync.app.data.innertube

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** One video on youtube.com's Home feed. */
data class FeedVideo(
    val videoId: String,
    val title: String,
    val channel: String,
    val channelAvatarUrl: String?,
    val thumbnailUrl: String?,
    val durationText: String?,
    val viewsText: String?,
    val publishedText: String?,
    val isLive: Boolean,
)

/** A topic chip above the feed; [token] loads that topic's feed, null for the one showing. */
data class FeedChip(val title: String, val token: String?, val selected: Boolean)

data class FeedPage(
    val videos: List<FeedVideo>,
    val chips: List<FeedChip>,
    /** Where the next page is; null at the end. */
    val continuation: String?,
)

/**
 * Reads youtube.com's Home feed out of a browse or continuation response.
 *
 * Tolerant on purpose, since YouTube reshapes this response often: rather than
 * following a fixed path to the grid, it walks the whole tree and takes any
 * object that is a video — the long-standing `videoRenderer`, the newer
 * `lockupViewModel`, or failing both anything holding a `videoId`, a title
 * and a thumbnail. A renamed wrapper or a moved grid then costs nothing.
 * Shorts, ads and posts are skipped by their names. Videos are kept once each.
 */
object YouTubeFeedParser {

    private val SKIPPED = setOf(
        // Shorts
        "reelShelfRenderer", "reelItemRenderer", "shortsLockupViewModel",
        // Ads
        "adSlotRenderer", "promotedVideoRenderer", "inFeedAdLayoutRenderer", "promotedSparklesWebRenderer",
        // Posts
        "backstagePostThreadRenderer", "postRenderer",
    )

    fun parse(response: JsonElement): FeedPage {
        val videos = LinkedHashMap<String, FeedVideo>()
        val chips = mutableListOf<FeedChip>()
        var continuation: String? = null

        fun walk(element: JsonElement) {
            when (element) {
                is JsonArray -> element.forEach(::walk)
                is JsonObject -> for ((key, value) in element) {
                    if (key in SKIPPED || value !is JsonObject && value !is JsonArray) continue
                    when (key) {
                        "videoRenderer", "gridVideoRenderer", "compactVideoRenderer" ->
                            (value as? JsonObject)?.let(::fromVideoRenderer)?.let { videos.putIfAbsent(it.videoId, it) }
                        "lockupViewModel" ->
                            (value as? JsonObject)?.let(::fromLockup)?.let { videos.putIfAbsent(it.videoId, it) }
                        "chipCloudChipRenderer" -> (value as? JsonObject)?.let(::chip)?.let(chips::add)
                        "continuationItemRenderer" ->
                            (value as? JsonObject)?.let { tokenIn(it) }?.let { continuation = it }
                        else -> {
                            (value as? JsonObject)?.let(::fromAnything)?.let { videos.putIfAbsent(it.videoId, it) }
                            walk(value)
                        }
                    }
                }
                else -> Unit
            }
        }

        walk(response)
        return FeedPage(videos.values.toList(), chips, continuation)
    }

    private fun fromVideoRenderer(o: JsonObject): FeedVideo? {
        val id = o.str("videoId") ?: return null
        val title = text(o["title"]) ?: return null
        val live = o.arr("badges").any { b -> b.obj("metadataBadgeRenderer")?.str("style")?.contains("LIVE") == true } ||
            o.arr("thumbnailOverlays").any { t ->
                t.obj("thumbnailOverlayTimeStatusOverlayRenderer")?.str("style") == "LIVE"
            }
        return FeedVideo(
            videoId = id,
            title = title,
            channel = text(o["ownerText"]) ?: text(o["longBylineText"]) ?: text(o["shortBylineText"]).orEmpty(),
            channelAvatarUrl = o.obj("channelThumbnailSupportedRenderers")
                ?.obj("channelThumbnailWithLinkRenderer")?.let { largestThumb(it["thumbnail"]) },
            thumbnailUrl = largestThumb(o["thumbnail"]),
            durationText = text(o["lengthText"]),
            viewsText = text(o["shortViewCountText"]) ?: text(o["viewCountText"]),
            publishedText = text(o["publishedTimeText"]),
            isLive = live,
        )
    }

    private fun fromLockup(o: JsonObject): FeedVideo? {
        val type = o.str("contentType")
        if (type != null && type != "LOCKUP_CONTENT_TYPE_VIDEO") return null
        val id = o.str("contentId") ?: return null
        val meta = o.obj("metadata")?.obj("lockupMetadataViewModel") ?: return null
        val title = text(meta["title"]) ?: return null
        val rows = meta.obj("metadata")?.obj("contentMetadataViewModel")?.arr("metadataRows").orEmpty()
            .map { row -> row.obj()?.arr("metadataParts").orEmpty().mapNotNull { text(it.obj()?.get("text")) } }
        val image = o.obj("contentImage")?.obj("thumbnailViewModel")
        val badges = image?.arr("overlays").orEmpty().flatMap { findAll(it, "thumbnailBadgeViewModel") }
        val badgeText = badges.firstNotNullOfOrNull { text(it["text"]) }
        val live = badges.any { it.str("badgeStyle")?.contains("LIVE") == true } || badgeText.equals("LIVE", true)
        val avatar = findAll(meta["image"] ?: JsonObject(emptyMap()), "avatarViewModel").firstOrNull()
        return FeedVideo(
            videoId = id,
            title = title,
            channel = rows.getOrNull(0)?.firstOrNull().orEmpty(),
            channelAvatarUrl = avatar?.obj("image")?.let { largestSource(it) },
            thumbnailUrl = image?.obj("image")?.let { largestSource(it) },
            durationText = badgeText.takeUnless { live },
            viewsText = rows.getOrNull(1)?.getOrNull(0),
            publishedText = rows.getOrNull(1)?.getOrNull(1),
            isLive = live,
        )
    }

    /** Any object shaped like a video, whatever YouTube calls it this week. */
    private fun fromAnything(o: JsonObject): FeedVideo? {
        val id = o.str("videoId") ?: return null
        val title = text(o["title"]) ?: text(o["headline"]) ?: return null
        val thumb = largestThumb(o["thumbnail"]) ?: return null
        return FeedVideo(
            videoId = id,
            title = title,
            channel = text(o["ownerText"]) ?: text(o["shortBylineText"]).orEmpty(),
            channelAvatarUrl = null,
            thumbnailUrl = thumb,
            durationText = text(o["lengthText"]),
            viewsText = text(o["viewCountText"]),
            publishedText = text(o["publishedTimeText"]),
            isLive = false,
        )
    }

    private fun chip(o: JsonObject): FeedChip? {
        val title = text(o["text"]) ?: return null
        return FeedChip(title, tokenIn(o), o["isSelected"]?.let { (it as? JsonPrimitive)?.contentOrNull } == "true")
    }

    /** The first `continuationCommand.token` (or older `nextContinuationData`) under [o]. */
    private fun tokenIn(o: JsonElement): String? =
        findAll(o, "continuationCommand").firstNotNullOfOrNull { it.str("token") }
            ?: findAll(o, "nextContinuationData").firstNotNullOfOrNull { it.str("continuation") }

    private fun findAll(element: JsonElement, key: String): List<JsonObject> {
        val out = mutableListOf<JsonObject>()
        fun go(e: JsonElement) {
            when (e) {
                is JsonArray -> e.forEach(::go)
                is JsonObject -> e.forEach { (k, v) ->
                    if (k == key && v is JsonObject) out += v
                    go(v)
                }
                else -> Unit
            }
        }
        go(element)
        return out
    }

    /** `simpleText`, joined `runs`, or a view model's `content`. */
    private fun text(e: JsonElement?): String? {
        val o = e as? JsonObject ?: return (e as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        o.str("simpleText")?.let { return it }
        o.str("content")?.let { return it }
        val runs = o.arr("runs").mapNotNull { it.obj()?.str("text") }
        return runs.joinToString("").takeIf { it.isNotBlank() }
    }

    private fun largestThumb(e: JsonElement?): String? =
        (e as? JsonObject)?.arr("thumbnails")?.mapNotNull { it.obj() }
            ?.maxByOrNull { it.str("width")?.toIntOrNull() ?: 0 }?.str("url")?.let(::absolute)

    private fun largestSource(image: JsonObject): String? =
        image.arr("sources").mapNotNull { it.obj() }
            .maxByOrNull { it.str("width")?.toIntOrNull() ?: 0 }?.str("url")?.let(::absolute)

    /** Channel avatars come protocol-relative. */
    private fun absolute(url: String) = if (url.startsWith("//")) "https:$url" else url

    private fun JsonElement.obj(): JsonObject? = this as? JsonObject
    private fun JsonElement.obj(key: String): JsonObject? = (this as? JsonObject)?.get(key) as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray = this[key] as? JsonArray ?: JsonArray(emptyList())
    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
