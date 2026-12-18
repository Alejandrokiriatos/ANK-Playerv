package com.ank.player.downloads

import java.net.URI

object DownloadRules {
    fun isYouTubeUrl(raw: String): Boolean {
        val host = runCatching { URI(raw.trim()).host?.lowercase() }.getOrNull() ?: return false
        return host == "youtu.be" ||
            host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtube-nocookie.com" ||
            host.endsWith(".youtube-nocookie.com")
    }

    fun validateDirectVideoUrl(raw: String): String? {
        val value = raw.trim()
        val uri = runCatching { URI(value) }.getOrNull()
            ?: return "Escribe un enlace válido."
        if (uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) {
            return "El enlace debe comenzar con http:// o https://."
        }
        if (isYouTubeUrl(value)) {
            return "YouTube se reproduce desde su sitio oficial; la descarga sin conexión debe usar las opciones oficiales del servicio. Esta cola admite enlaces directos a archivos de vídeo."
        }
        return null
    }

    /**
     * Keeps a small amount of free storage for Android and the app while a
     * download is being written. A zero/unknown remaining size is checked
     * incrementally by the worker instead.
     */
    fun hasEnoughStorage(availableBytes: Long, remainingBytes: Long, reserveBytes: Long = 8L * 1024L * 1024L): Boolean {
        if (remainingBytes < 0L) return true
        if (availableBytes < 0L || reserveBytes < 0L) return false
        // Subtract the reserve instead of adding it to remainingBytes, which
        // avoids Long overflow for unusually large server-reported files.
        return availableBytes >= reserveBytes && availableBytes - reserveBytes >= remainingBytes
    }

    fun progressPercent(downloaded: Long, total: Long): Int {
        if (total <= 0L) return 0
        return ((downloaded.coerceAtLeast(0L) * 100L) / total)
            .coerceIn(0L, 100L)
            .toInt()
    }

    fun safeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_")
            .trim('.', ' ')
            .take(100)
        return cleaned.ifBlank { "video-descargado" }
    }
}
