package io.musiync.app

import io.musiync.app.data.FolderCovers
import io.musiync.app.data.ITunesTags
import io.musiync.app.data.LocalTags
import io.musiync.app.data.TagMatch
import io.musiync.app.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class TagSourcesTest {

    @Test
    fun appleResultsCarryTheFieldsYouTubeLacks() {
        val m = ITunesTags.parse(
            """{"resultCount":1,"results":[{"trackName":"Faded","artistName":"Alan Walker","collectionName":"Different World",
            "primaryGenreName":"Dance","releaseDate":"2015-12-03T08:00:00Z","trackNumber":4,"discNumber":1,
            "trackTimeMillis":212000,"artworkUrl100":"https://x/100x100bb.jpg"}]}""",
        ).single()
        assertEquals("2015", m.year)
        assertEquals("Dance", m.genre)
        assertEquals(4, m.track)
        assertEquals("https://x/1200x1200bb.jpg", m.artworkUrl)
        assertEquals("3:32", m.durationText)
        assertEquals(emptyList<TagMatch>(), ITunesTags.parse("not json"))
    }

    @Test
    fun toppingUpKeepsWhatIsAlreadyThere() {
        val apple = TagMatch(TagMatch.Source.APPLE, "Faded", "Alan Walker", album = "Different World", genre = "Dance", year = "2015", track = 4)
        val topped = apple.applyTo(LocalTags(title = "Faded (Remix)", artist = "Alan Walker", year = ""), fillOnly = true)
        assertEquals("Faded (Remix)", topped.title)
        assertEquals("2015", topped.year)
        assertEquals("4", topped.track)
        assertEquals("Dance", topped.genre)
    }

    @Test
    fun folderCoversMatchByFileNameTitleOrAlbum() {
        fun s(id: String, path: String, title: String, album: String?) =
            Song(videoId = id, title = title, artist = "Alan Walker", thumbnailUrl = null, albumName = album, localPath = path)
        val songs = listOf(
            s("1", "/Music/Faded_v2.mp3", "Faded", "Different World"),
            s("2", "/Music/x.mp3", "Alone", "Different World"),
            s("3", "/Music/y.mp3", "Nothing", null),
        )
        val hits = FolderCovers.match(songs, listOf("faded v2.jpg", "Different World.png", "other.jpg"))
        assertEquals(mapOf("1" to "faded v2.jpg", "2" to "Different World.png"), hits)
    }
}
