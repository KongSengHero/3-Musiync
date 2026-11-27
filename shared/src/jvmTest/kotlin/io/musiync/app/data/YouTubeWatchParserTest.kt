package io.musiync.app.data

import io.musiync.app.data.innertube.YouTubeWatchParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.util.zip.GZIPInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Against real youtube.com `next` responses for TheFatRat - Monody, captured signed out on 2026-11-19. */
class YouTubeWatchParserTest {
    private fun json(name: String): JsonElement {
        val stream = javaClass.getResourceAsStream("/youtube/watch_$name.json.gz")!!
        return Json.parseToJsonElement(GZIPInputStream(stream).bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    @Test fun readsTheWatchPage() {
        val info = assertNotNull(YouTubeWatchParser.parse(json("next")))
        assertEquals("TheFatRat - Monody (feat. Laura Brehm)", info.title)
        assertEquals("272M views", info.viewsShort)
        assertEquals("272,541,916 views", info.viewsFull)
        assertEquals("Nov 7, 2015", info.dateFull)
        assertEquals("11 years ago", info.dateRelative)
        assertEquals("3.3M", info.likesText)
        val owner = assertNotNull(info.owner)
        assertEquals("TheFatRat", owner.name)
        assertEquals("UCa_UMppcMsHIzb5LDx1u9zQ", owner.channelId)
        assertEquals("6.8M subscribers", owner.subscribersText)
        assertTrue(owner.verified)
        assertNotNull(owner.avatarUrl)
        assertTrue(info.description!!.startsWith("My new song"))
        assertNotNull(info.commentsToken)
        assertTrue(info.related.size >= 15, info.related.size.toString())
        val playlist = assertNotNull(info.playlist)
        assertEquals("TheFatRat - All Music", playlist.title)
        assertEquals(93, playlist.total)
        assertEquals(57, playlist.currentIndex)
        assertTrue(playlist.videos.size > 50)
        assertTrue(playlist.videos.first().durationText != null)
    }

    @Test fun readsCommentsWithSortsAndReplies() {
        val page = YouTubeWatchParser.comments(json("comments"))
        assertEquals("176,327", page.countText)
        assertEquals(20, page.comments.size)
        val pinned = page.comments.first()
        assertEquals("Pinned by @TheFatRat", pinned.pinnedText)
        assertEquals("@TheFatRat", pinned.author)
        assertTrue(pinned.isCreator && pinned.verified)
        assertEquals("124K", pinned.likesText)
        assertEquals("836", pinned.replyCount)
        assertNotNull(pinned.repliesToken)
        assertTrue(pinned.publishedText!!.contains("ago"))
        assertEquals(listOf("Top", "Newest"), page.sorts.map { it.title })
        assertNotNull(page.continuation)
        assertTrue(page.continuation !in page.comments.mapNotNull { it.repliesToken })
    }

    @Test fun readsReplies() {
        val page = YouTubeWatchParser.comments(json("replies"))
        assertTrue(page.comments.size >= 5)
        assertTrue(page.comments.all { it.text.isNotBlank() && it.repliesToken == null })
    }

    @Test fun readsChaptersAndMentions() {
        val json = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"engagementPanels":[{"macroMarkersListItemRenderer":{"title":{"simpleText":"The trap"},"timeDescription":{"simpleText":"0:00"}}},
              {"macroMarkersListItemRenderer":{"title":{"simpleText":"Rules"},"timeDescription":{"simpleText":"1:02:03"},
               "onTap":{"watchEndpoint":{"startTimeSeconds":3723}}}}]}""",
        )
        val chapters = YouTubeWatchParser.chapters(json)
        assertEquals(listOf(0L, 3_723_000L), chapters.map { it.startMs })
        assertEquals("Rules", chapters[1].title)
        val info = assertNotNull(YouTubeWatchParser.parse(json("next")))
        assertTrue(info.attributeSections.any { it.title == "People mentioned" && it.items.isNotEmpty() })
    }

    @Test fun readsTheDescriptionsChannelCardsAndMusic() {
        val info = assertNotNull(YouTubeWatchParser.parse(json("next")))
        val channel = assertNotNull(info.descriptionChannel)
        assertEquals("TheFatRat", channel.name)
        assertEquals("6.8M subscribers", channel.subscribersText)
        assertEquals("UCa_UMppcMsHIzb5LDx1u9zQ", channel.channelId)
        val apple = channel.links.first { it.title == "Apple Music" }
        assertEquals("https://music.apple.com/artist/thefatrat/395664545", apple.url)
        assertEquals(4, info.descriptionCards.size)
        val allMusic = info.descriptionCards.first { it.title == "TheFatRat - All Music" }
        assertEquals("PL37UZ2QfPUvyeqqNi4m_byAjAbSHBIosW", allMusic.playlistId)
        assertEquals("93", allMusic.badge)
        val video = info.descriptionCards.first { it.videoId == "6ZDxop2yFao" }
        assertEquals("2:29", video.badge)
        assertTrue(info.descriptionCards.first().url!!.contains("songkick.com"))
        val music = info.attributeSections.first { it.title == "Music" }
        assertEquals("1 song", music.subtitle)
    }
}
