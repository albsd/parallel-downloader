package io.github.albsd.downloader

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.channels.FileChannel
import java.nio.ByteBuffer
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.concurrent.Semaphore

class ParallelDownloader(
    private val httpClient: HttpClient = HttpClient.newHttpClient(),
    private val chunkSize: Long = 1024L * 1024L,
    private val numThreads: Int = Runtime.getRuntime().availableProcessors()
) {

    fun fetchMetadata(url: String): FileMetadata {
        val request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .method("HEAD", HttpRequest.BodyPublishers.noBody())
            .build()

        val response = httpClient.send(request, HttpResponse.BodyHandlers.discarding())

        val contentLength = response.headers().firstValue("Content-Length")
            .orElseThrow { IllegalStateException("Server did not return Content-Length header") }
            .toLong()

        val acceptsRanges = response.headers().firstValue("Accept-Ranges")
            .map { it.equals("bytes", ignoreCase = true) }
            .orElse(false)

        return FileMetadata(contentLength, acceptsRanges)
    }

    fun calculateChunks(contentLength: Long): List<ChunkInfo> {
        if (contentLength <= 0) return emptyList()

        val chunks = mutableListOf<ChunkInfo>()
        var index = 0
        var start = 0L

        while (start < contentLength) {
            val end = minOf(start + chunkSize - 1, contentLength - 1)
            chunks.add(ChunkInfo(index, start, end))
            start = end + 1
            index++
        }

        return chunks
    }

    private suspend fun downloadChunk(url: String, chunk: ChunkInfo, channel: FileChannel) = withContext(Dispatchers.IO) {
            val request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Range", "bytes=${chunk.start}-${chunk.end}")
                .GET()
                .build()

            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray())

            if (response.statusCode() != 206) {
                // println("Status code: ${response.statusCode()}")
                throw IllegalStateException("Status code: ${response.statusCode()}") 
            }

            val data = response.body()

            val buffer = ByteBuffer.wrap(data)

            channel.write(buffer, chunk.start.toLong())
        }

    suspend fun download(url: String, outputPath: Path): DownloadResult {
        return try {

            val metadata = fetchMetadata(url)

            if (!metadata.acceptsRanges) {
                return DownloadResult.Failure("Server does not support range requests (Accept-Ranges: bytes not present)")
            }

            val chunks = calculateChunks(metadata.contentLength)

            val channel = FileChannel.open(outputPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE)

            try {
                channel.truncate(metadata.contentLength)

                val semaphore = Semaphore(numThreads)

                coroutineScope {
                    chunks.map {
                        chunk -> 
                            async(Dispatchers.IO) {
                                semaphore.acquire()
                                try {
                                    downloadChunk(url, chunk, channel)
                                } finally {
                                    semaphore.release()
                                }
                            }
                    }.awaitAll()
                }
            } finally {
                channel.close()
            }

            DownloadResult.Success(outputPath.toString(), metadata.contentLength)
        } catch (e: Exception) {
            DownloadResult.Failure(e.message ?: "Unknown error", e)
        }
    }
}
