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

object DownloadQueueRepository {
    fun enqueue(context: Context, url: String, title: String) {
        val request = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setInputData(
                workDataOf(
                    VideoDownloadWorker.KEY_URL to url.trim(),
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
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName(url),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    private fun uniqueName(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.trim().toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "ank-video-" + digest.take(24)
    }
}
