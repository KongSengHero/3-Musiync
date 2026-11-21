package io.musiync.app

import io.musiync.app.data.LocalTagEditor
import io.musiync.app.data.model.Song
import io.musiync.app.data.settings.LocalMusicSort
import io.musiync.app.data.sortedForLibrary
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalTagEditorTest {

    @Test
    fun searchQuery_dropsUploadNoiseAndAddsAnUnlistedArtist() {
        assertEquals("Alan Walker Faded", LocalTagEditor.searchQuery("Alan_Walker_Faded (Official Music Video)", "Unknown Artist"))
        assertEquals("Faded Alan Walker", LocalTagEditor.searchQuery("Faded [4K Lyric Video]", "Alan Walker"))
        assertEquals("Alan Walker - Faded", LocalTagEditor.searchQuery("Alan Walker - Faded", "Alan Walker"))
    }

    @Test
    fun searchQuery_keepsEveryWordOfANightcoreTitle() {
        assertEquals("Nightcore - Paralyzed", LocalTagEditor.searchQuery("Nightcore - Paralyzed - (Lyrics)", "Unknown Artist"))
    }

    @Test
    fun rankMatches_putsTheMatchSharingMoreWordsFirst() {
        val ranked = LocalTagEditor.rankMatches(
            "Nightcore - Paralyzed",
            listOf("Paralyzed NF", "Paralyzed Sueco", "Nightcore - Paralyzed NightcoreReality"),
        ) { it }
        assertEquals("Nightcore - Paralyzed NightcoreReality", ranked.first())
        assertEquals(listOf("Paralyzed NF", "Paralyzed Sueco"), ranked.drop(1))
    }

    @Test
    fun trackNumberSort_putsUntaggedLast() {
        fun s(id: String, track: Int?) = Song(videoId = id, title = id, artist = "", thumbnailUrl = null, trackNumber = track)
        val sorted = listOf(s("c", null), s("b", 2), s("a", null), s("d", 1)).sortedForLibrary(LocalMusicSort.TRACK_NUMBER)
        assertEquals(listOf("d", "b", "a", "c"), sorted.map { it.videoId })
    }

    @Test
    fun videoIdOf_readsEveryLinkShape() {
        val id = "dQw4w9WgXcQ"
        listOf(
            "https://www.youtube.com/watch?v=$id&t=10s",
            "https://music.youtube.com/watch?v=$id&list=RDAMVM",
            "https://youtu.be/$id?si=abc",
            "https://youtube.com/shorts/$id",
            id,
        ).forEach { assertEquals(it, id, LocalTagEditor.videoIdOf(it)) }
        assertEquals(null, LocalTagEditor.videoIdOf("https://example.com/watch"))
    }
}
