package com.ank.player.downloads

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

class VideoDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val source = inputData.getString(KEY_URL).orEmpty()
        val title = inputData.getString(KEY_TITLE).orEmpty()
        DownloadRules.validateDirectVideoUrl(source)?.let {
            return Result.failure(workDataOf(KEY_ERROR to it))
        }

        return try {
            withContext(Dispatchers.IO) {
                downloadAndSave(source, title)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (io: IOException) {
            Result.retry()
        } catch (error: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (error.localizedMessage ?: "No se pudo completar la descarga.")))
        }
    }

    private suspend fun downloadAndSave(source: String, requestedTitle: String): Result {
        val directory = File(applicationContext.filesDir, "ank-downloads").apply { mkdirs() }
        val key = sha256(source)
        val partial = File(directory, "$key.part")
        val connection = (URL(source).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "ANK-Player/0.5 Android")
            if (partial.exists() && partial.length() > 0L) {
                setRequestProperty("Range", "bytes=" + partial.length() + "-")
            }
        }

        return try {
            val response = connection.responseCode
            if (response == 408 || response == 429 || response >= 500) return Result.retry()
            if (response != HttpURLConnection.HTTP_OK && response != HttpURLConnection.HTTP_PARTIAL) {
                return Result.failure(workDataOf(KEY_ERROR to "El servidor respondió HTTP $response."))
            }

            val rangeStart = connection.getHeaderField("Content-Range")
                ?.substringAfter("bytes ", "")
                ?.substringBefore("-", "")
                ?.toLongOrNull()

            val oldBytes = partial.length()
            val append = oldBytes > 0L &&
                response == HttpURLConnection.HTTP_PARTIAL &&
                (rangeStart == null || rangeStart == oldBytes)

            if (oldBytes > 0L && response == HttpURLConnection.HTTP_PARTIAL &&
                rangeStart != null && rangeStart != oldBytes
            ) {
                partial.delete()
                return Result.failure(workDataOf(KEY_ERROR to "El servidor devolvió un rango distinto; vuelve a iniciar la descarga."))
            }

            val offset = if (append) oldBytes else 0L
            val contentLength = connection.contentLengthLong
            val totalBytes = if (contentLength > 0L) offset + contentLength else -1L
            val mimeType = connection.contentType
                ?.substringBefore(";")
                ?.trim()
                ?.lowercase(Locale.US)
                ?: "application/octet-stream"

            if (mimeType.startsWith("text/") || mimeType.contains("html")) {
                return Result.failure(workDataOf(KEY_ERROR to "El enlace no entregó un archivo de vídeo."))
            }
            if (!mimeType.startsWith("video/") &&
                !source.substringBefore("?").lowercase(Locale.US).matches(Regex(".*\\.(mp4|m4v|mov|mkv|webm|avi)$"))
            ) {
                return Result.failure(workDataOf(KEY_ERROR to "El servidor no identificó un archivo de vídeo compatible."))
            }

            var downloaded = offset
            var lastProgressAt = 0L
            connection.inputStream.use { input ->
                FileOutputStream(partial, append).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastProgressAt > 700L) {
                            setProgress(
                                workDataOf(
                                    KEY_PROGRESS to if (totalBytes > 0L) DownloadRules.progressPercent(downloaded, totalBytes) else 0,
                                    KEY_DOWNLOADED to downloaded,
                                    KEY_TOTAL to totalBytes,
                                    KEY_TITLE to (requestedTitle.ifBlank { partial.nameWithoutExtension })
                                )
                            )
                            lastProgressAt = now
                        }
                    }
                    output.fd.sync()
                }
            }

            if (totalBytes > 0L && downloaded < totalBytes) return Result.retry()
            if (!partial.exists() || partial.length() == 0L) {
                return Result.failure(workDataOf(KEY_ERROR to "El archivo recibido está vacío."))
            }

            val baseName = DownloadRules.safeFileName(
                requestedTitle.ifBlank { source.substringBefore("?").substringAfterLast("/").substringBeforeLast(".") }
            )
            val extension = extensionFor(source, mimeType)
            val fileName = if (baseName.lowercase(Locale.US).endsWith(".$extension")) baseName else "$baseName.$extension"
            val savedUri = publishDownloadedFile(partial, fileName, mimeType)
                ?: return Result.failure(workDataOf(KEY_ERROR to "No se pudo guardar el vídeo en el almacenamiento."))
            partial.delete()
            setProgress(workDataOf(KEY_PROGRESS to 100, KEY_DOWNLOADED to downloaded, KEY_TOTAL to downloaded))
            Result.success(workDataOf(KEY_OUTPUT_URI to savedUri.toString(), KEY_TITLE to fileName))
        } finally {
            connection.disconnect()
        }
    }

    private fun publishDownloadedFile(partial: File, fileName: String, mimeType: String): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, if (mimeType.startsWith("video/")) mimeType else "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/ANK Player")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = applicationContext.contentResolver.insert(
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                values
            ) ?: return null
            return try {
                applicationContext.contentResolver.openOutputStream(uri, "w")?.use { output ->
                    partial.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IOException("No se pudo abrir el archivo de destino.")
                val completed = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                applicationContext.contentResolver.update(uri, completed, null, null)
                uri
            } catch (error: Exception) {
                applicationContext.contentResolver.delete(uri, null, null)
                throw error
            }
        }

        val folder = File(
            applicationContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: applicationContext.filesDir,
            "ANK Player"
        ).apply { mkdirs() }
        val destination = File(folder, fileName)
        partial.copyTo(destination, overwrite = true)
        MediaScannerConnection.scanFile(
            applicationContext,
            arrayOf(destination.absolutePath),
            arrayOf(mimeType),
            null
        )
        return Uri.fromFile(destination)
    }

    private fun extensionFor(source: String, mimeType: String): String {
        val pathExtension = source.substringBefore("?").substringAfterLast("/", "")
            .substringAfterLast(".", "")
            .lowercase(Locale.US)
        if (pathExtension in setOf("mp4", "m4v", "mov", "mkv", "webm", "avi")) return pathExtension
        return when (mimeType) {
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            "video/x-matroska" -> "mkv"
            else -> "mp4"
        }
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val TAG = "ank-video-download"
        const val KEY_URL = "url"
        const val KEY_TITLE = "title"
        const val KEY_PROGRESS = "progress"
        const val KEY_DOWNLOADED = "downloaded_bytes"
        const val KEY_TOTAL = "total_bytes"
        const val KEY_ERROR = "error"
        const val KEY_OUTPUT_URI = "output_uri"
    }
}
