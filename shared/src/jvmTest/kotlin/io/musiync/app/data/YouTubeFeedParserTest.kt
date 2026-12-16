package io.musiync.app.data

import io.musiync.app.data.innertube.YouTubeFeedParser
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YouTubeFeedParserTest {
    private fun parse(json: String) = YouTubeFeedParser.parse(Json.parseToJsonElement(json))

    private val videoRenderer = """
        {"richItemRenderer":{"content":{"videoRenderer":{
          "videoId":"aaaaaaaaaaa",
          "title":{"runs":[{"text":"First "},{"text":"video"}]},
          "thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/s.jpg","width":168},{"url":"https://i.ytimg.com/l.jpg","width":720}]},
          "ownerText":{"runs":[{"text":"Channel A"}]},
          "channelThumbnailSupportedRenderers":{"channelThumbnailWithLinkRenderer":{"thumbnail":{"thumbnails":[{"url":"//yt3.ggpht.com/a.jpg","width":68}]}}},
          "lengthText":{"simpleText":"4:05"},
          "shortViewCountText":{"simpleText":"1.2M views"},
          "publishedTimeText":{"simpleText":"3 days ago"}
        }}}}
    """

    private val lockup = """
        {"richItemRenderer":{"content":{"lockupViewModel":{
          "contentId":"bbbbbbbbbbb","contentType":"LOCKUP_CONTENT_TYPE_VIDEO",
          "contentImage":{"thumbnailViewModel":{
            "image":{"sources":[{"url":"https://i.ytimg.com/b.jpg","width":480}]},
            "overlays":[{"thumbnailOverlayBadgeViewModel":{"thumbnailBadges":[{"thumbnailBadgeViewModel":{"text":"12:34"}}]}}]}},
          "metadata":{"lockupMetadataViewModel":{
            "title":{"content":"Second video"},
            "image":{"decoratedAvatarViewModel":{"avatar":{"avatarViewModel":{"image":{"sources":[{"url":"https://yt3.ggpht.com/b.jpg","width":68}]}}}}},
            "metadata":{"contentMetadataViewModel":{"metadataRows":[
              {"metadataParts":[{"text":{"content":"Channel B"}}]},
              {"metadataParts":[{"text":{"content":"5K views"}},{"text":{"content":"1 year ago"}}]}
            ]}}
          }}
        }}}}
    """

    @Test fun readsBothVideoShapesWithEveryField() {
        val page = parse("""{"contents":{"grid":[$videoRenderer,$lockup]}}""")
        assertEquals(listOf("aaaaaaaaaaa", "bbbbbbbbbbb"), page.videos.map { it.videoId })
        val a = page.videos[0]
        assertEquals("First video", a.title)
        assertEquals("Channel A", a.channel)
        assertEquals("https://yt3.ggpht.com/a.jpg", a.channelAvatarUrl)
        assertEquals("https://i.ytimg.com/l.jpg", a.thumbnailUrl)
        assertEquals("4:05", a.durationText)
        assertEquals("1.2M views", a.viewsText)
        assertEquals("3 days ago", a.publishedText)
        val b = page.videos[1]
        assertEquals("Second video", b.title)
        assertEquals("Channel B", b.channel)
        assertEquals("https://yt3.ggpht.com/b.jpg", b.channelAvatarUrl)
        assertEquals("12:34", b.durationText)
        assertEquals("5K views", b.viewsText)
        assertEquals("1 year ago", b.publishedText)
    }

    @Test fun readsChipsAndTheContinuation() {
        val page = parse("""{
          "header":{"feedFilterChipBarRenderer":{"contents":[
            {"chipCloudChipRenderer":{"text":{"runs":[{"text":"All"}]},"isSelected":true}},
            {"chipCloudChipRenderer":{"text":{"runs":[{"text":"Music"}]},
              "navigationEndpoint":{"continuationCommand":{"token":"CHIP_MUSIC"}}}}
          ]}},
          "contents":[$videoRenderer,
            {"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"NEXT_PAGE"}}}}]
        }""")
        assertEquals(listOf("All", "Music"), page.chips.map { it.title })
        assertTrue(page.chips[0].selected)
        assertNull(page.chips[0].token)
        assertEquals("CHIP_MUSIC", page.chips[1].token)
        assertEquals("NEXT_PAGE", page.continuation)
    }

    @Test fun skipsShortsAdsAndPostsAndRepeats() {
        val page = parse("""{"items":[
          $videoRenderer, $videoRenderer,
          {"richSectionRenderer":{"content":{"reelShelfRenderer":{"items":[
            {"videoRenderer":{"videoId":"shortshort1","title":{"simpleText":"s"},"thumbnail":{"thumbnails":[{"url":"x"}]}}}]}}}},
          {"adSlotRenderer":{"videoRenderer":{"videoId":"advertisem1","title":{"simpleText":"ad"}}}},
          {"backstagePostThreadRenderer":{"post":{}}}
        ]}""")
        assertEquals(listOf("aaaaaaaaaaa"), page.videos.map { it.videoId })
    }

    @Test fun takesAnUnknownVideoShapeByItsFields() {
        val page = parse("""{"someNewRendererName":{"videoId":"ccccccccccc","title":{"simpleText":"Renamed"},
            "thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/c.jpg","width":1}]}}}""")
        assertEquals("Renamed", page.videos.single().title)
    }

    @Test fun nonsenseGivesAnEmptyPage() {
        val page = parse("""{"error":{"code":400},"list":[1,2,"x"]}""")
        assertTrue(page.videos.isEmpty())
        assertTrue(page.chips.isEmpty())
        assertNull(page.continuation)
    }

    @Test fun refreshLeadsWithUnseenVideos() {
        fun v(id: String) = io.musiync.app.data.innertube.FeedVideo(id, id, "", null, null, null, null, null, false)
        val out = io.musiync.app.data.innertube.freshFirst(listOf(v("a"), v("b"), v("c"), v("d")), setOf("a", "c"))
        assertEquals(listOf("b", "d"), out.take(2).map { it.videoId })
        assertEquals(setOf("a", "c"), out.drop(2).map { it.videoId }.toSet())
    }

    @Test fun readsSubscribedChannelsOnce() {
        val channels = YouTubeFeedParser.parseChannels(Json.parseToJsonElement("""{"items":[
            {"channelRenderer":{"channelId":"UC1","title":{"simpleText":"One"},"thumbnail":{"thumbnails":[{"url":"//a/s","width":88},{"url":"//a/l","width":176}]}}},
            {"channelRenderer":{"channelId":"UC1","title":{"simpleText":"One"}}},
            {"channelRenderer":{"title":{"simpleText":"No id"}}},
            {"gridChannelRenderer":{"channelId":"UC2","title":{"runs":[{"text":"Two"}]}}}
        ]}"""))
        assertEquals(listOf("UC1", "UC2"), channels.map { it.channelId })
        assertEquals("https://a/l", channels.first().avatarUrl)
        assertEquals("Two", channels[1].title)
    }

    @Test
    fun addToPlaylistOptionsListsEveryPlaylistOnce() {
        val json = Json.parseToJsonElement("""
            {"contents":[{"addToPlaylistRenderer":{"playlists":[
              {"playlistAddToOptionRenderer":{"playlistId":"PLa","title":{"simpleText":"Gym"}}},
              {"playlistAddToOptionRenderer":{"playlistId":"PLb","title":{"runs":[{"text":"Chill"}]}}},
              {"playlistAddToOptionRenderer":{"playlistId":"PLa","title":{"simpleText":"Gym"}}},
              {"playlistAddToOptionRenderer":{"title":{"simpleText":"no id"}}}
            ]}}]}
        """)
        assertEquals(listOf("PLa" to "Gym", "PLb" to "Chill"), YouTubeFeedParser.addToPlaylistOptions(json))
    }

    @Test
    fun historySectionsKeepTheirDayHeading() {
        fun video(id: String) = """{"videoRenderer":{"videoId":"$id","title":{"simpleText":"t $id"},
            "thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/$id.jpg","width":720}]}}}"""
        val json = Json.parseToJsonElement("""
            {"contents":{"sectionListRenderer":{"contents":[
              {"itemSectionRenderer":{"header":{"itemSectionHeaderRenderer":{"title":{"runs":[{"text":"Today"}]}}},
                "contents":[${video("aaaaaaaaaaa")},${video("bbbbbbbbbbb")}]}},
              {"itemSectionRenderer":{"header":{"itemSectionHeaderRenderer":{"title":{"simpleText":"Monday"}}},
                "contents":[${video("ccccccccccc")}]}}
            ]}}}
        """)
        val page = io.musiync.app.data.innertube.YouTubeChannelParser.parse(json)
        assertEquals(3, page.items.size)
        assertEquals(
            mapOf("aaaaaaaaaaa" to "Today", "bbbbbbbbbbb" to "Today", "ccccccccccc" to "Monday"),
            page.sectionOf,
        )
    }
}
