package io.musiync.app.ui.tags

import io.musiync.app.ui.theme.AppCornerShape
import android.app.Activity
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.musiync.app.data.FolderCovers
import io.musiync.app.data.LocalTagEditor
import io.musiync.app.data.LocalTags
import io.musiync.app.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The tags several files share, set on all of them at once: what is typed in
 * a field replaces that tag in every file, a field left blank leaves each
 * file's own. Track numbers can be written as the files' order on the page,
 * 1 to N — the fix for files whose dates put them out of order.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchTagEditorSheet(songs: List<Song>, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var edits by remember(songs) { mutableStateOf(LocalTags()) }
    var numberTracks by remember { mutableStateOf(false) }
    var cover by remember { mutableStateOf<ByteArray?>(null) }
    // Covers found in a folder of images (Musicolet's .thumbnail and the like), by song id.
    var folderCovers by remember { mutableStateOf<Map<String, Uri>>(emptyMap()) }
    var folderImages by remember { mutableIntStateOf(-1) }
    var done by remember { mutableIntStateOf(-1) }
    val saving = done >= 0

    fun run() {
        done = 0
        scope.launch {
            var failed = 0
            songs.forEachIndexed { index, song ->
                val own = LocalTagEditor.read(context, song).getOrNull()
                if (own == null) {
                    failed++
                } else {
                    fun pick(typed: String, mine: String) = typed.trim().ifEmpty { mine }
                    val merged = own.copy(
                        artist = pick(edits.artist, own.artist),
                        album = pick(edits.album, own.album),
                        albumArtist = pick(edits.albumArtist, own.albumArtist),
                        composer = pick(edits.composer, own.composer),
                        genre = pick(edits.genre, own.genre),
                        lyricist = pick(edits.lyricist, own.lyricist),
                        year = pick(edits.year, own.year),
                        disc = pick(edits.disc, own.disc),
                        comment = pick(edits.comment, own.comment),
                        track = if (numberTracks) (index + 1).toString() else own.track,
                    )
                    val ownCover = folderCovers[song.videoId]?.let { uri ->
                        withContext(Dispatchers.IO) {
                            runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                        }
                    }
                    if (LocalTagEditor.write(context, song, merged, ownCover ?: cover) !is LocalTagEditor.Outcome.Saved) failed++
                }
                done = index + 1
            }
            val saved = songs.size - failed
            Toast.makeText(
                context,
                if (failed == 0) "Saved tags to $saved files" else "Saved $saved, $failed couldn't be changed",
                Toast.LENGTH_LONG,
            ).show()
            onSaved()
            onDismiss()
        }
    }

    // One prompt for every file, then the run; with no such prompt (Android 10 and older) straight to it.
    val access = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) run()
    }
    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            cover = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
        }
    }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree: Uri? ->
        tree ?: return@rememberLauncherForActivityResult
        scope.launch {
            val images = withContext(Dispatchers.IO) { FolderCovers.list(context, tree) }
            val matched = FolderCovers.match(songs, images.keys)
            folderImages = images.size
            folderCovers = matched.mapValues { (_, name) -> images.getValue(name) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Edit tags of ${songs.size} files", style = MaterialTheme.typography.titleLarge)
            Text(
                "Only fields you fill in are changed. Blank keeps each file's own.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val bitmap = remember(cover) { cover?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() } }
                val box = Modifier.size(72.dp).clip(AppCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                if (bitmap != null) Image(bitmap, null, contentScale = ContentScale.Crop, modifier = box) else Box(box)
                Column {
                    OutlinedButton(onClick = { pickCover.launch("image/*") }, enabled = !saving) {
                        Text(if (cover == null) "Cover for all (optional)" else "Change cover")
                    }
                    if (cover != null) TextButton(onClick = { cover = null }) { Text("Keep each file's cover") }
                }
            }
            OutlinedButton(onClick = { pickFolder.launch(null) }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                Text("Covers from a folder (e.g. Musicolet's .thumbnail)")
            }
            if (folderImages >= 0) {
                Text(
                    if (folderCovers.isEmpty()) {
                        "None of the $folderImages images there are named after these songs, their titles or albums."
                    } else {
                        "Found a cover for ${folderCovers.size} of ${songs.size} songs. Those get their own cover on Save."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TagField("Artist", edits.artist) { edits = edits.copy(artist = it) }
            TagField("Album", edits.album) { edits = edits.copy(album = it) }
            TagField("Album artist", edits.albumArtist) { edits = edits.copy(albumArtist = it) }
            TagField("Composer", edits.composer) { edits = edits.copy(composer = it) }
            TagField("Genre", edits.genre) { edits = edits.copy(genre = it) }
            TagField("Lyricist", edits.lyricist) { edits = edits.copy(lyricist = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TagField("Year", edits.year, number = true, modifier = Modifier.weight(1f)) { edits = edits.copy(year = it) }
                TagField("Disc no.", edits.disc, number = true, modifier = Modifier.weight(1f)) { edits = edits.copy(disc = it) }
            }
            TagField("Comment", edits.comment, singleLine = false) { edits = edits.copy(comment = it) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Number tracks 1 to ${songs.size}", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "In the order they're shown now: \"${songs.first().title}\" becomes 1",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = numberTracks, onCheckedChange = { numberTracks = it }, enabled = !saving)
            }
            if (saving) {
                LinearProgressIndicator(progress = { done.toFloat() / songs.size }, modifier = Modifier.fillMaxWidth())
                Text("Saving $done of ${songs.size}…", style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val request = LocalTagEditor.batchAccessRequest(context, songs)
                    if (request != null) access.launch(IntentSenderRequest.Builder(request).build()) else run()
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save to ${songs.size} files") }
        }
    }
}
