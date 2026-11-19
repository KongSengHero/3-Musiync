package io.musiync.app.ui.explore

import io.musiync.app.data.YtMusicRepository
import io.musiync.app.data.model.HomeShelf
import io.musiync.app.data.model.ShelfItem
import io.musiync.app.data.model.ShelfLayout
import io.musiync.app.data.model.Song
import io.musiync.app.data.model.TopPick
import java.util.Locale

enum class ExploreKind {
    SPEED_DIAL, RECENTLY_PLAYED, MOST_PLAYED, HISTORY, ARTISTS, YOUTUBE, YOUR_PLAYLISTS, FORGOTTEN_FAVORITES,

    // YouTube Music's own shelves, each drawn with the card Mochy's Home gives that kind of row
    QUICK_PICKS, MIXES, CHARTS, NEW_RELEASES, SIMILAR, COMMUNITY, VIDEOS, MOODS,
}

sealed interface ExploreRow {
    val id: String
    val kind: ExploreKind

    /**
     * A row of cards. [title] is set only for YouTube rows, which carry their own heading;
     * [label] is YouTube's strapline over it ("Similar to").
     */
    data class Cards(
        override val id: String,
        override val kind: ExploreKind,
        val title: String?,
        val items: List<ShelfItem>,
        val circular: Boolean = false,
        val label: String? = null,
        /** Drawn as track rows, four to a column (Quick picks, a chart's songs). */
        val asList: Boolean = false,
    ) : ExploreRow

    /** A grid of track rows. */
    data class Tracks(override val id: String, override val kind: ExploreKind, val songs: List<Song>) : ExploreRow

    /** Find your mood: the mood tiles, each playing its station. */
    data object Moods : ExploreRow {
        override val id = "moods"
        override val kind = ExploreKind.MOODS
    }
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

    /** A list shelf (Quick picks) pages sideways, so it keeps more than a card row. */
    const val MAX_LIST_ITEMS = 20
    private const val SPEED_DIAL_ITEMS = 9
    private const val RECENT_WINDOW = 50

    /** The mood tiles come in after this many YouTube shelves. */
    const val MOODS_AFTER = 2

    /**
     * The hero's slides: Top Picks that have a picture. Stations and moods name themselves and
     * carry no artwork, which left those slides blank; a station borrows its mix's cover off
     * Home or its seed track's thumbnail, and one with neither is left out.
     */
    fun hero(topPicks: List<TopPick>?, shelves: List<HomeShelf> = emptyList()): List<TopPick> =
        topPicks.orEmpty().mapNotNull { it.withArt(shelves) }.take(MAX_HERO)

    private fun TopPick.withArt(shelves: List<HomeShelf>): TopPick? {
        if (images.firstOrNull()?.isNotBlank() == true) return this
        val playlistId = watch?.playlistId
        val cover = playlistId?.let { id ->
            shelves.firstNotNullOfOrNull { shelf ->
                shelf.items.firstOrNull { it.browseId?.removePrefix("VL") == id }?.thumbnailUrl
            }
        } ?: watch?.videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
        return cover?.let { copy(images = listOf(it)) }
    }

    /** Which of Mochy's row designs a YouTube shelf gets: by its layout first, then its heading. */
    fun kindOf(shelf: HomeShelf): ExploreKind {
        val title = shelf.title.lowercase(Locale.ROOT)
        fun has(vararg words: String) = words.any { it in title }
        val mixes = shelf.items.count { it.browseId?.removePrefix("VL")?.startsWith("RDTMAK") == true }
        return when {
            shelf.layout == ShelfLayout.VIDEO -> ExploreKind.VIDEOS
            has("chart", "trending", "hits") || title.startsWith("top ") -> ExploreKind.CHARTS
            shelf.layout == ShelfLayout.LIST -> ExploreKind.QUICK_PICKS
            shelf.subtitle.isNotBlank() -> ExploreKind.SIMILAR
            mixes * 2 > shelf.items.size || has("mix") -> ExploreKind.MIXES
            has("release", "albums & singles", "new album", "new music") -> ExploreKind.NEW_RELEASES
            has("community") -> ExploreKind.COMMUNITY
            else -> ExploreKind.YOUTUBE
        }
    }

    private fun youtubeRow(index: Int, shelf: HomeShelf): ExploreRow.Cards {
        val asList = shelf.layout == ShelfLayout.LIST
        return ExploreRow.Cards(
            id = "youtube_$index",
            kind = kindOf(shelf),
            title = shelf.title,
            items = shelf.items.take(if (asList) MAX_LIST_ITEMS else MAX_ITEMS),
            // a shelf of artists' channels is drawn round, as Mochy draws artists
            circular = shelf.items.count { it.browseId?.startsWith("UC") == true } * 2 > shelf.items.size,
            label = shelf.subtitle.takeIf { it.isNotBlank() },
            asList = asList,
        )
    }

    fun build(input: ExploreInput): List<ExploreRow> {
        val local = buildList {
            fun cards(id: String, kind: ExploreKind, items: List<ShelfItem>, circular: Boolean = false) {
                if (items.isNotEmpty()) add(ExploreRow.Cards(id, kind, null, items.take(MAX_ITEMS), circular))
            }
            fun tracks(id: String, kind: ExploreKind, songs: List<Song>) {
                if (songs.isNotEmpty()) add(ExploreRow.Tracks(id, kind, songs.take(MAX_ITEMS)))
            }

            cards("speed_dial", ExploreKind.SPEED_DIAL, input.speedDial.take(SPEED_DIAL_ITEMS).map { it.toShelfItem() })
            cards("recently_played", ExploreKind.RECENTLY_PLAYED, input.history.take(MAX_ITEMS).map { it.toShelfItem() })
            tracks("most_played", ExploreKind.MOST_PLAYED, input.mostPlayed)
            tracks("history", ExploreKind.HISTORY, input.history.drop(MAX_ITEMS))
            cards("artists", ExploreKind.ARTISTS, input.artists, circular = true)
            cards("your_playlists", ExploreKind.YOUR_PLAYLISTS, input.playlists)
            val recent = input.history.take(RECENT_WINDOW).mapTo(HashSet()) { it.videoId }
            tracks("forgotten_favorites", ExploreKind.FORGOTTEN_FAVORITES, input.likedSongs.filter { it.videoId !in recent })
        }
        // keyed by place in Home's list, so a shelf keeps its id as more pages load in behind it
        val youtube = input.homeShelves.withIndex()
            // Home's Recents shelf repeats the history Explore already shows as Recently played.
            .filter { (_, shelf) -> shelf.items.isNotEmpty() && shelf.title != YtMusicRepository.RECENT_TITLE }
            .map { (index, shelf) -> youtubeRow(index, shelf) }
        if (local.isEmpty() && youtube.isEmpty()) return emptyList()

        // Mochy deals its recommendation rows out between Home's own rows rather than piling them up
        val feed = ArrayList<ExploreRow>()
        val remote = ArrayDeque<ExploreRow>(youtube)
        var dealt = 0
        fun deal() {
            val next = remote.removeFirstOrNull() ?: return
            feed += next
            if (++dealt == MOODS_AFTER) feed += ExploreRow.Moods
        }
        local.forEach { feed += it; deal() }
        while (remote.isNotEmpty()) deal()
        if (ExploreRow.Moods !in feed) feed += ExploreRow.Moods
        return feed
    }
}
