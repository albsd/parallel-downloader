package io.github.albsd.downloader

sealed class DownloadResult {
    data class Success(val outputPath: String, val bytesWritten: Long, val chunks: Int) : DownloadResult()
    data class Failure(val reason: String, val cause: Throwable? = null) : DownloadResult()
}
