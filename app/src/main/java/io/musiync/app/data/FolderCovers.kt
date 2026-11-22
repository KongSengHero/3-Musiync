package io.musiync.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import io.musiync.app.data.model.Song
import java.util.Locale

/**
 * Cover images kept in a folder of their own — Musicolet's `.thumbnail`, a
 * `covers` folder — matched to songs so they can be embedded in the files,
 * where every player finds them.
 *
 * Matched by name, since such apps name a cover after what it belongs to: the
 * audio file's name, its title, its album, "artist - title", "artist -
 * album", or the song's or album's number in the media library. Case, spaces
 * and punctuation are ignored.
 */
object FolderCovers {

    private val IMAGE = setOf("jpg", "jpeg", "png", "webp")

    /** The images directly in the folder [treeUri] (picked with OpenDocumentTree), by file name. */
    fun list(context: Context, treeUri: Uri): Map<String, Uri> = runCatching {
        val parent = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
        val out = LinkedHashMap<String, Uri>()
        context.contentResolver.query(
            parent,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                if (name.substringAfterLast('.', "").lowercase(Locale.ROOT) !in IMAGE) continue
                out[name] = DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0))
            }
        }
        out
    }.getOrDefault(emptyMap())

    /** For each of [songs] with a cover among [imageNames], that image's name, keyed by the song's id. */
    fun match(songs: List<Song>, imageNames: Collection<String>): Map<String, String> {
        val byKey = HashMap<String, String>()
        imageNames.forEach { name -> byKey.putIfAbsent(key(name.substringBeforeLast('.')), name) }
        val out = HashMap<String, String>()
        for (song in songs) {
            val hit = keysOf(song).firstNotNullOfOrNull { byKey[it] } ?: continue
            out[song.videoId] = hit
        }
        return out
    }

    /** Most specific first, so a file's own cover wins over its album's. */
    private fun keysOf(song: Song): List<String> = listOfNotNull(
        song.localPath?.substringAfterLast('/')?.substringBeforeLast('.'),
        song.localUri?.substringAfterLast('/')?.takeIf { it.all(Char::isDigit) },
        "${song.artist} - ${song.title}",
        song.title,
        song.albumName?.let { "${song.artist} - $it" },
        song.albumName,
        song.thumbnailUrl?.takeIf { "albumart" in it }?.substringAfterLast('/')?.takeIf { it.all(Char::isDigit) },
    ).map(::key).filter { it.isNotEmpty() }

    private fun key(text: String): String = text.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
}
