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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.musiync.app.data.LocalTagEditor
import io.musiync.app.data.LocalTags
import io.musiync.app.data.YtMusicRepository
import io.musiync.app.data.model.SearchFilter
import io.musiync.app.data.model.SearchResult
import io.musiync.app.data.model.Song
import io.musiync.app.data.model.artworkAt
import io.musiync.app.download.LyricsTag
import io.musiync.app.data.ITunesTags
import io.musiync.app.data.TagMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

/**
 * Edits a device file's tags, Musicolet's set plus a YouTube link, and its
 * embedded cover. "Find online" looks the file up on YouTube Music by its
 * title (or cleaned file name) and fills the fields from the match picked;
 * nothing is written until Save.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagEditorSheet(song: Song, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var tags by remember(song.videoId) { mutableStateOf<LocalTags?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // A cover to embed on save: picked from the device, or a match's artwork.
    var newArtwork by remember { mutableStateOf<ByteArray?>(null) }
    var newArtworkUrl by remember { mutableStateOf<String?>(null) }
    var removeArtwork by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var matches by remember { mutableStateOf<List<TagMatch>?>(null) }
    var linking by remember { mutableStateOf(false) }
    var findingLyrics by remember { mutableStateOf(false) }
    var completing by remember { mutableStateOf(false) }

    /** Lyrics for [now]'s title and artist, into the box; false when none were found. */
    suspend fun fetchLyrics(now: LocalTags): Boolean {
        val lookup = song.copy(
            videoId = LocalTagEditor.videoIdOf(now.youtubeUrl) ?: song.videoId,
            title = now.title.ifBlank { song.title },
            artist = now.artist.ifBlank { song.artist },
            albumName = now.album.ifBlank { null },
        )
        val found = LyricsTag.forTrack(lookup) ?: return false
        tags = (tags ?: now).copy(lyrics = found.plain)
        return true
    }

    /**
     * Fills the fields from a picked match, or from the track a pasted link
     * names, then completes it: a YouTube match is topped up from Apple's
     * catalog (year, genre, track and disc numbers, album artist), and the
     * lyrics are looked up when the file has none. Nothing is saved yet.
     */
    fun fillFrom(match: TagMatch, current: LocalTags) {
        var filled = match.applyTo(current)
        tags = filled
        match.artworkUrl?.let { newArtworkUrl = it; newArtwork = null; removeArtwork = false }
        completing = true
        scope.launch {
            if (match.source == TagMatch.Source.YOUTUBE) {
                val query = LocalTagEditor.searchQuery(match.title, match.artist)
                LocalTagEditor.rankMatches(query, ITunesTags.search(query)) { "${it.title} ${it.artist}" }
                    .firstOrNull()
                    ?.let { apple ->
                        filled = apple.applyTo(tags ?: filled, fillOnly = true)
                        tags = filled
                    }
            }
            if ((tags ?: filled).lyrics.isBlank()) fetchLyrics(tags ?: filled)
            completing = false
        }
    }

    LaunchedEffect(song.videoId) {
        LocalTagEditor.read(context, song).fold(
            onSuccess = { tags = it },
            onFailure = { error = it.message ?: "Couldn't read this file's tags" },
        )
    }

    // The user allowed the write: save again, now that it will go through.
    var granted by remember { mutableIntStateOf(0) }
    val access = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) granted++ else saving = false
    }

    fun save() {
        val current = tags ?: return
        saving = true
        scope.launch {
            val artwork = newArtwork ?: newArtworkUrl?.let { url ->
                withContext(Dispatchers.IO) { runCatching { URL(url).openStream().use { it.readBytes() } }.getOrNull() }
            }
            when (val outcome = LocalTagEditor.write(context, song, current, artwork, removeArtwork)) {
                LocalTagEditor.Outcome.Saved -> {
                    Toast.makeText(context, "Tags saved", Toast.LENGTH_SHORT).show()
                    onSaved()
                    onDismiss()
                }
                is LocalTagEditor.Outcome.NeedsAccess -> {
                    access.launch(IntentSenderRequest.Builder(outcome.request).build())
                    return@launch
                }
                is LocalTagEditor.Outcome.Failed -> Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
            }
            saving = false
        }
    }
    LaunchedEffect(granted) { if (granted > 0) save() }

    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            newArtwork = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            newArtworkUrl = null
            removeArtwork = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Edit tags", style = MaterialTheme.typography.titleLarge)
            Text(
                song.localPath?.substringAfterLast('/') ?: song.title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val current = tags
            when {
                error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                current == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else -> {
                    // ---- cover ----
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        val coverModifier = Modifier.size(96.dp).clip(AppCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                        val bytes = newArtwork ?: current.artwork.takeUnless { removeArtwork }
                        val bitmap = remember(bytes) { bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() } }
                        when {
                            newArtworkUrl != null -> AsyncImage(newArtworkUrl, null, contentScale = ContentScale.Crop, modifier = coverModifier)
                            bitmap != null -> Image(bitmap, null, contentScale = ContentScale.Crop, modifier = coverModifier)
                            !removeArtwork && song.thumbnailUrl != null -> AsyncImage(song.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = coverModifier)
                            else -> Box(coverModifier)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(onClick = { pickCover.launch("image/*") }) { Text("Choose cover") }
                            TextButton(onClick = { newArtwork = null; newArtworkUrl = null; removeArtwork = true }) { Text("Remove cover") }
                        }
                    }
                    // ---- find online ----
                    Button(
                        onClick = {
                            searching = true
                            matches = null
                            scope.launch {
                                val query = LocalTagEditor.searchQuery(current.title.ifBlank { song.title }, current.artist)
                                // Songs and videos both: a Nightcore, remix or cover upload is a video, not a song.
                                fun List<SearchResult>?.songs() = orEmpty()
                                    .mapNotNull { r -> (r as? SearchResult.Track)?.song ?: (r as? SearchResult.TopTrack)?.song }
                                val songs = async { YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull().songs() }
                                val videos = async { YtMusicRepository.search(query, SearchFilter.VIDEOS).getOrNull().songs() }
                                // Apple's catalog carries the year, genre and numbers YouTube leaves out.
                                val apple = async { ITunesTags.search(query) }
                                val found = (songs.await().take(5) + videos.await().take(5)).distinctBy { it.videoId }.map(TagMatch::of) +
                                    apple.await().take(5)
                                matches = LocalTagEditor.rankMatches(query, found) { "${it.title} ${it.artist} ${it.album.orEmpty()}" }
                                    .take(10)
                                searching = false
                            }
                        },
                        enabled = !searching,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (searching) "Searching…" else "Find tags online") }
                    if (completing) {
                        Text("Filling in year, genre, numbers and lyrics…", style = MaterialTheme.typography.bodySmall)
                    }
                    matches?.let { found ->
                        if (found.isEmpty()) Text("No match found. Try fixing the title first.", style = MaterialTheme.typography.bodySmall)
                        else Text("Pick the right one, check the fields, then Save:", style = MaterialTheme.typography.bodySmall)
                        found.forEach { match ->
                            MatchRow(match) {
                                fillFrom(match, current)
                                matches = null
                            }
                        }
                        HorizontalDivider()
                    }
                    // ---- fields ----
                    TagField("Title", current.title) { tags = current.copy(title = it) }
                    TagField("Artist", current.artist) { tags = current.copy(artist = it) }
                    TagField("Album", current.album) { tags = current.copy(album = it) }
                    TagField("Album artist", current.albumArtist) { tags = current.copy(albumArtist = it) }
                    TagField("Composer", current.composer) { tags = current.copy(composer = it) }
                    TagField("Genre", current.genre) { tags = current.copy(genre = it) }
                    TagField("Lyricist", current.lyricist) { tags = current.copy(lyricist = it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TagField("Track no.", current.track, number = true, modifier = Modifier.weight(1f)) { tags = current.copy(track = it) }
                        TagField("Disc no.", current.disc, number = true, modifier = Modifier.weight(1f)) { tags = current.copy(disc = it) }
                        TagField("Year", current.year, number = true, modifier = Modifier.weight(1f)) { tags = current.copy(year = it) }
                    }
                    TagField("Comment", current.comment, singleLine = false) { tags = current.copy(comment = it) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TagField("YouTube link", current.youtubeUrl, modifier = Modifier.weight(1f)) { tags = current.copy(youtubeUrl = it) }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(current.youtubeUrl))
                                Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                            },
                            enabled = current.youtubeUrl.isNotBlank(),
                        ) { Icon(Icons.Rounded.ContentCopy, "Copy link") }
                    }
                    // A link pasted in: that exact track's title, artist, album and cover.
                    OutlinedButton(
                        onClick = {
                            val id = LocalTagEditor.videoIdOf(current.youtubeUrl)
                            if (id == null) {
                                Toast.makeText(context, "Paste a YouTube or YouTube Music link first", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            linking = true
                            scope.launch {
                                YtMusicRepository.trackLinks(id).fold(
                                    onSuccess = { fillFrom(TagMatch.of(it).copy(youtubeId = id), tags ?: current) },
                                    onFailure = { Toast.makeText(context, "Couldn't read that link", Toast.LENGTH_SHORT).show() },
                                )
                                linking = false
                            }
                        },
                        enabled = !linking && current.youtubeUrl.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (linking) "Reading link…" else "Fill tags from this link") }
                    // Shown as found, so it can be checked or edited; nothing replaces the file's own until Save.
                    TagField("Lyrics (plain or LRC)", current.lyrics, singleLine = false) { tags = current.copy(lyrics = it) }
                    OutlinedButton(
                        onClick = {
                            findingLyrics = true
                            scope.launch {
                                if (!fetchLyrics(tags ?: current)) {
                                    Toast.makeText(context, "No lyrics found (check that lyrics sources are on in Settings)", Toast.LENGTH_LONG).show()
                                }
                                findingLyrics = false
                            }
                        },
                        enabled = !findingLyrics,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            when {
                                findingLyrics -> "Finding lyrics…"
                                current.lyrics.isBlank() -> "Find lyrics"
                                else -> "Find lyrics again (replaces the box above)"
                            },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Button(onClick = ::save, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                        Text(if (saving) "Saving…" else "Save to file")
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchRow(match: TagMatch, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(AppCornerShape(8.dp)).clickable(onClick = onPick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            match.artworkUrl, null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(AppCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(match.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(match.source.label, match.artist, match.album, match.year, match.durationText).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun TagField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    number: Boolean = false,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        modifier = modifier,
    )
}
