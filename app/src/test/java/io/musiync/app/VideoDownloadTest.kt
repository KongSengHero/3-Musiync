package io.musiync.app

import io.musiync.app.download.VideoDownload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

class VideoDownloadTest {

    private fun box(type: String, payloadSize: Int): ByteArray {
        val size = 8 + payloadSize
        return byteArrayOf((size shr 24).toByte(), (size shr 16).toByte(), (size shr 8).toByte(), size.toByte()) +
            type.toByteArray(Charsets.ISO_8859_1) + ByteArray(payloadSize)
    }

    private fun moovOf(vararg boxes: ByteArray): Pair<Long, Long>? {
        val file = File.createTempFile("mux", ".mp4").apply { deleteOnExit() }
        file.writeBytes(boxes.reduce { a, b -> a + b })
        return RandomAccessFile(file, "r").use { VideoDownload.lastTopLevelMoov(it) }
    }

    @Test
    fun findsMoovWhenItIsLast() {
        assertEquals(36L to 28L, moovOf(box("ftyp", 12), box("mdat", 8), box("moov", 20)))
    }

    @Test
    fun refusesMoovThatIsNotLast() {
        assertNull(moovOf(box("ftyp", 12), box("moov", 20), box("mdat", 8)))
    }
}
