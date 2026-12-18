package com.ank.player.downloads

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class DownloadMetadata(
    val url: String,
    val title: String
)

object DownloadQueueRepository {
    private const val PREFERENCES = "ank_download_metadata"
    private const val METADATA_TAG_PREFIX = "ank-download-id:"

    fun enqueue(context: Context, url: String, title: String) {
        val normalizedUrl = url.trim()
        val id = downloadId(normalizedUrl)
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString("$id:url", normalizedUrl)
            .putString("$id:title", title.trim())
            .apply()

        val request = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setInputData(
                workDataOf(
                    VideoDownloadWorker.KEY_URL to normalizedUrl,
                    VideoDownloadWorker.KEY_TITLE to title.trim()
                )
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 20, TimeUnit.SECONDS)
            .addTag(VideoDownloadWorker.TAG)
            .addTag(METADATA_TAG_PREFIX + id)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "ank-video-$id",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun metadataFor(context: Context, tags: Set<String>): DownloadMetadata? {
        val id = tags.firstOrNull { it.startsWith(METADATA_TAG_PREFIX) }
            ?.removePrefix(METADATA_TAG_PREFIX)
            ?: return null
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val url = preferences.getString("$id:url", null) ?: return null
        val title = preferences.getString("$id:title", "").orEmpty()
        return DownloadMetadata(url, title)
    }

    private fun downloadId(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return digest.take(24)
    }
}
