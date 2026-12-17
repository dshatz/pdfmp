package com.dshatz.pdfmp

import com.dshatz.kni.buffers.ByteBuffer
import com.dshatz.pdfmp.source.PdfSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * A document read from [stream], which this takes ownership of. A [FileInputStream] is memory-mapped and read in
 * place, so its file must not be truncated while the document is open; any other stream is copied to a temporary
 * file first, as PDFs need random access.
 */
fun PdfData.Companion.fromStream(stream: InputStream): PdfData = StreamData(stream)

internal data class StreamData(private val stream: InputStream) : PdfData() {
    override suspend fun createRenderer(context: PlatformContext): PdfRenderer {
        val mapped = (stream as? FileInputStream)?.let {
            val start = it.channel.position()
            it.mappedOrNull(start, it.channel.size() - start)
        }
        return (mapped ?: temporaryCopy(stream)).createRenderer(context)
    }
}

/**
 * [length] bytes of this stream's file from [start], mapped into memory, and closes the stream. Null, leaving the
 * stream open, if they can't be mapped (e.g. a pipe, or over 2 GB).
 */
internal fun FileInputStream.mappedOrNull(start: Long, length: Long): PdfData? {
    if (length !in 1..Int.MAX_VALUE) return null
    val buffer = try {
        channel.map(FileChannel.MapMode.READ_ONLY, start, length)
    } catch (_: IOException) {
        return null
    }
    // The mapping doesn't depend on the channel. It is unmapped when the buffer is garbage-collected.
    close()
    return MappedData(buffer)
}

private class MappedData(private val buffer: MappedByteBuffer) : PdfData() {
    override suspend fun createRenderer(context: PlatformContext) = PdfRenderer(ByteBuffer(buffer))
}

/** Copies [stream] to a temporary file, read in place and deleted when the document closes. */
internal suspend fun temporaryCopy(stream: InputStream): PdfData = withContext(Dispatchers.IO) {
    val file = File.createTempFile("pdfmp", ".pdf")
    try {
        stream.use { input -> file.outputStream().use { input.copyTo(it) } }
    } catch (e: Throwable) {
        file.delete()
        throw e
    }
    SourceData(PdfSource.PdfPath(Path(file.absolutePath), deleteOnClose = true))
}
