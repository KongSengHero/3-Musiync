package io.musiync.app.download

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrVideoStream
import com.metrolist.innertubex.sabr.findSabrProtocolException
import kotlinx.coroutines.CancellationException
import io.musiync.app.data.DebugLog as Log
import io.musiync.app.data.Http
import io.musiync.app.data.SongInfoRepository
import io.musiync.app.data.innertube.InnerTubeXResolver
import io.musiync.app.data.innertube.StreamResolver
import io.musiync.app.data.model.Song
import io.musiync.app.data.settings.DownloadQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

/** What one download tap asked for: the audio rung, and a picture height when it is a video. */
data class DownloadChoice(val audio: DownloadQuality, val videoHeight: Int? = null)

/**
 * A video download: YouTube's video-only stream and the track's own audio,
 * muxed by the platform's [MediaMuxer] into one file any player opens —
 * MP4 when the picture is H.264/AV1 (paired with AAC), WebM when it is VP9
 * (paired with Opus), since each muxer only takes its own codecs.
 */
internal object VideoDownload {

    private const val TAG = "BitChord"
    const val BADGE_PREFIX = "VIDEO · "
    private const val CHUNK_BYTES = 2L * 1024 * 1024
    private const val BUFFER_BYTES = 64 * 1024
    private const val MAX_REFUSED_CLIENTS = 4
    private const val MAX_IN_MEMORY_TAG_BYTES = 48L * 1024 * 1024
    private val REFUSAL_CODES = setOf(403, 404, 410)

    /** The route for [track] at up to [height], or null when YouTube has no picture for it. */
    suspend fun route(context: Context, track: Song, height: Int, audio: DownloadQuality): Downloads.Route? {
        val id = track.videoId
        val stream = extract(id, height, emptySet()) ?: return null
        val webm = "webm" in stream.mimeType
        val extension = if (webm) "webm" else "mp4"
        Log.d(TAG, "video download $id: ${stream.height}p ${stream.mimeType}${if (stream.sabr != null) " (SABR)" else ""}")
        return Downloads.Route(
            extension = extension,
            mimeType = "video/$extension",
            describe = "${stream.height}p ${stream.mimeType}",
            downloadFormat = "$BADGE_PREFIX${stream.height}p",
            taggable = false,
            write = { sink, onProgress -> write(context, track, height, stream, audio, webm, sink, onProgress) },
        )
    }

    private suspend fun extract(id: String, height: Int, skip: Set<String>) = withContext(Dispatchers.IO) {
        try {
            InnerTubeXResolver.extractVideo(id, height, skip)
        } catch (e: StreamResolveException) {
            if (e.reason != StreamResolveException.Reason.AGE_RESTRICTED) throw e
            InnerTubeXResolver.extractVideo(id, height, skip, ageRestricted = true)
        }
    }

    /**
     * The picture into [file], moving on to InnerTubeX's next client when one is
     * refused — a 403, or a SABR stream that turns protected and wants an
     * attestation token this client can't give. Same recovery as the video
     * player's; the replacement must keep the container the file was named for.
     */
    private suspend fun fetchPicture(
        id: String,
        height: Int,
        first: InnerTubeXResolver.VideoStream,
        webm: Boolean,
        file: File,
        onProgress: (Float) -> Unit,
    ) {
        var stream = first
        val skip = HashSet<String>()
        while (true) {
            try {
                if (stream.sabr != null) fetchSabr(stream, file, onProgress)
                else fetchRanged(stream.url, stream.headers, file, onProgress)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e !is Refused && e.findSabrProtocolException() == null) throw e
                skip += stream.profileId
                Log.w(TAG, "video download $id: ${stream.profileId} refused (${e.message}); asking the next client")
                InnerTubeXResolver.onVideoRefused()
                var next: InnerTubeXResolver.VideoStream? = null
                while (next == null && skip.size <= MAX_REFUSED_CLIENTS) {
                    val candidate = extract(id, height, skip) ?: break
                    if (("webm" in candidate.mimeType) == webm) next = candidate else skip += candidate.profileId
                }
                stream = next ?: throw e
            }
        }
    }

    /** googlevideo turned a URL away; the next client may not be. */
    private class Refused(message: String) : Exception(message)

    private suspend fun write(
        context: Context,
        track: Song,
        height: Int,
        stream: InnerTubeXResolver.VideoStream,
        audio: DownloadQuality,
        webm: Boolean,
        sink: OutputStream,
        onProgress: (Long, Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val id = track.videoId
        val dir = File(context.cacheDir, "video-downloads").apply { mkdirs() }
        val picture = File(dir, "$id.video")
        val sound = File(dir, "$id.audio")
        val muxed = File(dir, "$id.out")
        // Picture is most of the bytes: 0-85%, sound 85-95%, mux the rest.
        fun report(fraction: Float) = onProgress((fraction * 1000).toLong().coerceIn(0, 1000), 1000)
        try {
            fetchPicture(id, height, stream, webm, picture) { report(it * 0.85f) }

            val audioStream = StreamResolver.resolveForDownload(id, audio.maxKbps, requireM4a = !webm)
            if (webm && audioStream.downloadExtension != "webm") error("No Opus sound to pair with this VP9 video")
            sound.outputStream().use { out ->
                Downloader.fetch(id, audioStream, audio.maxKbps, !webm, out) { w, t -> report(0.85f + 0.10f * w / t) }
            }
            mux(picture, sound, muxed, webm)
            report(1f)
            writeTagged(context, track, muxed, webm, sink)
            sink.flush()
        } finally {
            picture.delete()
            sound.delete()
            muxed.delete()
        }
    }

    /** [file] into [sink] with the video's title, channel, upload date, description, link and thumbnail as tags. */
    private suspend fun writeTagged(context: Context, track: Song, file: File, webm: Boolean, sink: OutputStream) {
        val info = SongInfoRepository.load(track.copy(localUri = null, isVideo = true))
        val cover = runCatching { MediaTagger.artworkFor(context, track) }.getOrNull()
        if (webm) {
            // shortcut: WebmTagger works in memory, so a WebM over 48 MB saves untagged; upgrade with a streaming WebM tagger.
            if (file.length() <= MAX_IN_MEMORY_TAG_BYTES) {
                sink.write(WebmTagger.tag(file.readBytes(), track.title, track.artist, null, null, cover?.bytes, cover?.mime ?: "image/jpeg"))
            } else {
                Log.w(TAG, "video download ${track.videoId}: ${file.length()}B WebM saved without tags")
                file.inputStream().use { it.copyTo(sink, BUFFER_BYTES) }
            }
            return
        }
        val udta = Mp4Tagger.videoUdta(
            title = track.title,
            channel = track.artist,
            date = info.published,
            description = info.description,
            url = "https://www.youtube.com/watch?v=${track.videoId}",
            cover = cover?.bytes,
            coverIsPng = cover?.mime == "image/png",
        )
        RandomAccessFile(file, "r").use { raf ->
            val moov = lastTopLevelMoov(raf)
            if (udta == null || moov == null) {
                Log.w(TAG, "video download ${track.videoId}: moov is not the last box; saved without tags")
                copyRange(raf, 0, raf.length(), sink)
                return
            }
            copyRange(raf, 0, moov.first, sink)
            val size = moov.second + udta.size
            sink.write(byteArrayOf((size shr 24).toByte(), (size shr 16).toByte(), (size shr 8).toByte(), size.toByte()))
            sink.write("moov".toByteArray(Charsets.ISO_8859_1))
            copyRange(raf, moov.first + 8, moov.first + moov.second, sink)
            sink.write(udta)
        }
    }

    /** Offset and size of `moov` when it is the file's last top-level box with a plain 32-bit header, else null. */
    internal fun lastTopLevelMoov(raf: RandomAccessFile): Pair<Long, Long>? {
        val length = raf.length()
        var offset = 0L
        var last: Triple<Long, Long, String>? = null
        while (offset + 8 <= length) {
            raf.seek(offset)
            val size32 = raf.readInt().toLong() and 0xFFFFFFFFL
            val type = ByteArray(4).also { raf.readFully(it) }.toString(Charsets.ISO_8859_1)
            val size = when (size32) {
                0L -> length - offset
                1L -> raf.readLong().takeIf { it > 0 } ?: return null
                else -> size32
            }
            if (size < 8) return null
            last = Triple(offset, if (size32 == 1L) -1L else size, type)
            offset += size
        }
        val (at, size, type) = last ?: return null
        // Room left for the tags under the 32-bit size the rewritten header gets.
        return if (type == "moov" && size > 0 && at + size == length && size + 64_000_000L <= 0xFFFFFFFFL) at to size else null
    }

    private fun copyRange(raf: RandomAccessFile, from: Long, to: Long, sink: OutputStream) {
        raf.seek(from)
        val buffer = ByteArray(BUFFER_BYTES)
        var left = to - from
        while (left > 0) {
            val read = raf.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            if (read == -1) error("Video file ended early")
            sink.write(buffer, 0, read)
            left -= read
        }
    }

    /** A googlevideo URL fetched in ranges, which is what keeps it from being paced to playback speed. */
    private suspend fun fetchRanged(url: String, headers: Map<String, String>, file: File, onProgress: (Float) -> Unit) {
        val total = url.toHttpUrlOrNull()?.queryParameter("clen")?.toLongOrNull()?.takeIf { it > 0 }
        file.outputStream().use { out ->
            if (total == null) {
                Downloader.fetchDirect(url, headers, out) { w, t -> onProgress(w.toFloat() / t) }
                return
            }
            var position = 0L
            val buffer = ByteArray(BUFFER_BYTES)
            while (position < total) {
                coroutineContext.ensureActive()
                val end = minOf(position + CHUNK_BYTES, total) - 1
                val request = Request.Builder().url(url)
                    .apply { headers.forEach { (k, v) -> header(k, v) } }
                    .header("Range", "bytes=$position-$end")
                    .build()
                Http.client.newCall(request).execute().use { response ->
                    if (response.code in REFUSAL_CODES) throw Refused("HTTP ${response.code}")
                    if (response.code !in 200..299) error("Video download failed (HTTP ${response.code})")
                    val source = response.body?.byteStream() ?: error("Video download failed: empty response")
                    val before = position
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = source.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        position += read
                        onProgress(position.toFloat() / total)
                    }
                    if (position == before) error("Video download stalled at ${position}B")
                }
            }
        }
    }

    /**
     * A SABR-only picture: its chunks written at their byte offsets, which
     * rebuilds the original file. The position reported back is the end of
     * what has arrived, so the server keeps sending rather than waiting for a
     * player to catch up.
     */
    @OptIn(ExperimentalSabrApi::class)
    private suspend fun fetchSabr(stream: InnerTubeXResolver.VideoStream, file: File, onProgress: (Float) -> Unit) {
        val bootstrap = stream.sabr ?: return
        val total = bootstrap.selectedVideoContentLengthBytes?.takeIf { it > 0 }
        var reachedMs = 0L
        val seen = HashMap<Long, Int>()
        var written = 0L
        RandomAccessFile(file, "rw").use { out ->
            out.setLength(0)
            try {
                SabrVideoStream(
                    httpClient = InnerTubeXResolver.sabrHttp,
                    bootstrap = bootstrap,
                    playbackPositionMs = { reachedMs },
                    initialPlayerTimeMs = 0L,
                    logger = InnerTubeXResolver.itxLogger,
                ).chunks().collect { chunk ->
                    coroutineContext.ensureActive()
                    out.seek(chunk.startRange)
                    out.write(chunk.data)
                    if (seen.put(chunk.startRange, chunk.data.size) == null) written += chunk.data.size
                    val end = (chunk.startMs ?: 0L) + (chunk.durationMs ?: 0L)
                    if (end > reachedMs) reachedMs = end
                    if (total != null) {
                        onProgress(written.toFloat() / total)
                        if (written >= total) throw Finished()
                    } else if (bootstrap.durationMs > 0) {
                        onProgress(reachedMs.toFloat() / bootstrap.durationMs)
                    }
                }
            } catch (_: Finished) {
            }
        }
        if (total != null && written < total) error("Video download stopped at ${written}B of $total — try again")
    }

    /** Thrown to stop collecting once every byte is in; the flow may not end on its own. */
    private class Finished : Exception()

    /** Interleaves the two inputs' samples by time into one file. */
    internal fun mux(video: File, audio: File, out: File, webm: Boolean) {
        val muxer = MediaMuxer(
            out.path,
            if (webm) MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM else MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
        )
        val extractors = mutableListOf<MediaExtractor>()
        try {
            val inputs = listOf(video to "video/", audio to "audio/").map { (file, kind) ->
                val extractor = MediaExtractor().also { extractors += it }
                extractor.setDataSource(file.path)
                val track = (0 until extractor.trackCount).firstOrNull {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(kind)
                } ?: error("The downloaded ${kind.trimEnd('/')} has no track")
                extractor.selectTrack(track)
                val format = extractor.getTrackFormat(track)
                val muxTrack = runCatching { muxer.addTrack(format) }.getOrElse {
                    error("This device can't save ${format.getString(MediaFormat.KEY_MIME)} video — try another quality")
                }
                extractor to muxTrack
            }
            muxer.start()
            val buffer = ByteBuffer.allocate(8 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                val (extractor, track) = inputs.filter { it.first.sampleTime >= 0 }.minByOrNull { it.first.sampleTime } ?: break
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) {
                    extractor.advance()
                    continue
                }
                val key = extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
                info.set(0, size, extractor.sampleTime, if (key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                muxer.writeSampleData(track, buffer, info)
                extractor.advance()
            }
            muxer.stop()
        } finally {
            extractors.forEach { it.release() }
            runCatching { muxer.release() }
        }
    }
}
