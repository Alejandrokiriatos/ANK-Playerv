package com.ank.player.library

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LibraryVideo(
    val uri: android.net.Uri,
    val name: String,
    val folder: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val dateAddedSeconds: Long,
    val mimeType: String?
)

object VideoLibraryRepository {
    suspend fun scan(context: Context): List<LibraryVideo> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val result = LinkedHashMap<String, LibraryVideo>()

        val collections = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.getExternalVolumeNames(context).map { volumeName ->
                    MediaStore.Video.Media.getContentUri(volumeName)
                }.ifEmpty { listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI) }
            } else {
                listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            }
        }.getOrElse {
            listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.VideoColumns.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
        }.toTypedArray()

        var firstQueryError: Exception? = null
        for (collection in collections) {
            try {
                resolver.query(
                collection,
                projection,
                "${MediaStore.Video.Media.SIZE} > 0",
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val bucketColumn = cursor.getColumnIndex(MediaStore.Video.VideoColumns.BUCKET_DISPLAY_NAME)
                val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val name = cursor.getString(nameColumn)?.takeIf { it.isNotBlank() } ?: "Vídeo"
                    val relativePath = if (relativePathColumn >= 0) {
                        cursor.getString(relativePathColumn)?.trim('/')?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                    val bucket = if (bucketColumn >= 0) {
                        cursor.getString(bucketColumn)?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                    val folder = relativePath ?: bucket ?: "Otros"
                    val item = LibraryVideo(
                        uri = uri,
                        name = name,
                        folder = folder,
                        sizeBytes = cursor.getLong(sizeColumn),
                        durationMs = cursor.getLong(durationColumn),
                        dateAddedSeconds = cursor.getLong(dateColumn),
                        mimeType = cursor.getString(mimeColumn)
                    )
                    result[uri.toString()] = item
                }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (firstQueryError == null) firstQueryError = exception
            }
        }

        if (result.isEmpty()) {
            firstQueryError?.let { throw it }
        }
        result.values.sortedByDescending { it.dateAddedSeconds }
    }
}
