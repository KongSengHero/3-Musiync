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
    /** The uploader's channel (`UC…`), for opening its page; null when the response left it out. */
    val channelId: String? = null,
    /** YouTube marks music with a ♪ in the length badge. */
    val isMusic: Boolean = false,
)

/** A channel the account is subscribed to, from youtube.com's channel list. */
data class FeedChannel(
    val channelId: String,
    val title: String,
    val avatarUrl: String?,
    /** "@handle", when the list carries it. */
    val handle: String? = null,
    /** The bell: YouTube's icon type (NOTIFICATIONS_ACTIVE / _NONE / _OFF), null when not sent. */
    val bell: String? = null,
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
 * A refreshed feed with the videos not in [shown] first, in YouTube's order,
 * and the ones already shown after them, shuffled. youtube.com returns much
 * the same first page every time it is asked, as nothing tells it what this
 * app already showed; this is what makes a refresh look new.
 */
fun freshFirst(videos: List<FeedVideo>, shown: Set<String>): List<FeedVideo> {
    val (fresh, seen) = videos.partition { it.videoId !in shown }
    return fresh + seen.shuffled()
}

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

    internal fun fromVideoRenderer(o: JsonObject): FeedVideo? {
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
            // A playlist's rows (Watch later) carry both in one `videoInfo` line.
            viewsText = text(o["shortViewCountText"]) ?: text(o["viewCountText"]) ?: text(o["videoInfo"]),
            publishedText = text(o["publishedTimeText"]),
            isLive = live,
            channelId = (o["ownerText"] ?: o["longBylineText"] ?: o["shortBylineText"])?.let(::channelIdIn),
        )
    }

    internal fun fromLockup(o: JsonObject): FeedVideo? {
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
        // Two rows on a feed (channel, then views · age); one on the channel's
        // own page, where the channel goes without saying.
        val channelRow = rows.takeIf { it.size >= 2 }?.first()
        val statsRow = rows.lastOrNull().orEmpty()
        return FeedVideo(
            videoId = id,
            title = title,
            channel = channelRow?.firstOrNull().orEmpty(),
            channelAvatarUrl = avatar?.obj("image")?.let { largestSource(it) },
            thumbnailUrl = image?.obj("image")?.let { largestSource(it) },
            durationText = badgeText.takeUnless { live },
            viewsText = statsRow.getOrNull(0),
            publishedText = statsRow.getOrNull(1),
            isLive = live,
            channelId = channelIdIn(meta),
            isMusic = badges.any { "\"MUSIC\"" in it.toString() },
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

    /** The channels in a `FEchannels` (subscriptions list) response, once each, in its order. */
    fun parseChannels(response: JsonElement): List<FeedChannel> =
        (findAll(response, "channelRenderer") + findAll(response, "gridChannelRenderer")).mapNotNull { o ->
            val id = o.str("channelId") ?: return@mapNotNull null
            val title = text(o["title"]) ?: return@mapNotNull null
            // youtube.com's channel list puts the handle where a subscriber count would go
            val handle = listOf(o["subscriberCountText"], o["videoCountText"]).firstNotNullOfOrNull { e ->
                text(e)?.takeIf { it.startsWith("@") }
            } ?: findAll(o, "browseEndpoint").firstNotNullOfOrNull { it.str("canonicalBaseUrl") }
                ?.removePrefix("/")?.takeIf { it.startsWith("@") }
            val toggle = findAll(o, "subscriptionNotificationToggleButtonRenderer").firstOrNull()
            val current = toggle?.str("currentStateId")
            val bell = toggle?.arr("states").orEmpty().firstOrNull { st ->
                (st as? JsonObject)?.str("stateId") == current
            }?.let { findAll(it, "icon").firstNotNullOfOrNull { i -> i.str("iconType") } }
            FeedChannel(id, title, largestThumb(o["thumbnail"]), handle, bell)
        }.distinctBy { it.channelId }

    private fun chip(o: JsonObject): FeedChip? {
        val title = text(o["text"]) ?: return null
        return FeedChip(title, tokenIn(o), o["isSelected"]?.let { (it as? JsonPrimitive)?.contentOrNull } == "true")
    }

    /** (playlistId, title) of each row in a `playlist/get_add_to_playlist` response. */
    fun addToPlaylistOptions(response: JsonElement): List<Pair<String, String>> =
        findAll(response, "playlistAddToOptionRenderer").mapNotNull { o ->
            val id = o.str("playlistId") ?: return@mapNotNull null
            val title = text(o["title"]) ?: return@mapNotNull null
            id to title
        }.distinctBy { it.first }

    /** The first `continuationCommand.token` (or older `nextContinuationData`) under [o]. */
    fun tokenIn(o: JsonElement): String? =
        findAll(o, "continuationCommand").firstNotNullOfOrNull { it.str("token") }
            ?: findAll(o, "nextContinuationData").firstNotNullOfOrNull { it.str("continuation") }

    internal fun findAll(element: JsonElement, key: String): List<JsonObject> {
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

    /** The first channel (`UC…`) a browse endpoint under [e] points at. */
    internal fun channelIdIn(e: JsonElement): String? =
        findAll(e, "browseEndpoint").firstNotNullOfOrNull { it.str("browseId")?.takeIf { id -> id.startsWith("UC") } }

    /** `simpleText`, joined `runs`, or a view model's `content`. */
    internal fun text(e: JsonElement?): String? {
        val o = e as? JsonObject ?: return (e as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        o.str("simpleText")?.let { return it }
        o.str("content")?.let { return it }
        val runs = o.arr("runs").mapNotNull { it.obj()?.str("text") }
        return runs.joinToString("").takeIf { it.isNotBlank() }
    }

    internal fun largestThumb(e: JsonElement?): String? =
        (e as? JsonObject)?.arr("thumbnails")?.mapNotNull { it.obj() }
            ?.maxByOrNull { it.str("width")?.toIntOrNull() ?: 0 }?.str("url")?.let(::absolute)

    internal fun largestSource(image: JsonObject): String? =
        image.arr("sources").mapNotNull { it.obj() }
            .maxByOrNull { it.str("width")?.toIntOrNull() ?: 0 }?.str("url")?.let(::absolute)

    /** Channel avatars come protocol-relative. */
    internal fun absolute(url: String) = if (url.startsWith("//")) "https:$url" else url

    internal fun JsonElement.obj(): JsonObject? = this as? JsonObject
    internal fun JsonElement.obj(key: String): JsonObject? = (this as? JsonObject)?.get(key) as? JsonObject
    internal fun JsonObject.arr(key: String): JsonArray = this[key] as? JsonArray ?: JsonArray(emptyList())
    internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
