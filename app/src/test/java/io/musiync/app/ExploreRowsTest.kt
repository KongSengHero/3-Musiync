package io.musiync.app

import io.musiync.app.data.YtMusicRepository
import io.musiync.app.data.model.HomeShelf
import io.musiync.app.data.model.ShelfItem
import io.musiync.app.data.model.ShelfLayout
import io.musiync.app.data.model.Song
import io.musiync.app.data.model.TopPick
import io.musiync.app.data.model.TopPickKind
import io.musiync.app.data.model.WatchTarget
import io.musiync.app.ui.explore.ExploreInput
import io.musiync.app.ui.explore.ExploreKind
import io.musiync.app.ui.explore.ExploreRow
import io.musiync.app.ui.explore.ExploreRows
import io.musiync.app.ui.explore.toShelfItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreRowsTest {
    private fun song(n: Int) = Song(videoId = "v$n", title = "t$n", artist = "a$n", thumbnailUrl = "u$n")
    private fun songs(range: IntRange) = range.map(::song)
    private fun item(n: Int) = ShelfItem(title = "i$n", subtitle = "s$n", thumbnailUrl = null, videoId = null, browseId = "b$n")
    private fun items(range: IntRange) = range.map(::item)
    private fun pick(n: Int) = TopPick(kind = TopPickKind.PERSONAL_STATION, title = "p$n", images = listOf("img$n"))
    private fun input(
        topPicks: List<TopPick>? = null,
        homeShelves: List<HomeShelf> = emptyList(),
        history: List<Song> = emptyList(),
        likedSongs: List<Song> = emptyList(),
        playlists: List<ShelfItem> = emptyList(),
        artists: List<ShelfItem> = emptyList(),
        speedDial: List<Song> = emptyList(),
        mostPlayed: List<Song> = emptyList(),
    ) = ExploreInput(topPicks, homeShelves, history, likedSongs, playlists, artists, speedDial, mostPlayed)

    @Test
    fun noDataGivesNoRows() {
        assertTrue(ExploreRows.build(input()).isEmpty())
    }

    @Test
    fun heroIsEmptyWithoutTopPicksAndCapped() {
        assertTrue(ExploreRows.hero(null).isEmpty())
        assertTrue(ExploreRows.hero(emptyList()).isEmpty())
        assertEquals(ExploreRows.MAX_HERO, ExploreRows.hero((1..9).map(::pick)).size)
    }

    @Test
    fun rowsComeInMochyOrder() {
        val rows = ExploreRows.build(
            input(
                homeShelves = listOf(HomeShelf("Mixes", items(1..3))),
                history = songs(1..30),
                likedSongs = songs(100..105),
                playlists = items(1..3),
                artists = items(4..6),
                speedDial = songs(40..60),
                mostPlayed = songs(70..90),
            ),
        )
        assertEquals(
            listOf(
                ExploreKind.SPEED_DIAL, ExploreKind.MIXES, ExploreKind.RECENTLY_PLAYED, ExploreKind.MOST_PLAYED,
                ExploreKind.HISTORY, ExploreKind.ARTISTS, ExploreKind.YOUR_PLAYLISTS, ExploreKind.FORGOTTEN_FAVORITES,
                ExploreKind.MOODS,
            ),
            rows.map { it.kind },
        )
    }

    @Test
    fun speedDialIsNineCardsAndOtherRowsAreCapped() {
        val rows = ExploreRows.build(input(speedDial = songs(1..30), mostPlayed = songs(1..30), playlists = items(1..30)))
        assertEquals(9, (rows.first { it.kind == ExploreKind.SPEED_DIAL } as ExploreRow.Cards).items.size)
        assertEquals(ExploreRows.MAX_ITEMS, (rows.first { it.kind == ExploreKind.MOST_PLAYED } as ExploreRow.Tracks).songs.size)
        assertEquals(ExploreRows.MAX_ITEMS, (rows.first { it.kind == ExploreKind.YOUR_PLAYLISTS } as ExploreRow.Cards).items.size)
    }

    @Test
    fun recentlyPlayedAndHistorySplitTheSameList() {
        val rows = ExploreRows.build(input(history = songs(1..20)))
        val recent = rows.first { it.kind == ExploreKind.RECENTLY_PLAYED } as ExploreRow.Cards
        val older = rows.first { it.kind == ExploreKind.HISTORY } as ExploreRow.Tracks
        assertEquals(songs(1..12).map { it.toShelfItem() }, recent.items)
        assertEquals(songs(13..20), older.songs)
        assertTrue(song(1).copy(isVideo = true).toShelfItem().isVideo)
    }

    @Test
    fun shortHistoryHasNoOlderHistoryRow() {
        val rows = ExploreRows.build(input(history = songs(1..5)))
        assertTrue(rows.none { it.kind == ExploreKind.HISTORY })
        assertTrue(rows.any { it.kind == ExploreKind.RECENTLY_PLAYED })
    }

    @Test
    fun newInstallWithOnlyYouTubeDataGetsOnlyYouTubeRows() {
        val rows = ExploreRows.build(input(homeShelves = listOf(HomeShelf("A", items(1..2)), HomeShelf("B", items(3..4)))))
        assertEquals(listOf(ExploreKind.YOUTUBE, ExploreKind.YOUTUBE, ExploreKind.MOODS), rows.map { it.kind })
        assertEquals(listOf("A", "B"), rows.filterIsInstance<ExploreRow.Cards>().map { it.title })
    }

    @Test
    fun everyYouTubeShelfIsARowAndEmptyShelvesAreSkipped() {
        val shelves = listOf(
            HomeShelf("Videos", items(1..3), layout = ShelfLayout.VIDEO),
            HomeShelf("Empty", emptyList()),
        ) + (1..9).map { HomeShelf("S$it", items(1..2)) }
        val cards = ExploreRows.build(input(homeShelves = shelves)).filterIsInstance<ExploreRow.Cards>()
        assertEquals(listOf("Videos") + (1..9).map { "S$it" }, cards.map { it.title })
        assertEquals(ExploreKind.VIDEOS, cards.first().kind)
    }

    @Test
    fun shelvesGetMochysRowKinds() {
        fun kind(title: String, layout: ShelfLayout = ShelfLayout.CARDS, subtitle: String = "", list: List<ShelfItem> = items(1..2)) =
            ExploreRows.kindOf(HomeShelf(title, list, subtitle = subtitle, layout = layout))
        assertEquals(ExploreKind.QUICK_PICKS, kind("Quick picks", ShelfLayout.LIST))
        assertEquals(ExploreKind.CHARTS, kind("Top songs", ShelfLayout.LIST))
        assertEquals(ExploreKind.CHARTS, kind("Charts"))
        assertEquals(ExploreKind.SIMILAR, kind("Artist X", subtitle = "Similar to"))
        assertEquals(ExploreKind.MIXES, kind("Mixed for you"))
        assertEquals(ExploreKind.MIXES, kind("Anything", list = listOf(item(1).copy(browseId = "VLRDTMAKabc"))))
        assertEquals(ExploreKind.NEW_RELEASES, kind("New releases"))
        assertEquals(ExploreKind.COMMUNITY, kind("From the community"))
        assertEquals(ExploreKind.VIDEOS, kind("Music videos", ShelfLayout.VIDEO))
        assertEquals(ExploreKind.YOUTUBE, kind("Long listening"))
    }

    @Test
    fun heroStationsBorrowArtAndPicksWithoutAnyAreDropped() {
        val station = TopPick(kind = TopPickKind.PERSONAL_STATION, watch = WatchTarget(playlistId = "RDTMAKmix"))
        val seeded = TopPick(kind = TopPickKind.PERSONAL_STATION, watch = WatchTarget(playlistId = "RDAMVMv1", videoId = "v1"))
        val mood = TopPick(kind = TopPickKind.MOOD)
        val shelves = listOf(HomeShelf("Mixed for you", listOf(item(1).copy(browseId = "VLRDTMAKmix", thumbnailUrl = "cover"))))
        val hero = ExploreRows.hero(listOf(station, mood, seeded), shelves)
        assertEquals(listOf(listOf("cover"), listOf("https://i.ytimg.com/vi/v1/hqdefault.jpg")), hero.map { it.images })
    }

    @Test
    fun recentsShelfIsDroppedAndDoesNotUseAYouTubeSlot() {
        val shelves = listOf(HomeShelf(YtMusicRepository.RECENT_TITLE, items(1..2))) + (1..3).map { HomeShelf("S$it", items(1..2)) }
        val rows = ExploreRows.build(input(homeShelves = shelves))
        assertEquals((1..3).map { "S$it" }, rows.filterIsInstance<ExploreRow.Cards>().map { it.title })
    }

    @Test
    fun forgottenFavoritesAreLikedSongsNotInRecentHistory() {
        val rows = ExploreRows.build(input(history = songs(1..3), likedSongs = songs(1..6)))
        val forgotten = rows.first { it.kind == ExploreKind.FORGOTTEN_FAVORITES } as ExploreRow.Tracks
        assertEquals(songs(4..6), forgotten.songs)
    }

    @Test
    fun artistsAreCircularCards() {
        val rows = ExploreRows.build(input(artists = items(1..3)))
        assertTrue((rows.first() as ExploreRow.Cards).circular)
    }

    @Test
    fun rowIdsAreUnique() {
        val rows = ExploreRows.build(
            input(homeShelves = listOf(HomeShelf("A", items(1..2)), HomeShelf("A", items(3..4))), history = songs(1..20)),
        )
        assertEquals(rows.size, rows.map { it.id }.toSet().size)
    }
}
