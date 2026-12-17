package io.musiync.app.download

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import io.musiync.app.data.Http
import io.musiync.app.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

/** Saves a YouTube video's thumbnail at the largest size YouTube has for it. */
object ThumbnailDownload {

    /** Largest first: 1280x720, 640x480, 480x360. A size YouTube never made answers 404. */
    private val SIZES = listOf("maxresdefault" to "HD 1280×720", "sddefault" to "640×480", "hqdefault" to "480×360")

    /** @return the size saved, e.g. "HD 1280×720". Throws with a readable message when nothing could be saved. */
    suspend fun save(context: Context, song: Song): String = withContext(Dispatchers.IO) {
        val (bytes, label) = SIZES.firstNotNullOfOrNull { (name, label) ->
            runCatching {
                Http.client.newCall(Request.Builder().url("https://i.ytimg.com/vi/${song.videoId}/$name.jpg").build())
                    .execute().use { r -> if (r.isSuccessful) r.body?.bytes()?.takeIf { it.isNotEmpty() } else null }
            }.getOrNull()?.let { it to label }
        } ?: error("Couldn't get the thumbnail — check the connection")
        val name = DownloadStore.fileNameFor(song, "jpg")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Musiync")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Couldn't save to Pictures")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Couldn't save to Pictures")
        } else {
            // shortcut: below Android 10 it lands in the app's own Pictures folder (no storage permission asked); move to public Pictures if anyone needs it there.
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Musiync").apply { mkdirs() }
            File(dir, name).writeBytes(bytes)
        }
        label
    }
}
