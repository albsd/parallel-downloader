package io.github.albsd.downloader

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import java.net.http.HttpClient
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ParallelDownloaderTest {

    private lateinit var server: MockWebServer
    private lateinit var downloader: ParallelDownloader

    @BeforeTest
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @AfterTest
    fun tearDown() {
        server.shutdown()
    }

    private fun rangeDispatcher(sourceBytes: ByteArray): Dispatcher {
        return object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") {
                    return MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Length", sourceBytes.size.toString())
                        .addHeader("Accept-Ranges", "bytes")
                }

                val rangeHeader = request.getHeader("Range")
                    ?: return MockResponse().setResponseCode(400)

                val match = Regex("""bytes=(\d+)-(\d+)""").matchEntire(rangeHeader)
                    ?: return MockResponse().setResponseCode(400)

                val start = match.groupValues[1].toLong()
                val end = match.groupValues[2].toLong()

                if (start > end || start >= sourceBytes.size) {
                    return MockResponse().setResponseCode(416)
                }

                val actualEnd = minOf(end, sourceBytes.size.toLong() - 1)
                val slice = sourceBytes.copyOfRange(start.toInt(), actualEnd.toInt() + 1)

                val buffer = Buffer().write(slice)
                return MockResponse()
                    .setResponseCode(206)
                    .addHeader("Content-Range", "bytes $start-$actualEnd/${sourceBytes.size}")
                    .setBody(buffer)
            }
        }
    }

    @Test
    fun `multiple chunks`() = runTest {
        val sourceBytes = ByteArray(3072) { it.toByte() }
        server.dispatcher = rangeDispatcher(sourceBytes)

        downloader = ParallelDownloader(
            httpClient = HttpClient.newHttpClient(),
            chunkSize = 1024
        )

        val outputFile = Files.createTempFile("dl-test", ".bin")
        try {
            val url = server.url("/file.bin").toString()
            val result = downloader.download(url, outputFile)

            assertIs<DownloadResult.Success>(result)
            assertEquals(3072L, result.bytesWritten)

            val written = Files.readAllBytes(outputFile)
            assertContentEquals(sourceBytes, written)

            assertEquals(4, server.requestCount)
        } finally {
            Files.deleteIfExists(outputFile)
        }
    }

    @Test
    fun `single-chunk file`() = runTest {
        val sourceBytes = ByteArray(500) { (it * 2).toByte() }
        server.dispatcher = rangeDispatcher(sourceBytes)

        downloader = ParallelDownloader(
            httpClient = HttpClient.newHttpClient(),
            chunkSize = 1024
        )

        val outputFile = Files.createTempFile("dl-test", ".bin")
        try {
            val url = server.url("/file.bin").toString()
            val result = downloader.download(url, outputFile)

            assertIs<DownloadResult.Success>(result)
            assertEquals(500L, result.bytesWritten)

            val written = Files.readAllBytes(outputFile)
            assertContentEquals(sourceBytes, written)

            assertEquals(2, server.requestCount)
        } finally {
            Files.deleteIfExists(outputFile)
        }
    }

    @Test
    fun `chunk request errors`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return if (request.method == "HEAD") {
                    MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Length", "1024")
                        .addHeader("Accept-Ranges", "bytes")
                } else {
                    MockResponse().setResponseCode(400)
                }
            }
        }

        downloader = ParallelDownloader(
            httpClient = HttpClient.newHttpClient(),
            chunkSize = 1024
        )

        val outputFile = Files.createTempFile("dl-test", ".bin")
        try {
            val url = server.url("/file.bin").toString()
            val result = downloader.download(url, outputFile)

            assertIs<DownloadResult.Failure>(result)
        } finally {
            Files.deleteIfExists(outputFile)
        }
    }

    @Test
    fun `server does not support range requests`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Length", "1024")
            }
        }

        downloader = ParallelDownloader(
            httpClient = HttpClient.newHttpClient(),
            chunkSize = 1024
        )

        val outputFile = Files.createTempFile("dl-test", ".bin")
        try {
            val url = server.url("/file.bin").toString()
            val result = downloader.download(url, outputFile)

            assertIs<DownloadResult.Failure>(result)
            assertEquals(1, server.requestCount)
        } finally {
            Files.deleteIfExists(outputFile)
        }
    }

    @Test
    fun `remainder in last chunk`() = runTest {
        val sourceBytes = ByteArray(3073) { it.toByte() }
        server.dispatcher = rangeDispatcher(sourceBytes)

        downloader = ParallelDownloader(
            httpClient = HttpClient.newHttpClient(),
            chunkSize = 1024
        )

        val outputFile = Files.createTempFile("dl-test", ".bin")
        try {
            val url = server.url("/file.bin").toString()
            val result = downloader.download(url, outputFile)

            assertIs<DownloadResult.Success>(result)
            assertEquals(3073L, result.bytesWritten)

            val written = Files.readAllBytes(outputFile)
            assertContentEquals(sourceBytes, written)

            assertEquals(5, server.requestCount)
        } finally {
            Files.deleteIfExists(outputFile)
        }
    }

    @Test
    fun `non-divisible file size`() = runTest {
        val sourceBytes = ByteArray(2500) { it.toByte() }
        server.dispatcher = rangeDispatcher(sourceBytes)

        downloader = ParallelDownloader(
            httpClient = HttpClient.newHttpClient(),
            chunkSize = 1024
        )

        val outputFile = Files.createTempFile("dl-test", ".bin")
        try {
            val url = server.url("/file.bin").toString()
            val result = downloader.download(url, outputFile)

            assertIs<DownloadResult.Success>(result)

            val written = Files.readAllBytes(outputFile)
            assertContentEquals(sourceBytes, written)
        } finally {
            Files.deleteIfExists(outputFile)
        }
    }
}
