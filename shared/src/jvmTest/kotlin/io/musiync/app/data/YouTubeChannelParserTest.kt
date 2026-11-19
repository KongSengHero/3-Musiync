package io.musiync.app.data

import io.musiync.app.data.innertube.ChannelItem
import io.musiync.app.data.innertube.ChannelPage
import io.musiync.app.data.innertube.YouTubeChannelParser
import kotlinx.serialization.json.Json
import java.util.zip.GZIPInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Against real youtube.com responses for one public channel (Trap Nation),
 * captured signed out on 2026-11-18 — so these break when YouTube's shapes
 * move away from what the parser reads, which is the point.
 */
class YouTubeChannelParserTest {
    private fun page(name: String): ChannelPage {
        val file = if (name.startsWith("search")) name else "channel_$name"
        val stream = javaClass.getResourceAsStream("/youtube/$file.json.gz")!!
        val json = GZIPInputStream(stream).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return YouTubeChannelParser.parse(Json.parseToJsonElement(json))
    }

    @Test fun readsTheHeader() {
        val header = assertNotNull(page("home").header)
        assertEquals("Trap Nation", header.title)
        assertTrue(header.verified)
        assertEquals("@TrapNation", header.handle)
        assertTrue(header.stats.any { "subscribers" in it }, header.stats.toString())
        assertTrue(header.stats.any { "videos" in it }, header.stats.toString())
        assertTrue(header.bannerUrl!!.startsWith("https://"))
        assertTrue(header.avatarUrl!!.startsWith("https://"))
        assertTrue(header.description!!.isNotBlank())
        assertTrue(header.links!!.contains("more links"))
        // Signed out, the page doesn't say.
        assertNull(header.subscribed)
    }

    @Test fun readsTheTabsWithoutSearch() {
        val tabs = page("home").tabs
        assertEquals(listOf("Home", "Videos", "Shorts", "Playlists", "Posts"), tabs.map { it.title })
        assertTrue(tabs.first().selected)
        assertTrue(tabs.all { it.params != null })
    }

    @Test fun homeIsShelvesWithTheirOwnItems() {
        val home = page("home")
        val titled = home.sections.filter { it.title != null }
        assertTrue(titled.size >= 4, home.sections.map { it.title }.toString())
        assertTrue(titled.any { it.title == "Videos" && it.items.all { i -> i is ChannelItem.Video } })
        assertTrue(titled.any { it.items.isNotEmpty() && it.items.all { i -> i is ChannelItem.Channel } })
        assertTrue(titled.any { it.subtitle != null })
        // The featured video leads, untitled.
        assertNull(home.sections.first().title)
    }

    @Test fun videosTabIsVideosWithSortChipsAndMore() {
        val videos = page("videos")
        assertTrue(videos.items.size >= 20)
        val first = (videos.items.first() as ChannelItem.Video).video
        assertTrue(first.title.isNotBlank())
        assertTrue(first.viewsText!!.contains("views"), first.viewsText)
        assertNotNull(first.publishedText)
        assertNotNull(first.durationText, first.toString())
        assertTrue(videos.items.any { (it as ChannelItem.Video).video.isMusic })
        // No channel row on the channel's own page.
        assertEquals("", first.channel)
        assertEquals(listOf("Latest", "Popular", "Oldest"), videos.chips.map { it.title })
        assertTrue(videos.chips.drop(1).all { it.token != null })
        assertNotNull(videos.continuation)
    }

    @Test fun shortsTabIsShorts() {
        val shorts = page("shorts").items.filterIsInstance<ChannelItem.Short>()
        assertTrue(shorts.size >= 20)
        assertTrue(shorts.first().viewsText!!.contains("views"))
        assertTrue(shorts.first().title.isNotBlank())
    }

    @Test fun playlistsTabIsPlaylistsWithCounts() {
        val lists = page("playlists").items.filterIsInstance<ChannelItem.Playlist>()
        assertTrue(lists.size >= 10)
        assertTrue(lists.first().countText!!.contains("videos"))
        assertTrue(lists.first().subtitle.contains("Playlist"))
    }

    @Test fun postsTabIsPosts() {
        val posts = page("posts").items.filterIsInstance<ChannelItem.Post>()
        assertTrue(posts.size >= 5)
        assertTrue(posts.first().text.isNotBlank())
        assertNotNull(posts.first().likesText)
        assertNotNull(posts.first().authorName)
        assertNotNull(posts.first().authorAvatarUrl)
        assertNotNull(posts.first().commentsText)
    }

    @Test fun searchLeadsWithTheChannelAndVideosHaveAvatars() {
        val all = page("search_all")
        val channel = all.items.first() as ChannelItem.Channel
        assertEquals("TheFatRat", channel.title)
        assertEquals("UCa_UMppcMsHIzb5LDx1u9zQ", channel.channelId)
        assertEquals("@TheFatRat", channel.handle)
        assertTrue(channel.subscribersText!!.contains("subscribers"))
        assertNotNull(channel.avatarUrl)
        val videos = all.items.filterIsInstance<ChannelItem.Video>().map { it.video }
        assertTrue(videos.size >= 10)
        assertTrue(videos.all { it.channelAvatarUrl != null && it.channelId != null }, videos.first().toString())
        assertTrue(all.items.any { it is ChannelItem.Playlist })
        assertNotNull(all.continuation)
        val onlyVideos = page("search_videos").items
        assertTrue(onlyVideos.size >= 15 && onlyVideos.all { it is ChannelItem.Video })
    }
}
