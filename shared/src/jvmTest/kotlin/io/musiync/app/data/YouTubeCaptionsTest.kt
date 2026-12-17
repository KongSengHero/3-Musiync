package io.musiync.app.data

import io.musiync.app.data.innertube.YouTubeCaptions
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.util.zip.GZIPInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Real responses: the Android VR player's caption list and one track's json3. */
class YouTubeCaptionsTest {
    private fun read(name: String): String =
        GZIPInputStream(javaClass.getResourceAsStream("/youtube/$name")!!).bufferedReader().readText()

    @Test fun readsTracksAndPicksTheViewersLanguage() {
        val tracks = YouTubeCaptions.parseTracks(Json.parseToJsonElement(read("player_captions.json.gz")) as JsonObject)
        assertTrue(tracks.size >= 2)
        assertTrue(tracks.any { it.auto && it.languageCode == "en" })
        // Written English before auto-generated English.
        assertEquals(false, YouTubeCaptions.pick(tracks, null, "en")?.auto)
        // A remembered pick wins.
        assertEquals("en:auto", YouTubeCaptions.pick(tracks, "en:auto", "de")?.key)
    }

    @Test fun readsCuesInOrderWithText() {
        val cues = YouTubeCaptions.parseCues(read("timedtext.json3.gz"))
        assertTrue(cues.isNotEmpty())
        assertTrue(cues.all { it.text.isNotBlank() && it.endMs > it.startMs })
        assertEquals(cues.sortedBy { it.startMs }, cues)
    }
}
