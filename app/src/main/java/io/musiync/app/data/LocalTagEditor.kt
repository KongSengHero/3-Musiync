package io.musiync.app.data

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import io.musiync.app.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.images.AndroidArtwork
import org.jaudiotagger.tag.id3.valuepair.ImageFormats
import org.jaudiotagger.tag.reference.PictureTypes
import java.io.File
import java.util.Locale
import java.util.logging.Level
import java.util.logging.Logger

/** A local file's tags, as the editor shows them. Blank means "no such tag". */
data class LocalTags(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val composer: String = "",
    val genre: String = "",
    val lyricist: String = "",
    val track: String = "",
    val disc: String = "",
    val year: String = "",
    val comment: String = "",
    /** Where the recording is on YouTube, to find it again. */
    val youtubeUrl: String = "",
    /** Plain or LRC (timed) lyrics, in the file's own lyrics field. */
    val lyrics: String = "",
    /** The cover embedded in the file, if any. */
    val artwork: ByteArray? = null,
)

/**
 * Writes tags and the cover *into the audio file itself* (ID3v2 for MP3,
 * MP4 atoms for M4A, Vorbis comments for FLAC/OGG), the one place every
 * player reads. A cover another app keeps in a folder of its own is invisible
 * to the rest; embedded, it goes wherever the file goes.
 *
 * The file is edited as a private copy and then written back through
 * MediaStore, since scoped storage gives no direct path access to another
 * app's file. Writing back may need the user's say-so: see [Outcome.NeedsAccess].
 */
object LocalTagEditor {

    sealed interface Outcome {
        data object Saved : Outcome
        /** Launch it, and call [write] again once the user allows it. */
        data class NeedsAccess(val request: IntentSender) : Outcome
        data class Failed(val message: String) : Outcome
    }

    /** What jaudiotagger can open. */
    private val MP4 = setOf("m4a", "mp4")

    private val EDITABLE = setOf("mp3", "m4a", "mp4", "aac", "flac", "ogg", "wav", "aif", "aiff", "wma", "dsf")

    private val ready by lazy {
        // No AWT on Android: artwork stays raw bytes instead of going through ImageIO.
        TagOptionSingleton.getInstance().isAndroid = true
        Logger.getLogger("org.jaudiotagger").level = Level.OFF
    }

    fun canEdit(song: Song): Boolean = song.localUri != null && extensionOf(song) in EDITABLE

    suspend fun read(context: Context, song: Song): Result<LocalTags> = withContext(Dispatchers.IO) {
        runCatching {
            ready
            val copy = copyIn(context, song)
            try {
                val tag = AudioFileIO.read(copy).tag
                if (tag == null) {
                    LocalTags(title = song.title, artist = song.artist.takeUnless { it == "Unknown Artist" }.orEmpty(), album = song.albumName.orEmpty())
                } else {
                    LocalTags(
                        title = tag.getFirst(FieldKey.TITLE),
                        artist = tag.getFirst(FieldKey.ARTIST),
                        album = tag.getFirst(FieldKey.ALBUM),
                        albumArtist = tag.getFirst(FieldKey.ALBUM_ARTIST),
                        composer = tag.getFirst(FieldKey.COMPOSER),
                        genre = tag.getFirst(FieldKey.GENRE),
                        lyricist = tag.getFirst(FieldKey.LYRICIST),
                        track = tag.getFirst(FieldKey.TRACK),
                        disc = tag.getFirst(FieldKey.DISC_NO),
                        year = tag.getFirst(FieldKey.YEAR),
                        comment = tag.getFirst(FieldKey.COMMENT),
                        youtubeUrl = tag.getFirst(FieldKey.URL_OFFICIAL_RELEASE_SITE),
                        lyrics = runCatching { tag.getFirst(FieldKey.LYRICS) }.getOrDefault(""),
                        artwork = runCatching { tag.firstArtwork?.binaryData }.getOrNull(),
                    )
                }
            } finally {
                copy.delete()
            }
        }
    }

    /**
     * Writes [tags] into [song]'s file. [artwork] replaces the embedded cover
     * when set; [removeArtwork] drops it.
     */
    suspend fun write(
        context: Context,
        song: Song,
        tags: LocalTags,
        artwork: ByteArray?,
        removeArtwork: Boolean = false,
    ): Outcome = withContext(Dispatchers.IO) {
        val uri = song.localUri?.let(Uri::parse) ?: return@withContext Outcome.Failed("Not a file on this device")
        val copy = try {
            ready
            copyIn(context, song)
        } catch (e: Exception) {
            return@withContext Outcome.Failed("Couldn't read the file: ${e.message}")
        }
        try {
            val audio = AudioFileIO.read(copy)
            val tag = audio.tagOrCreateAndSetDefault
            tag.put(FieldKey.TITLE, tags.title)
            tag.put(FieldKey.ARTIST, tags.artist)
            tag.put(FieldKey.ALBUM, tags.album)
            tag.put(FieldKey.ALBUM_ARTIST, tags.albumArtist)
            tag.put(FieldKey.COMPOSER, tags.composer)
            tag.put(FieldKey.GENRE, tags.genre)
            tag.put(FieldKey.LYRICIST, tags.lyricist)
            tag.put(FieldKey.TRACK, tags.track.filter(Char::isDigit))
            tag.put(FieldKey.DISC_NO, tags.disc.filter(Char::isDigit))
            tag.put(FieldKey.YEAR, tags.year)
            tag.put(FieldKey.COMMENT, tags.comment)
            tag.put(FieldKey.URL_OFFICIAL_RELEASE_SITE, tags.youtubeUrl)
            tag.put(FieldKey.LYRICS, tags.lyrics)
            if (removeArtwork) runCatching { tag.deleteArtworkField() }
            if (artwork != null) {
                runCatching { tag.deleteArtworkField() }
                tag.setField(
                    AndroidArtwork().apply {
                        binaryData = artwork
                        mimeType = ImageFormats.getMimeTypeForBinarySignature(artwork) ?: ImageFormats.MIME_TYPE_JPEG
                        pictureType = PictureTypes.DEFAULT_ID
                    },
                )
            }
            audio.commit()
        } catch (e: Exception) {
            // jaudiotagger can't rewrite fragmented MP4 (how YouTube audio comes); the app's own MP4 writer can.
            copy.delete()
            val retagged = if (extensionOf(song) in MP4) {
                runCatching {
                    val fresh = copyIn(context, song)
                    val cover = artwork ?: tags.artwork.takeUnless { removeArtwork }
                    val bytes = io.musiync.app.download.Mp4Tagger.retag(fresh.readBytes(), tags, cover)
                    if (bytes == null) {
                        fresh.delete()
                        null
                    } else {
                        fresh.writeBytes(bytes)
                        fresh
                    }
                }.getOrNull()
            } else {
                null
            }
            return@withContext retagged?.let { writeBack(context, song, uri, it) }
                ?: Outcome.Failed("Couldn't write the tags: ${e.message}")
        }
        writeBack(context, song, uri, copy)
    }

    private fun writeBack(context: Context, song: Song, uri: Uri, copy: File): Outcome {
        return try {
            context.contentResolver.openOutputStream(uri, "wt")?.use { out -> copy.inputStream().use { it.copyTo(out) } }
                ?: return Outcome.Failed("The file can't be opened for writing")
            // Re-read by the scanner, so Library, album art and track order follow.
            song.localPath?.let { MediaScannerConnection.scanFile(context, arrayOf(it), null, null) }
            Outcome.Saved
        } catch (e: SecurityException) {
            accessRequest(context, uri, e)?.let { Outcome.NeedsAccess(it) }
                ?: Outcome.Failed("This app isn't allowed to change that file")
        } catch (e: Exception) {
            Outcome.Failed("Couldn't save the file: ${e.message}")
        } finally {
            copy.delete()
        }
    }

    /**
     * One prompt for write access to every one of [songs] (Android 11+), so a
     * batch edit asks once rather than per file. Null where there is no such
     * prompt; files that then still need asking come back as [Outcome.NeedsAccess].
     */
    fun batchAccessRequest(context: Context, songs: List<Song>): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val uris = songs.mapNotNull { s -> s.localUri?.let(Uri::parse)?.takeIf { it.authority == MediaStore.AUTHORITY } }
        if (uris.isEmpty()) return null
        return runCatching { MediaStore.createWriteRequest(context.contentResolver, uris).intentSender }.getOrNull()
    }

    private fun accessRequest(context: Context, uri: Uri, e: SecurityException): IntentSender? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.authority == MediaStore.AUTHORITY ->
            MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException ->
            e.userAction.actionIntent.intentSender
        else -> null
    }

    /** Blank removes the tag rather than writing an empty one. */
    private fun Tag.put(key: FieldKey, value: String) {
        val v = value.trim()
        runCatching { if (v.isEmpty()) deleteField(key) else setField(key, v) }
    }

    /** The file copied to the cache, under its own extension (jaudiotagger picks a reader by it). */
    private fun copyIn(context: Context, song: Song): File {
        val ext = extensionOf(song)
        require(ext in EDITABLE) { "Can't edit .$ext files" }
        val dir = File(context.cacheDir, "tag-edit").apply { mkdirs() }
        val file = File.createTempFile("edit", ".$ext", dir)
        context.contentResolver.openInputStream(Uri.parse(song.localUri))?.use { input ->
            file.outputStream().use { input.copyTo(it) }
        } ?: error("The file can't be opened")
        return file
    }

    private fun extensionOf(song: Song): String =
        (song.localPath ?: song.localUri).orEmpty().substringAfterLast('/').substringAfterLast('.', "").lowercase(Locale.ROOT)

    /** The 11-character video id in a YouTube or YouTube Music link (or a bare id), else null. */
    fun videoIdOf(link: String): String? {
        val text = link.trim()
        if (Regex("[A-Za-z0-9_-]{11}").matches(text)) return text
        return Regex("""(?:[?&]v=|youtu\.be/|/shorts/|/embed/|/live/)([A-Za-z0-9_-]{11})""").find(text)?.groupValues?.get(1)
    }

    /**
     * [candidates] best first: by how many of the file's own words ([query])
     * each one's title, artist and album share, so "Nightcore - Paralyzed"
     * puts the Nightcore upload ahead of the plain "Paralyzed". Ties keep
     * YouTube's order.
     */
    fun <T> rankMatches(query: String, candidates: List<T>, text: (T) -> String): List<T> {
        val words = wordsOf(query)
        if (words.isEmpty()) return candidates
        return candidates.withIndex()
            .sortedWith(compareByDescending<IndexedValue<T>> { (_, c) -> wordsOf(text(c)).count { it in words } }.thenBy { it.index })
            .map { it.value }
    }

    private fun wordsOf(text: String): Set<String> =
        text.lowercase(Locale.ROOT).split(Regex("""[^\p{L}\p{N}]+""")).filter { it.length > 1 }.toSet()

    /**
     * What to search for a file with: its title, unless that is just the file
     * name, then the name cleaned of the usual upload noise.
     */
    fun searchQuery(title: String, artist: String): String {
        val cleaned = title
            .replace('_', ' ')
            .replace(Regex("""[\(\[][^\)\]]*(official|video|audio|lyric|mv|hd|4k|visuali[sz]er)[^\)\]]*[\)\]]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            // "Nightcore - Paralyzed - (Lyrics)" leaves a dangling dash behind.
            .trim('-', '–', '|', ':', ' ')
        val by = artist.trim().takeUnless { it.isEmpty() || it.equals("Unknown Artist", true) || cleaned.contains(it, true) }
        return listOfNotNull(cleaned, by).joinToString(" ")
    }
}
