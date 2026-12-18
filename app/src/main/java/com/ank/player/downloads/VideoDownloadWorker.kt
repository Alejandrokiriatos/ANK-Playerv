package com.ank.player.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.pm.ServiceInfo
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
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
        setForeground(createForegroundInfo(title.ifBlank { "ANK Player" }))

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

    override suspend fun getForegroundInfo(): ForegroundInfo =
        createForegroundInfo(inputData.getString(KEY_TITLE).orEmpty().ifBlank { "ANK Player" })

    private fun createForegroundInfo(title: String, progress: Int? = null): ForegroundInfo {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Descargas ANK", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val text = if (progress == null) {
            "Descargando en segundo plano · se reanuda al volver la conexión"
        } else {
            "Descarga en curso · $progress%"
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress ?: 0, progress == null)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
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
                rangeStart == oldBytes

            if (oldBytes > 0L && response == HttpURLConnection.HTTP_PARTIAL && !append) {
                partial.delete()
                return Result.failure(workDataOf(KEY_ERROR to "El servidor devolvió un rango distinto; vuelve a iniciar la descarga."))
            }

            val offset = if (append) oldBytes else 0L
            val contentLength = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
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

            val remainingBytes = if (totalBytes > 0L) (totalBytes - offset).coerceAtLeast(0L) else -1L
            val freeBytes = partial.parentFile?.usableSpace ?: -1L
            if (!DownloadRules.hasEnoughStorage(freeBytes, remainingBytes)) {
                return Result.failure(
                    workDataOf(KEY_ERROR to "No hay espacio suficiente. Libera almacenamiento e inténtalo de nuevo.")
                )
            }

            var downloaded = offset
            var lastProgressAt = 0L
            var lastNotificationAt = 0L
            connection.inputStream.use { input ->
                FileOutputStream(partial, append).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        // Protect the device from filling completely when the server
                        // does not publish Content-Length.
                        val currentFreeBytes = partial.parentFile?.usableSpace ?: -1L
                        if (currentFreeBytes >= 0L && currentFreeBytes < read + MINIMUM_FREE_SPACE_BYTES) {
                            return Result.failure(
                                workDataOf(KEY_ERROR to "La descarga se detuvo para no llenar el almacenamiento. Libera espacio y vuelve a intentarlo.")
                            )
                        }
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastProgressAt > 700L) {
                            val percent = if (totalBytes > 0L) DownloadRules.progressPercent(downloaded, totalBytes) else 0
                            setProgress(
                                workDataOf(
                                    KEY_PROGRESS to percent,
                                    KEY_DOWNLOADED to downloaded,
                                    KEY_TOTAL to totalBytes,
                                    KEY_TITLE to (requestedTitle.ifBlank { partial.nameWithoutExtension })
                                )
                            )
                            lastProgressAt = now
                        }
                        if (now - lastNotificationAt > 2500L) {
                            val percent = if (totalBytes > 0L) DownloadRules.progressPercent(downloaded, totalBytes) else null
                            setForeground(createForegroundInfo(requestedTitle.ifBlank { "ANK Player" }, percent))
                            lastNotificationAt = now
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
            // The temporary download and the final public MediaStore file may
            // live on different volumes. Check the destination before copying so
            // a finished download does not fail repeatedly on a nearly full phone.
            val destinationFreeBytes = applicationContext
                .getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                ?.usableSpace ?: applicationContext.filesDir.usableSpace
            if (!DownloadRules.hasEnoughStorage(destinationFreeBytes, partial.length())) {
                return Result.failure(
                    workDataOf(KEY_ERROR to "La descarga terminó, pero no hay espacio para guardarla en Películas. Libera espacio y vuelve a intentarlo.")
                )
            }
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
        private const val CHANNEL_ID = "ank_downloads"
        private const val NOTIFICATION_ID = 0xA11
        const val TAG = "ank-video-download"
        const val KEY_URL = "url"
        const val KEY_TITLE = "title"
        const val KEY_PROGRESS = "progress"
        const val KEY_DOWNLOADED = "downloaded_bytes"
        const val KEY_TOTAL = "total_bytes"
        const val KEY_ERROR = "error"
        const val KEY_OUTPUT_URI = "output_uri"
        private const val MINIMUM_FREE_SPACE_BYTES = 8L * 1024L * 1024L
    }
}
