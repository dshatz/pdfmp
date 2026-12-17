package com.dshatz.pdfmp

import com.dshatz.kni.annotations.JniCall
import com.dshatz.kni.buffers.ByteBuffer
import com.dshatz.pdfmp.imagebuffer.ImageBuffer
import com.dshatz.pdfmp.source.CustomPdfSourceAdapter
import com.dshatz.pdfmp.source.PdfSource

expect class PdfRenderer: AutoCloseable {

    constructor(source: CustomPdfSourceAdapter)
    constructor(source: PdfSource)

    /** A document in [memory] that pdfium reads in place, e.g. a mapped file. Released when the renderer closes. */
    constructor(memory: ByteBuffer)

    @JniCall
    suspend fun openDocument(): Result<Unit>

    @JniCall
    suspend fun render(page: Int, dimensions: PageDimensions, buffer: ImageBuffer)

    @JniCall
    suspend fun renderTile(tile: PdfTile, buffer: ImageBuffer)

    @JniCall
    suspend fun getPageCount(): Int
    @JniCall
    suspend fun getPageRatio(pageIndex: Int): Float

    override fun close()
}