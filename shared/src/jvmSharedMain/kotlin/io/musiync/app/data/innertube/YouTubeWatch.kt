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
 * Which of a thread's [replies] answer another reply rather than the top
 * comment, by index. YouTube lists every reply flat and marks a reply to a
 * reply by opening it with that reply's author ("@name ..."); those are drawn
 * one level further in. A reply to one of those stays at that same level, so
 * a thread is never more than two levels deep.
 */
fun nestedReplies(replies: List<Comment>, parentAuthor: String): Set<Int> {
    val out = HashSet<Int>()
    val seen = HashSet<String>()
    replies.forEachIndexed { i, reply ->
        val text = reply.text.trimStart()
        val mentioned = seen.firstOrNull { author ->
            author.isNotBlank() && !author.equals(parentAuthor, ignoreCase = true) &&
                text.startsWith(author, ignoreCase = true) &&
                (text.length == author.length || !text[author.length].let { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' })
        }
        if (mentioned != null) out += i
        seen += reply.author.trim().let { if (it.startsWith("@")) it else "@$it" }
    }
    return out
}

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
            attributeSections = findAll(response, "videoAttributesSectionViewModel").mapNotNull(::attributeSection),
        )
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
