package com.ank.player.downloads

import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class DirectMediaInfo(
    val sizeBytes: Long?,
    val mimeType: String?,
    val supportsResume: Boolean,
    val fileName: String
)

object DirectMediaInspector {
    fun inspect(rawUrl: String): DirectMediaInfo {
        DownloadRules.validateDirectVideoUrl(rawUrl)?.let { throw IllegalArgumentException(it) }
        val head = open(rawUrl, "HEAD")
        try {
            val code = head.responseCode
            if (code in 200..299) {
                return buildInfo(rawUrl, head, head.getHeaderField("Content-Length")?.toLongOrNull())
            }
            if (code != HttpURLConnection.HTTP_BAD_METHOD && code != HttpURLConnection.HTTP_NOT_IMPLEMENTED) {
                throw IllegalStateException("El servidor respondió HTTP $code al consultar el archivo.")
            }
        } finally {
            head.disconnect()
        }

        val ranged = open(rawUrl, "GET").apply { setRequestProperty("Range", "bytes=0-0") }
        try {
            val code = ranged.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("No se pudo consultar el tamaño del archivo (HTTP $code).")
            }
            val contentRange = ranged.getHeaderField("Content-Range")
            val totalFromRange = contentRange?.substringAfterLast("/")?.toLongOrNull()
            val length = totalFromRange ?: ranged.getHeaderField("Content-Length")?.toLongOrNull()
            return buildInfo(rawUrl, ranged, length)
        } finally {
            ranged.disconnect()
        }
    }

    private fun open(rawUrl: String, method: String): HttpURLConnection {
        return (URL(rawUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 15_000
            requestMethod = method
            setRequestProperty("User-Agent", "ANK-Player/0.5 Android")
        }
    }

    private fun buildInfo(url: String, connection: HttpURLConnection, size: Long?): DirectMediaInfo {
        val mime = connection.contentType?.substringBefore(";")?.trim()?.lowercase(Locale.US)
        val extension = url.substringBefore("?").substringAfterLast("/", "")
            .substringAfterLast(".", "").lowercase(Locale.US)
        val extensionLooksVideo = extension in setOf("mp4", "m4v", "mov", "mkv", "webm", "avi")
        if (mime?.startsWith("text/") == true || mime?.contains("html") == true ||
            (mime?.startsWith("video/") != true && !extensionLooksVideo)
        ) {
            throw IllegalArgumentException("El enlace no parece apuntar a un archivo de vídeo directo.")
        }
        val acceptsRanges = connection.getHeaderField("Accept-Ranges")
            ?.contains("bytes", ignoreCase = true) == true ||
            connection.getHeaderField("Content-Range")?.startsWith("bytes ", ignoreCase = true) == true
        val fileName = url.substringBefore("?").substringAfterLast("/").ifBlank { "video" }
        return DirectMediaInfo(size?.takeIf { it >= 0L }, mime, acceptsRanges, fileName)
    }
}
