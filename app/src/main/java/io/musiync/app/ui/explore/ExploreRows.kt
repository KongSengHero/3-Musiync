package io.musiync.app.ui.explore

import io.musiync.app.data.YtMusicRepository
import io.musiync.app.data.model.HomeShelf
import io.musiync.app.data.model.ShelfItem
import io.musiync.app.data.model.ShelfLayout
import io.musiync.app.data.model.Song
import io.musiync.app.data.model.TopPick

enum class ExploreKind {
    SPEED_DIAL, RECENTLY_PLAYED, MOST_PLAYED, HISTORY, ARTISTS, YOUTUBE, YOUR_PLAYLISTS, FORGOTTEN_FAVORITES,
}

sealed interface ExploreRow {
    val id: String
    val kind: ExploreKind

    /** A row of cover cards. [title] is set only for YouTube rows, which carry their own heading. */
    data class Cards(
        override val id: String,
        override val kind: ExploreKind,
        val title: String?,
        val items: List<ShelfItem>,
        val circular: Boolean = false,
    ) : ExploreRow

    /** A grid of track rows. */
    data class Tracks(override val id: String, override val kind: ExploreKind, val songs: List<Song>) : ExploreRow
}

/** Everything the Explore tab is built from; all of it BitChord already loads. */
data class ExploreInput(
    val topPicks: List<TopPick>?,
    val homeShelves: List<HomeShelf>,
    /** Account history, newest first. */
    val history: List<Song>,
    val likedSongs: List<Song>,
    val playlists: List<ShelfItem>,
    val artists: List<ShelfItem>,
    /** Most played this month. */
    val speedDial: List<Song>,
    /** Most played of all time. */
    val mostPlayed: List<Song>,
)

fun Song.toShelfItem(): ShelfItem =
    ShelfItem(title = title, subtitle = artist, thumbnailUrl = thumbnailUrl, videoId = videoId, browseId = null, isVideo = isVideo)

/** Turns BitChord's data into Mochy's Home rows, in Mochy's order. Pure. */
object ExploreRows {
    const val MAX_ITEMS = 12
    const val MAX_HERO = 5
    const val MAX_YOUTUBE_ROWS = 6
    private const val SPEED_DIAL_ITEMS = 9
    private const val RECENT_WINDOW = 50

    fun hero(topPicks: List<TopPick>?): List<TopPick> = topPicks.orEmpty().take(MAX_HERO)

    fun build(input: ExploreInput): List<ExploreRow> = buildList {
        fun cards(id: String, kind: ExploreKind, items: List<ShelfItem>, title: String? = null, circular: Boolean = false) {
            if (items.isNotEmpty()) add(ExploreRow.Cards(id, kind, title, items.take(MAX_ITEMS), circular))
        }
        fun tracks(id: String, kind: ExploreKind, songs: List<Song>) {
            if (songs.isNotEmpty()) add(ExploreRow.Tracks(id, kind, songs.take(MAX_ITEMS)))
        }

        cards("speed_dial", ExploreKind.SPEED_DIAL, input.speedDial.take(SPEED_DIAL_ITEMS).map { it.toShelfItem() })
        cards("recently_played", ExploreKind.RECENTLY_PLAYED, input.history.take(MAX_ITEMS).map { it.toShelfItem() })
        tracks("most_played", ExploreKind.MOST_PLAYED, input.mostPlayed)
        tracks("history", ExploreKind.HISTORY, input.history.drop(MAX_ITEMS))
        cards("artists", ExploreKind.ARTISTS, input.artists, circular = true)
        input.homeShelves
            // Home's Recents shelf repeats the history Explore already shows as Recently played.
            .filter { it.layout != ShelfLayout.VIDEO && it.items.isNotEmpty() && it.title != YtMusicRepository.RECENT_TITLE }
            .take(MAX_YOUTUBE_ROWS)
            .forEachIndexed { index, shelf -> cards("youtube_$index", ExploreKind.YOUTUBE, shelf.items, title = shelf.title) }
        cards("your_playlists", ExploreKind.YOUR_PLAYLISTS, input.playlists)
        val recent = input.history.take(RECENT_WINDOW).mapTo(HashSet()) { it.videoId }
        tracks("forgotten_favorites", ExploreKind.FORGOTTEN_FAVORITES, input.likedSongs.filter { it.videoId !in recent })
    }
}
