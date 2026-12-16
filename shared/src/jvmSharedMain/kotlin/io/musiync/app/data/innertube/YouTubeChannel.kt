package io.musiync.app.data.innertube

import io.musiync.app.data.innertube.YouTubeFeedParser.arr
import io.musiync.app.data.innertube.YouTubeFeedParser.findAll
import io.musiync.app.data.innertube.YouTubeFeedParser.largestSource
import io.musiync.app.data.innertube.YouTubeFeedParser.largestThumb
import io.musiync.app.data.innertube.YouTubeFeedParser.obj
import io.musiync.app.data.innertube.YouTubeFeedParser.str
import io.musiync.app.data.innertube.YouTubeFeedParser.text
import io.musiync.app.data.innertube.YouTubeFeedParser.tokenIn
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** The top of a youtube.com channel page. */
data class ChannelHeader(
    val title: String,
    val verified: Boolean,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val handle: String?,
    /** "6.8M subscribers", "152 videos" — whatever the second line holds. */
    val stats: List<String>,
    val description: String?,
    /** "thefatrat.ffm.to/unity10th and 10 more links" */
    val links: String?,
    /** Null when the page does not say (signed out). */
    val subscribed: Boolean?,
)

/** One of the page's tabs: Home, Videos, Shorts, Live, Releases, Playlists, Posts… */
data class ChannelTab(val title: String, val params: String?, val selected: Boolean)

sealed interface ChannelItem {
    data class Video(val video: FeedVideo) : ChannelItem
    data class Short(val videoId: String, val title: String, val viewsText: String?, val thumbnailUrl: String?) : ChannelItem
    data class Playlist(
        val playlistId: String,
        val title: String,
        val subtitle: String,
        val thumbnailUrl: String?,
        /** The cover's badge: "23 videos", "10 songs". */
        val countText: String?,
        val isAlbum: Boolean,
        /** The owner's avatar, when YouTube sends one (signed in, mostly). */
        val ownerAvatarUrl: String? = null,
        /** The first video's title, when the search card previews it. */
        val firstVideoTitle: String? = null,
    ) : ChannelItem
    data class Channel(
        val channelId: String,
        val title: String,
        val handle: String?,
        val subscribersText: String?,
        val avatarUrl: String?,
    ) : ChannelItem
    data class Post(
        val text: String,
        val publishedText: String?,
        val likesText: String?,
        val imageUrl: String?,
        val authorName: String? = null,
        val authorAvatarUrl: String? = null,
        /** "183": the count on the comment button. */
        val commentsText: String? = null,
    ) : ChannelItem
}

/** A shelf on the Home tab, with its heading; a null title for the featured video. */
data class ChannelSection(val title: String?, val subtitle: String?, val items: List<ChannelItem>)

data class ChannelPage(
    /** Only on the first page of a channel, not on a tab's continuation. */
    val header: ChannelHeader?,
    val tabs: List<ChannelTab>,
    /** The Home tab's shelves. */
    val sections: List<ChannelSection>,
    /** Every other tab's grid or list, and a continuation's next rows. */
    val items: List<ChannelItem>,
    /** Latest / Popular / Oldest. */
    val chips: List<FeedChip>,
    val continuation: String?,
    /** Video id to its list section's heading, e.g. history's "Today", "Monday", "Dec 8". */
    val sectionOf: Map<String, String> = emptyMap(),
)

/**
 * Reads a youtube.com channel page or one of its tabs. Tolerant in the same
 * way as [YouTubeFeedParser]: shelves and items are found by walking the
 * whole response, so a moved wrapper does not lose them.
 */
object YouTubeChannelParser {

    /** Shelves are cut out of the walk and read on their own; these hold them. */
    private val SHELVES = setOf("shelfRenderer", "reelShelfRenderer", "richShelfRenderer")

    fun parse(response: JsonElement): ChannelPage {
        val sections = mutableListOf<ChannelSection>()
        val items = mutableListOf<ChannelItem>()
        val chips = mutableListOf<FeedChip>()
        var continuation: String? = null
        val seen = HashSet<String>()
        val sectionOf = HashMap<String, String>()

        fun add(into: MutableList<ChannelItem>, item: ChannelItem?) {
            if (item != null && seen.add(keyOf(item))) into += item
        }

        fun collect(element: JsonElement, into: MutableList<ChannelItem>, topLevel: Boolean) {
            when (element) {
                is JsonArray -> element.forEach { collect(it, into, topLevel) }
                is JsonObject -> for ((key, value) in element) {
                    if (value !is JsonObject && value !is JsonArray) continue
                    val o = value as? JsonObject
                    when {
                        key in SHELVES && topLevel && o != null -> {
                            val shelfItems = mutableListOf<ChannelItem>()
                            collect(o, shelfItems, topLevel = false)
                            if (shelfItems.isNotEmpty()) {
                                sections += ChannelSection(text(o["title"]), text(o["subtitle"]), shelfItems)
                            }
                        }
                        // A titled list section (history's days): walk it as usual, remember the title.
                        key == "itemSectionRenderer" && topLevel && o != null && sectionTitle(o) != null -> {
                            val title = sectionTitle(o)!!
                            val before = into.size
                            collect(o, into, topLevel)
                            into.drop(before).filterIsInstance<ChannelItem.Video>()
                                .forEach { sectionOf[it.video.videoId] = title }
                        }
                        key == "channelVideoPlayerRenderer" && topLevel && o != null -> {
                            val featured = featuredVideo(o)
                            if (featured != null && seen.add(featured.videoId)) {
                                sections += ChannelSection(null, null, listOf(ChannelItem.Video(featured)))
                            }
                        }
                        key == "videoRenderer" || key == "gridVideoRenderer" ->
                            add(into, o?.let(YouTubeFeedParser::fromVideoRenderer)?.let(ChannelItem::Video))
                        key == "lockupViewModel" -> add(into, o?.let(::fromLockup))
                        key == "shortsLockupViewModel" || key == "reelItemRenderer" -> add(into, o?.let(::short))
                        key == "gridChannelRenderer" || key == "channelRenderer" -> add(into, o?.let(::channel))
                        // Search's card for the channel itself, at the top of the results.
                        key == "officialCardViewModel" -> add(into, o?.let(::officialCard))
                        key == "playlistVideoRenderer" ->
                            add(into, o?.let(YouTubeFeedParser::fromVideoRenderer)?.let(ChannelItem::Video))
                        key == "gridPlaylistRenderer" || key == "playlistRenderer" -> add(into, o?.let(::oldPlaylist))
                        key == "backstagePostRenderer" -> add(into, o?.let(::post))
                        key == "chipViewModel" -> o?.let(::chip)?.let(chips::add)
                        key == "chipCloudChipRenderer" -> o?.let { c ->
                            text(c["text"])?.let { chips += FeedChip(it, tokenIn(c), c.bool("isSelected")) }
                        }
                        key == "continuationItemRenderer" -> o?.let { tokenIn(it) }?.let { continuation = it }
                        else -> collect(value, into, topLevel)
                    }
                }
                else -> Unit
            }
        }

        val root = response as? JsonObject
        // The page's own header is read by [header]; a grid's header (the sort chips) is walked.
        collect(root?.let { JsonObject(it - "header") } ?: response, items, topLevel = true)
        return ChannelPage(
            header = root?.let(::header),
            tabs = root?.let(::tabs).orEmpty(),
            sections = sections,
            items = items,
            chips = chips,
            continuation = continuation,
            sectionOf = sectionOf,
        )
    }

    /** An `itemSectionRenderer`'s own heading, not one of a shelf inside it. */
    private fun sectionTitle(section: JsonObject): String? {
        val header = section["header"] ?: return null
        return findAll(header, "itemSectionHeaderRenderer").firstNotNullOfOrNull { text(it["title"]) }
            ?: findAll(header, "sectionHeaderViewModel").firstNotNullOfOrNull { text(it["headline"]) }
    }

    private fun keyOf(item: ChannelItem): String = when (item) {
        is ChannelItem.Video -> item.video.videoId
        is ChannelItem.Short -> "short:" + item.videoId
        is ChannelItem.Playlist -> "list:" + item.playlistId
        is ChannelItem.Channel -> "channel:" + item.channelId
        is ChannelItem.Post -> "post:" + item.text.hashCode() + ":" + item.publishedText
    }

    private fun header(root: JsonObject): ChannelHeader? {
        val subscribed = findAll(root, "subscriptionStateEntity").firstNotNullOfOrNull { it.boolOrNull("subscribed") }
            ?: findAll(root, "subscribeButtonRenderer").firstNotNullOfOrNull { it.boolOrNull("subscribed") }
        val view = findAll(root["header"] ?: return null, "pageHeaderViewModel").firstOrNull()
        if (view != null) {
            val title = view.obj("title")?.obj("dynamicTextViewModel")?.get("text")
            val rows = findAll(view.obj("metadata") ?: JsonObject(emptyMap()), "contentMetadataViewModel")
                .firstOrNull()?.arr("metadataRows").orEmpty()
                .map { row -> row.obj()?.arr("metadataParts").orEmpty().mapNotNull { text(it.obj()?.get("text")) } }
            val handleRow = rows.firstOrNull { r -> r.any { it.startsWith("@") } }
            return ChannelHeader(
                title = text(title) ?: return null,
                verified = title.toString().let { "CHECK_CIRCLE" in it || "AUDIO_BADGE" in it || "OFFICIAL_ARTIST" in it },
                avatarUrl = (
                    findAll(view.obj("image") ?: JsonObject(emptyMap()), "avatarViewModel").firstOrNull()
                        ?: findAll(view.obj("metadata") ?: JsonObject(emptyMap()), "avatarViewModel").firstOrNull()
                    )?.obj("image")?.let(::largestSource),
                bannerUrl = view.obj("banner")?.obj("imageBannerViewModel")?.obj("image")?.let(::largestSource),
                handle = handleRow?.firstOrNull { it.startsWith("@") },
                stats = rows.filterNot { it === handleRow }.flatten() + handleRow.orEmpty().filterNot { it.startsWith("@") },
                description = findAll(view.obj("description") ?: JsonObject(emptyMap()), "descriptionPreviewViewModel")
                    .firstOrNull()?.let { text(it["description"]) },
                links = view.obj("attribution")?.obj("attributionViewModel")?.let { a ->
                    listOfNotNull(text(a["text"])?.trim(), text(a["suffix"])?.trim()).joinToString(" ").takeIf { it.isNotBlank() }
                },
                subscribed = subscribed,
            )
        }
        // The older header, still served to some clients.
        val c4 = findAll(root["header"]!!, "c4TabbedHeaderRenderer").firstOrNull() ?: return null
        return ChannelHeader(
            title = c4.str("title") ?: text(c4["title"]) ?: return null,
            verified = c4.arr("badges").isNotEmpty(),
            avatarUrl = largestThumb(c4["avatar"]),
            bannerUrl = largestThumb(c4["banner"]),
            handle = text(c4["channelHandleText"]),
            stats = listOfNotNull(text(c4["subscriberCountText"]), text(c4["videosCountText"])),
            description = null,
            links = null,
            subscribed = subscribed,
        )
    }

    private fun tabs(root: JsonObject): List<ChannelTab> =
        findAll(root["contents"] ?: return emptyList(), "tabRenderer").mapNotNull { t ->
            val title = t.str("title") ?: return@mapNotNull null
            // Search and Store are not pages of videos.
            if (title.equals("Search", true) || title.equals("Store", true)) return@mapNotNull null
            ChannelTab(title, t.obj("endpoint")?.obj("browseEndpoint")?.str("params"), t.bool("selected"))
        }

    private fun featuredVideo(o: JsonObject): FeedVideo? {
        val id = o.str("videoId") ?: return null
        return FeedVideo(
            videoId = id,
            title = text(o["title"]) ?: return null,
            channel = "",
            channelAvatarUrl = null,
            thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
            durationText = null,
            viewsText = text(o["viewCountText"]),
            publishedText = text(o["publishedTimeText"]),
            isLive = false,
        )
    }

    private fun fromLockup(o: JsonObject): ChannelItem? {
        val type = o.str("contentType")
        if (type == null || type == "LOCKUP_CONTENT_TYPE_VIDEO") {
            return YouTubeFeedParser.fromLockup(o)?.let(ChannelItem::Video)
        }
        val id = o.str("contentId") ?: return null
        val meta = o.obj("metadata")?.obj("lockupMetadataViewModel") ?: return null
        // Row one is "Owner · Playlist"; later rows preview the first video,
        // which the card shows in its box instead.
        val rows = findAll(meta.obj("metadata") ?: JsonObject(emptyMap()), "contentMetadataViewModel")
            .firstOrNull()?.arr("metadataRows").orEmpty()
            .map { row -> row.obj()?.arr("metadataParts").orEmpty().mapNotNull { text(it.obj()?.get("text")) } }
        val subtitle = rows.firstOrNull().orEmpty().joinToString(" · ")
        val image = o.obj("contentImage")
        return ChannelItem.Playlist(
            playlistId = id,
            title = text(meta["title"]) ?: return null,
            subtitle = subtitle,
            thumbnailUrl = findAll(image ?: JsonObject(emptyMap()), "thumbnailViewModel").firstOrNull()
                ?.obj("image")?.let(::largestSource),
            countText = findAll(image ?: JsonObject(emptyMap()), "thumbnailBadgeViewModel")
                .firstNotNullOfOrNull { text(it["text"]) },
            isAlbum = type.contains("ALBUM"),
            ownerAvatarUrl = findAll(o, "avatarViewModel").firstOrNull()?.obj("image")?.let(::largestSource),
            firstVideoTitle = rows.drop(1).flatten().firstOrNull(),
        )
    }

    private fun short(o: JsonObject): ChannelItem? {
        val id = findAll(o, "reelWatchEndpoint").firstNotNullOfOrNull { it.str("videoId") }
            ?: o.str("videoId") ?: return null
        val overlay = o.obj("overlayMetadata")
        return ChannelItem.Short(
            videoId = id,
            title = text(overlay?.get("primaryText")) ?: text(o["headline"]).orEmpty(),
            viewsText = text(overlay?.get("secondaryText")) ?: text(o["viewCountText"]),
            thumbnailUrl = findAll(o, "thumbnailViewModel").firstOrNull()?.obj("image")?.let(::largestSource)
                ?: largestThumb(o["thumbnail"]) ?: "https://i.ytimg.com/vi/$id/frame0.jpg",
        )
    }

    private fun channel(o: JsonObject): ChannelItem? {
        val id = o.str("channelId") ?: return null
        // Newer responses put the @handle where the subscriber count was, and the count in videoCountText.
        val second = text(o["subscriberCountText"])
        val third = text(o["videoCountText"])
        val handle = listOfNotNull(second, third).firstOrNull { it.startsWith("@") }
        return ChannelItem.Channel(
            channelId = id,
            title = text(o["title"]) ?: return null,
            handle = handle,
            subscribersText = listOfNotNull(second, third).firstOrNull { !it.startsWith("@") && "subscriber" in it },
            avatarUrl = largestThumb(o["thumbnail"]),
        )
    }

    private fun officialCard(o: JsonObject): ChannelItem? {
        val head = findAll(o["header"] ?: return null, "pageHeaderViewModel").firstOrNull() ?: return null
        val parts = findAll(head, "contentMetadataViewModel").firstOrNull()?.arr("metadataRows").orEmpty()
            .flatMap { row -> row.obj()?.arr("metadataParts").orEmpty().mapNotNull { text(it.obj()?.get("text")) } }
        return ChannelItem.Channel(
            channelId = YouTubeFeedParser.channelIdIn(head.obj("title") ?: head) ?: return null,
            title = text(head.obj("title")?.obj("dynamicTextViewModel")?.get("text")) ?: return null,
            handle = parts.firstOrNull { it.startsWith("@") },
            subscribersText = parts.firstOrNull { "subscriber" in it },
            avatarUrl = findAll(head.obj("image") ?: JsonObject(emptyMap()), "image").firstOrNull()?.let(::largestSource),
        )
    }

    private fun oldPlaylist(o: JsonObject): ChannelItem? = ChannelItem.Playlist(
        playlistId = o.str("playlistId") ?: return null,
        title = text(o["title"]) ?: return null,
        subtitle = text(o["shortBylineText"]).orEmpty(),
        thumbnailUrl = largestThumb(o["thumbnail"]) ?: findAll(o, "thumbnails").firstOrNull()?.let { largestThumb(it) },
        countText = text(o["videoCountShortText"]) ?: text(o["videoCountText"]),
        isAlbum = false,
    )

    private fun post(o: JsonObject): ChannelItem? = ChannelItem.Post(
        text = text(o["contentText"]) ?: return null,
        publishedText = text(o["publishedTimeText"]),
        likesText = text(o["voteCount"]),
        imageUrl = findAll(o["backstageAttachment"] ?: JsonObject(emptyMap()), "backstageImageRenderer")
            .firstOrNull()?.let { largestThumb(it["image"]) },
        authorName = text(o["authorText"]),
        authorAvatarUrl = largestThumb(o["authorThumbnail"]),
        commentsText = findAll(o["actionButtons"] ?: JsonObject(emptyMap()), "replyButton").firstOrNull()
            ?.let { findAll(it, "buttonRenderer").firstOrNull() ?: it }?.let { text(it["text"]) },
    )

    private fun chip(o: JsonObject): FeedChip? {
        val title = o.str("text") ?: text(o["text"]) ?: return null
        return FeedChip(title, tokenIn(o), o.bool("selected"))
    }

    private fun JsonObject.bool(key: String): Boolean = boolOrNull(key) == true
    private fun JsonObject.boolOrNull(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
}
