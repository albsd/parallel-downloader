package io.github.albsd.downloader

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.net.http.HttpClient
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FileMetadataTest {

    private lateinit var server: MockWebServer
    private lateinit var downloader: ParallelDownloader

    @BeforeTest
    fun setUp() {
        server = MockWebServer()
        server.start()
        downloader = ParallelDownloader(httpClient = HttpClient.newHttpClient())
    }

    @AfterTest
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `correct headers`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", "1024")
                .addHeader("Accept-Ranges", "bytes")
        )

        val url = server.url("/file.bin").toString()
        val metadata = downloader.fetchMetadata(url)

        assertEquals(1024L, metadata.contentLength)
        assertTrue(metadata.acceptsRanges)

        val recorded = server.takeRequest()
        assertEquals("HEAD", recorded.method)
    }

    @Test
    fun `missing Accept-Ranges header`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", "2048")
        )

        val url = server.url("/file.bin").toString()
        val metadata = downloader.fetchMetadata(url)

        assertEquals(2048L, metadata.contentLength)
        assertFalse(metadata.acceptsRanges)

        val recorded = server.takeRequest()
        assertEquals("HEAD", recorded.method)
    }

    @Test
    fun `missing Content-Length`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .removeHeader("Content-Length")
                .addHeader("Accept-Ranges", "bytes")
        )

        val url = server.url("/file.bin").toString()
        assertFailsWith<IllegalStateException> {
            downloader.fetchMetadata(url)
        }

        val recorded = server.takeRequest()
        assertEquals("HEAD", recorded.method)
    }

    @Test
    fun `Accept-Ranges none`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", "512")
                .addHeader("Accept-Ranges", "none")
        )

        val url = server.url("/file.bin").toString()
        val metadata = downloader.fetchMetadata(url)

        assertFalse(metadata.acceptsRanges)
    }
}
