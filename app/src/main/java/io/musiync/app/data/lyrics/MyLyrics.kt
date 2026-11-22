package io.musiync.app.data.lyrics

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.MessageDigest

/**
 * Lyrics the listener pasted in themselves, one file per track, for songs no
 * provider has. Shown ahead of every provider and of the file's own lyrics.
 *
 * Kept on this device only: a Listen Together party doesn't send them, so a
 * guest's player keeps looking up its own (pasted text is usually copied off
 * a lyrics site, which is the user's to read, not this app's to pass round).
 */
object MyLyrics {
    private lateinit var directory: File

    private val _revision = MutableStateFlow(0)

    /** Moves on every save or removal, so the playing track's lyrics can be read again. */
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun init(context: Context) {
        directory = File(context.filesDir, "my-lyrics").apply { mkdirs() }
    }

    fun read(videoId: String): String? {
        if (!this::directory.isInitialized || videoId.isBlank()) return null
        return runCatching { fileFor(videoId).takeIf { it.isFile }?.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** Saves [text] for [videoId]; blank or null removes it. */
    fun write(videoId: String, text: String?) {
        if (!this::directory.isInitialized || videoId.isBlank()) return
        val file = fileFor(videoId)
        runCatching { if (text.isNullOrBlank()) file.delete() else file.writeText(text.trim()) }
        _revision.value += 1
    }

    private fun fileFor(videoId: String): File {
        val name = MessageDigest.getInstance("SHA-256").digest(videoId.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        return File(directory, "$name.txt")
    }
}
