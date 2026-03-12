package io.github.albsd.downloader

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChunkCalculationTest {

    private fun downloader(chunkSize: Long = 1024L) = ParallelDownloader(chunkSize = chunkSize)

    @Test
    fun `zero length`() {
        val chunks = downloader().calculateChunks(0)
        assertTrue(chunks.isEmpty())
    }

    @Test
    fun `content smaller than chunk size`() {
        val chunks = downloader(chunkSize = 1024).calculateChunks(500)
        assertEquals(1, chunks.size)
        assertEquals(0, chunks[0].index)
        assertEquals(0L, chunks[0].start)
        assertEquals(499L, chunks[0].end)
    }

    @Test
    fun `content fills only one chunk`() {
        val chunks = downloader(chunkSize = 1024).calculateChunks(1024)
        assertEquals(1, chunks.size)
        assertEquals(0L, chunks[0].start)
        assertEquals(1023L, chunks[0].end)
    }

    @Test
    fun `evenly divisible into chunks`() {
        val chunks = downloader(chunkSize = 1024).calculateChunks(2048)
        assertEquals(2, chunks.size)

        assertEquals(0, chunks[0].index)
        assertEquals(0L, chunks[0].start)
        assertEquals(1023L, chunks[0].end)

        assertEquals(1, chunks[1].index)
        assertEquals(1024L, chunks[1].start)
        assertEquals(2047L, chunks[1].end)
    }

    @Test
    fun `remainder in last chunk`() {
        val chunks = downloader(chunkSize = 1024).calculateChunks(1025)
        assertEquals(2, chunks.size)

        assertEquals(0L, chunks[0].start)
        assertEquals(1023L, chunks[0].end)

        assertEquals(1024L, chunks[1].start)
        assertEquals(1024L, chunks[1].end)
    }

    @Test
    fun `chunk ranges cover entire content`() {
        val contentLength = 5000L
        val chunks = downloader(chunkSize = 1024).calculateChunks(contentLength)

        chunks.forEachIndexed { i, chunk ->
            assertEquals(i, chunk.index)
            if (i < chunks.size - 1) {
                assertEquals(chunks[i].end + 1, chunks[i + 1].start)
            }
        }
        assertEquals(contentLength - 1, chunks.last().end)
    }
}
