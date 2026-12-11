package com.ank.player.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Persistent, best-effort thumbnail cache stored in the app's private cache directory.
 *
 * Android may clear cacheDir at any time, so callers must always be able to regenerate
 * a thumbnail from MediaStore or the original content URI.
 */
internal object ThumbnailDiskCache {
    private const val DIRECTORY_NAME = "ank_video_thumbnails"
    private const val MAX_CACHE_BYTES = 32L * 1024L * 1024L
    private const val JPEG_QUALITY = 82

    private val writeLock = Any()

    fun get(context: Context, key: String): Bitmap? {
        val directory = File(context.cacheDir, DIRECTORY_NAME)
        val file = cacheFile(directory, key)
        if (!file.isFile) return null

        val bitmap = runCatching {
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()

        if (bitmap == null) {
            runCatching { file.delete() }
            return null
        }

        runCatching { file.setLastModified(System.currentTimeMillis()) }
        return bitmap
    }

    fun put(context: Context, key: String, bitmap: Bitmap) {
        synchronized(writeLock) {
            val directory = File(context.cacheDir, DIRECTORY_NAME)
            if (!directory.exists() && !directory.mkdirs()) return@synchronized

            val destination = cacheFile(directory, key)
            if (destination.isFile) {
                runCatching { destination.setLastModified(System.currentTimeMillis()) }
                return@synchronized
            }

            val temporary = File(directory, destination.name + ".tmp")
            try {
                val encoded = FileOutputStream(temporary).use { output ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                }
                if (!encoded) {
                    temporary.delete()
                    return@synchronized
                }

                if (!temporary.renameTo(destination)) {
                    if (destination.exists() && !destination.delete()) {
                        temporary.delete()
                        return@synchronized
                    }
                    if (!temporary.renameTo(destination)) {
                        temporary.copyTo(destination, overwrite = true)
                        temporary.delete()
                    }
                }

                trim(directory)
            } catch (_: Exception) {
                runCatching { temporary.delete() }
            }
        }
    }

    private fun cacheFile(directory: File, key: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
        val fileName = buildString(digest.size * 2) {
            val alphabet = "0123456789abcdef"
            digest.forEach { byte ->
                val value = byte.toInt() and 0xFF
                append(alphabet[value ushr 4])
                append(alphabet[value and 0x0F])
            }
        }
        return File(directory, "$fileName.jpg")
    }

    private fun trim(directory: File) {
        val allFiles = directory.listFiles() ?: return
        allFiles.filter { it.isFile && it.name.endsWith(".tmp") }
            .forEach { runCatching { it.delete() } }

        val thumbnailFiles = directory.listFiles { file ->
            file.isFile && file.extension.equals("jpg", ignoreCase = true)
        } ?: return

        var totalBytes = thumbnailFiles.sumOf { it.length() }
        if (totalBytes <= MAX_CACHE_BYTES) return

        for (file in thumbnailFiles.sortedBy { it.lastModified() }) {
            if (totalBytes <= MAX_CACHE_BYTES) break
            val size = file.length()
            if (file.delete()) {
                totalBytes -= size
            }
        }
    }
}
