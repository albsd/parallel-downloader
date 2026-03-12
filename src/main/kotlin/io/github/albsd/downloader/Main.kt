package io.github.albsd.downloader

import kotlinx.coroutines.runBlocking
import java.nio.file.Paths

fun main(args: Array<String>) {
    if (args.size < 2) {
        System.err.println("Usage:  parallel-downloader <url> <output-path> [chunk-size-bytes] [num-threads]")
        System.exit(1)
    }

    val url = args[0]
    val outputPath = Paths.get(args[1])
    val chunkSize = args.getOrNull(2)?.toLongOrNull() ?: (1024L * 1024L)
    val numThreads = args.getOrNull(3)?.toIntOrNull() ?: Runtime.getRuntime().availableProcessors()


    val downloader = ParallelDownloader(chunkSize = chunkSize, numThreads = numThreads)


    val result = runBlocking {
        downloader.download(url, outputPath)
    }

    when (result) {
        is DownloadResult.Success -> println("Downloaded ${result.bytesWritten} bytes to ${result.outputPath}")
        is DownloadResult.Failure -> {
            System.err.println("Download failed: ${result.reason}")
            result.cause?.printStackTrace(System.err)
            System.exit(1)
        }
    }
}
