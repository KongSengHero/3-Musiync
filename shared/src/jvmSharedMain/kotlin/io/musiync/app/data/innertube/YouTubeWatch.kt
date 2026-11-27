package io.musiync.app.data.innertube

import io.musiync.app.data.innertube.YouTubeFeedParser.arr
import io.musiync.app.data.innertube.YouTubeFeedParser.channelIdIn
import io.musiync.app.data.innertube.YouTubeFeedParser.findAll
import io.musiync.app.data.innertube.YouTubeFeedParser.largestThumb
import io.musiync.app.data.innertube.YouTubeFeedParser.obj
import io.musiync.app.data.innertube.YouTubeFeedParser.str
import io.musiync.app.data.innertube.YouTubeFeedParser.text
import io.musiync.app.data.innertube.YouTubeFeedParser.tokenIn
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

data class WatchOwner(
    val channelId: String?,
    val name: String,
    val avatarUrl: String?,
    val subscribersText: String?,
    val verified: Boolean,
)

/** The YouTube playlist a video is being watched from. */
data class WatchPlaylist(
    val playlistId: String?,
    val title: String,
    val owner: String?,
    /** 0-based. */
    val currentIndex: Int,
    val total: Int?,
    val videos: List<FeedVideo>,
)

/** A chapter of the video, from its description's timestamps. */
data class WatchChapter(val title: String, val startMs: Long, val thumbnailUrl: String?)

/** A card in the description's "Music" or "People mentioned" row. */
data class WatchAttribute(val title: String, val subtitle: String?, val imageUrl: String?)

/** One such row: its heading ("Music", "People mentioned") and cards. */
data class WatchAttributeSection(val title: String, val subtitle: String?, val items: List<WatchAttribute>)

/** A link under the channel in the description: Apple Music, Instagram, a website. */
data class WatchLink(val title: String, val url: String, val iconUrl: String?)

/** The channel block at the foot of the description, with its own links. */
data class WatchDescriptionChannel(
    val channelId: String?,
    val name: String,
    val avatarUrl: String?,
    val subscribersText: String?,
    val links: List<WatchLink>,
)

/** A playlist, video or link the channel featured in the description. */
data class WatchDescriptionCard(
    val title: String,
    val subtitle: String?,
    val thumbnailUrl: String?,
    /** The count on a playlist, or a video's length. */
    val badge: String?,
    val videoId: String?,
    val playlistId: String?,
    /** For a plain link card: where it goes. */
    val url: String?,
)

/** What youtube.com's watch page holds besides the picture. */
data class WatchInfo(
    val title: String,
    /** "272M views" */
    val viewsShort: String?,
    /** "272,541,916 views" */
    val viewsFull: String?,
    /** "11 years ago" */
    val dateRelative: String?,
    /** "Nov 7, 2015" */
    val dateFull: String?,
    val likesText: String?,
    val owner: WatchOwner?,
    val subscribed: Boolean?,
    val description: String?,
    val commentsToken: String?,
    val related: List<FeedVideo>,
    val relatedToken: String?,
    val playlist: WatchPlaylist?,
    val chapters: List<WatchChapter> = emptyList(),
    val attributeSections: List<WatchAttributeSection> = emptyList(),
    val descriptionChannel: WatchDescriptionChannel? = null,
    val descriptionCards: List<WatchDescriptionCard> = emptyList(),
)

data class Comment(
    val commentId: String,
    val author: String,
    val avatarUrl: String?,
    val verified: Boolean,
    val isCreator: Boolean,
    val pinnedText: String?,
    val text: String,
    val publishedText: String?,
    val likesText: String?,
    val replyCount: String?,
    val repliesToken: String?,
)

/**
 * Who each of a thread's [replies] answers, by index: the earlier reply it is
 * under, or -1 for the top comment. YouTube lists every reply flat and marks a
 * reply to a reply by opening it with that reply's author ("@name ..."); it is
 * hung under that author's latest reply before it. A mention of the top
 * comment's author, or of nobody who replied earlier, answers the top comment.
 */
fun replyParents(replies: List<Comment>, parentAuthor: String): IntArray {
    val latestBy = HashMap<String, Int>()
    return IntArray(replies.size) { i ->
        val text = replies[i].text.trimStart()
        val parent = latestBy.entries.filter { (author, _) ->
            !author.equals(parentAuthor, ignoreCase = true) &&
                text.startsWith(author, ignoreCase = true) &&
                (text.length == author.length || !text[author.length].let { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' })
        }.maxByOrNull { it.key.length }?.value ?: -1
        latestBy[handle(replies[i].author)] = i
        parent
    }
}

/** How deep each reply sits under the top comment: 1 for a direct reply, 2 for a reply to one of those, and so on. */
fun replyDepths(parents: IntArray): IntArray {
    val depths = IntArray(parents.size)
    parents.forEachIndexed { i, p -> depths[i] = if (p < 0) 1 else depths[p] + 1 }
    return depths
}

private fun handle(author: String) = author.trim().let { if (it.startsWith("@")) it.lowercase() else "@${it.lowercase()}" }

data class CommentsPage(
    /** "176,327" */
    val countText: String?,
    val comments: List<Comment>,
    val continuation: String?,
    /** Top / Newest. */
    val sorts: List<FeedChip>,
)

/** Reads youtube.com's `next` responses: the watch page, its comments, a comment's replies. */
object YouTubeWatchParser {

    fun parse(response: JsonElement): WatchInfo? {
        val primary = findAll(response, "videoPrimaryInfoRenderer").firstOrNull() ?: return null
        val secondary = findAll(response, "videoSecondaryInfoRenderer").firstOrNull()
        val views = primary.obj("viewCount")?.obj("videoViewCountRenderer")
        val ownerView = secondary?.obj("owner")?.obj("videoOwnerRenderer")
        val likes = findAll(primary, "likeButtonViewModel").firstOrNull()
            ?.let { findAll(it, "buttonViewModel").firstOrNull { b -> b.str("iconName") == "LIKE" } ?: findAll(it, "buttonViewModel").firstOrNull() }
            ?.str("title")
        val results = response.obj("contents")?.obj("twoColumnWatchNextResults")
        val related = results?.obj("secondaryResults")?.obj("secondaryResults")
        val relatedVideos = related?.let(::relatedIn).orEmpty()
        val commentsSection = findAll(results ?: response, "itemSectionRenderer")
            .firstOrNull { it.str("sectionIdentifier")?.contains("comment") == true }
        return WatchInfo(
            title = text(primary["title"]) ?: return null,
            viewsShort = text(views?.get("shortViewCount")) ?: text(views?.get("viewCount")),
            viewsFull = text(views?.get("viewCount")),
            dateRelative = text(primary["relativeDateText"]),
            dateFull = text(primary["dateText"]),
            likesText = likes,
            owner = ownerView?.let { o ->
                WatchOwner(
                    channelId = channelIdIn(o["navigationEndpoint"] ?: o),
                    name = text(o["title"]).orEmpty(),
                    avatarUrl = largestThumb(o["thumbnail"]),
                    subscribersText = text(o["subscriberCountText"]),
                    verified = o.arr("badges").isNotEmpty(),
                )
            },
            subscribed = findAll(response, "subscriptionStateEntity").firstNotNullOfOrNull { it.boolOrNull("subscribed") }
                ?: findAll(response, "subscribeButtonRenderer").firstNotNullOfOrNull { it.boolOrNull("subscribed") },
            description = text(secondary?.get("attributedDescription")) ?: text(secondary?.get("description")),
            commentsToken = commentsSection?.let(::tokenIn),
            related = relatedVideos,
            relatedToken = related?.let(::tokenIn),
            playlist = results?.obj("playlist")?.obj("playlist")?.let(::playlist),
            chapters = chapters(response),
            attributeSections = findAll(response, "videoAttributesSectionViewModel").mapNotNull(::attributeSection) +
                findAll(response, "horizontalCardListRenderer").mapNotNull(::cardListSection),
            descriptionChannel = findAll(response, "videoDescriptionInfocardsSectionRenderer").firstOrNull()?.let(::descriptionChannel),
            descriptionCards = findAll(response, "videoDescriptionInfocardsSectionRenderer").firstOrNull()
                ?.arr("infocards").orEmpty().mapNotNull { it.obj("compactInfocardRenderer")?.obj("content")?.let(::descriptionCard) },
        )
    }

    /** "Music · 1 song" and the like: a card list under the description. */
    private fun cardListSection(o: JsonObject): WatchAttributeSection? {
        val header = o.obj("header")?.obj("richListHeaderRenderer")
        val title = text(header?.get("title")) ?: return null
        val items = o.arr("cards").mapNotNull { card ->
            val a = card.obj("videoAttributeViewModel") ?: return@mapNotNull null
            WatchAttribute(
                title = a.str("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null,
                subtitle = a.str("subtitle")?.takeIf { it.isNotBlank() },
                imageUrl = a.obj("image")?.arr("sources")?.firstOrNull()?.obj()?.str("url"),
            )
        }
        if (items.isEmpty()) return null
        return WatchAttributeSection(title, text(header?.get("subtitle")), items)
    }

    private fun descriptionChannel(o: JsonObject): WatchDescriptionChannel? {
        val name = text(o["sectionTitle"]) ?: return null
        val links = o.arr("creatorCustomUrlButtons").mapNotNull { b ->
            val vm = b.obj("buttonViewModel") ?: return@mapNotNull null
            val url = vm.obj("onTap")?.obj("innertubeCommand")?.obj("urlEndpoint")?.str("url") ?: return@mapNotNull null
            WatchLink(vm.str("title") ?: return@mapNotNull null, unwrapRedirect(url), vm.obj("iconImage")?.str("url"))
        }
        return WatchDescriptionChannel(
            channelId = o["channelEndpoint"]?.let(::channelIdIn),
            name = name,
            avatarUrl = largestThumb(o["channelAvatar"]),
            subscribersText = text(o["sectionSubtitle"]),
            links = links,
        )
    }

    private fun descriptionCard(content: JsonObject): WatchDescriptionCard? {
        content.obj("structuredDescriptionVideoLockupRenderer")?.let { v ->
            val watch = v.obj("navigationEndpoint")?.obj("watchEndpoint")
            return WatchDescriptionCard(
                title = text(v["title"]) ?: return null,
                subtitle = listOfNotNull(text(v["shortBylineText"]), text(v["metadataDetails"])).joinToString("\n").ifBlank { null },
                thumbnailUrl = largestThumb(v["thumbnail"]),
                badge = text(v["lengthText"]),
                videoId = watch?.str("videoId") ?: return null,
                playlistId = null,
                url = null,
            )
        }
        content.obj("structuredDescriptionPlaylistLockupRenderer")?.let { pl ->
            val watch = pl.obj("navigationEndpoint")?.obj("watchEndpoint")
            return WatchDescriptionCard(
                title = text(pl["title"]) ?: return null,
                subtitle = text(pl["shortBylineText"]),
                thumbnailUrl = largestThumb(pl["thumbnail"]),
                badge = text(pl["videoCountShortText"]),
                videoId = watch?.str("videoId"),
                playlistId = watch?.str("playlistId") ?: return null,
                url = null,
            )
        }
        content.obj("mediaLockupRenderer")?.let { m ->
            return WatchDescriptionCard(
                title = text(m["title"]) ?: return null,
                subtitle = text(m["subtitle"]),
                thumbnailUrl = largestThumb(m["thumbnailDetails"]),
                badge = null,
                videoId = null,
                playlistId = null,
                url = m.obj("endpoint")?.obj("urlEndpoint")?.str("url")?.let(::unwrapRedirect) ?: return null,
            )
        }
        return null
    }

    /** youtube.com/redirect?...&q=<real url> as the real url. */
    internal fun unwrapRedirect(url: String): String {
        if (!url.contains("youtube.com/redirect")) return url
        val q = url.substringAfter("?").split("&").firstOrNull { it.startsWith("q=") }?.removePrefix("q=") ?: return url
        return java.net.URLDecoder.decode(q, "UTF-8")
    }

    /** The description's chapters: the marker list, else the player bar's chapter markers. */
    internal fun chapters(response: JsonElement): List<WatchChapter> {
        val listed = findAll(response, "macroMarkersListItemRenderer").mapNotNull { m ->
            val title = text(m["title"]) ?: return@mapNotNull null
            val start = findAll(m, "watchEndpoint").firstNotNullOfOrNull { (it["startTimeSeconds"] as? JsonPrimitive)?.intOrNull }
                ?: text(m["timeDescription"])?.let(::clockMs)?.let { (it / 1000).toInt() }
                ?: return@mapNotNull null
            WatchChapter(title, start * 1000L, largestThumb(m["thumbnail"]))
        }
        if (listed.isNotEmpty()) return listed.distinctBy { it.startMs }
        return findAll(response, "chapterRenderer").mapNotNull { c ->
            WatchChapter(
                title = text(c["title"]) ?: return@mapNotNull null,
                startMs = (c["timeRangeStartMillis"] as? JsonPrimitive)?.content?.toLongOrNull() ?: return@mapNotNull null,
                thumbnailUrl = largestThumb(c["thumbnail"]),
            )
        }.distinctBy { it.startMs }
    }

    private fun attributeSection(o: JsonObject): WatchAttributeSection? {
        val items = findAll(o, "videoAttributeViewModel").mapNotNull { a ->
            WatchAttribute(
                title = a.str("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null,
                subtitle = a.str("subtitle")?.takeIf { it.isNotBlank() },
                imageUrl = a.obj("image")?.arr("sources")?.firstOrNull()?.obj()?.str("url"),
            )
        }
        if (items.isEmpty()) return null
        return WatchAttributeSection(o.str("headerTitle") ?: return null, o.str("headerSubtitle"), items)
    }

    /** "1:02:03" or "0:29" as milliseconds. */
    private fun clockMs(clock: String): Long? {
        val parts = clock.trim().split(':').map { it.toLongOrNull() ?: return null }
        return parts.fold(0L) { total, part -> total * 60 + part } * 1000
    }

    private fun playlist(o: JsonObject): WatchPlaylist = WatchPlaylist(
        playlistId = o.str("playlistId"),
        title = text(o["title"]) ?: text(o["titleText"]).orEmpty(),
        owner = text(o["shortBylineText"]) ?: text(o["ownerName"]),
        currentIndex = (o["currentIndex"] as? JsonPrimitive)?.intOrNull ?: 0,
        total = (o["totalVideos"] as? JsonPrimitive)?.intOrNull,
        videos = o.arr("contents").mapNotNull { it.obj("playlistPanelVideoRenderer")?.let(YouTubeFeedParser::fromVideoRenderer) },
    )

    /** A page of comments, or of a comment's replies. */
    /**
     * Related videos anywhere under [node]: straight in the list, or inside the
     * section the "All / From the channel / Related" chips wrap them in.
     */
    private fun relatedIn(node: JsonElement): List<FeedVideo> =
        (findAll(node, "lockupViewModel").mapNotNull(YouTubeFeedParser::fromLockup) +
            findAll(node, "compactVideoRenderer").mapNotNull(YouTubeFeedParser::fromVideoRenderer))
            .distinctBy { it.videoId }

    /** A further page of related videos, from [WatchInfo.relatedToken] or the last page's token. */
    fun relatedMore(response: JsonElement): Pair<List<FeedVideo>, String?> =
        relatedIn(response) to tokenIn(response)

    fun comments(response: JsonElement): CommentsPage {
        val payloads = findAll(response, "commentEntityPayload")
            .associateBy { it.obj("properties")?.str("commentId") }
        val threads = findAll(response, "commentThreadRenderer")
        val replyTokens = threads.mapNotNull { it["replies"]?.let(::tokenIn) }.toSet()
        val views: List<Pair<JsonObject, String?>> = if (threads.isNotEmpty()) {
            threads.mapNotNull { thread ->
                val view = findAll(thread["commentViewModel"] ?: return@mapNotNull null, "commentViewModel")
                    .firstOrNull { it.str("commentId") != null } ?: return@mapNotNull null
                view to thread["replies"]?.let(::tokenIn)
            }
        } else {
            findAll(response, "commentViewModel").filter { it.str("commentId") != null }.map { it to null }
        }
        val comments = views.mapNotNull { (view, replies) ->
            val id = view.str("commentId") ?: return@mapNotNull null
            val payload = payloads[id] ?: return@mapNotNull null
            val properties = payload.obj("properties")
            val author = payload.obj("author")
            val toolbar = payload.obj("toolbar")
            Comment(
                commentId = id,
                author = author?.str("displayName").orEmpty(),
                avatarUrl = author?.str("avatarThumbnailUrl"),
                verified = author?.boolOrNull("isVerified") == true,
                isCreator = author?.boolOrNull("isCreator") == true,
                pinnedText = view.str("pinnedText"),
                text = text(properties?.get("content")).orEmpty(),
                publishedText = properties?.str("publishedTime"),
                likesText = toolbar?.str("likeCountNotliked")?.takeIf { it.isNotBlank() },
                replyCount = toolbar?.str("replyCount")?.takeIf { it.isNotBlank() && it != "0" },
                repliesToken = replies,
            )
        }
        val sorts = findAll(response, "sortFilterSubMenuRenderer").firstOrNull()?.arr("subMenuItems").orEmpty().mapNotNull { item ->
            val o = item.obj() ?: return@mapNotNull null
            FeedChip(o.str("title") ?: return@mapNotNull null, tokenIn(o), o.boolOrNull("selected") == true)
        }
        val sortTokens = sorts.mapNotNull { it.token }.toSet()
        val next = findAll(response, "continuationItemRenderer")
            .mapNotNull(::tokenIn)
            .lastOrNull { it !in replyTokens && it !in sortTokens }
        return CommentsPage(
            countText = findAll(response, "commentsHeaderRenderer").firstOrNull()
                ?.let { h -> h.obj("countText")?.arr("runs")?.firstOrNull()?.obj()?.str("text") ?: text(h["countText"]) },
            comments = comments,
            continuation = next,
            sorts = sorts,
        )
    }

    private fun JsonObject.boolOrNull(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
}
