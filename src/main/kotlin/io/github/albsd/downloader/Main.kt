package io.github.albsd.downloader

import kotlinx.coroutines.runBlocking
import java.nio.file.Paths
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val parsed = args.toList().chunked(2).associate { it[0] to it.getOrNull(1) }

    val url = parsed["--url"]
    val outputPath = parsed["--output"]?.let { Paths.get(it) }
    val chunkSize = parsed["--chunk-size"]?.toLongOrNull() ?: (50L * 1024L)
    val numThreads = parsed["--threads"]?.toIntOrNull() ?: Runtime.getRuntime().availableProcessors()

    if (url == null || outputPath == null) {
        System.err.println("Usage: parallel-downloader --url <url> --output <path> [--chunk-size <bytes>] [--threads <n>]")
        exitProcess(1)
    }

    val downloader = ParallelDownloader(chunkSize = chunkSize, numThreads = numThreads)

    val result = runBlocking {
        downloader.download(url, outputPath)
    }

    when (result) {
        is DownloadResult.Success -> println("Downloaded ${result.bytesWritten} bytes to ${result.outputPath} in ${result.chunks} chunk(s)")
        is DownloadResult.Failure -> {
            System.err.println("Download failed: ${result.reason}")
            result.cause?.printStackTrace(System.err)
            System.exit(1)
        }
    }
}
