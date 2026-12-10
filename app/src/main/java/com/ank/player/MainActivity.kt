package com.ank.player

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.ank.player.ui.HomeScreen
import com.ank.player.ui.PlayerScreen
import com.ank.player.ui.RecentVideo
import com.ank.player.ui.theme.ANKPlayerTheme

private const val LIBRARY_PREFERENCES = "ank_player_library"
private const val RECENT_VIDEO_URIS = "recent_video_uris"
private const val MAX_RECENT_VIDEOS = 12

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val incomingVideo = incomingVideoUri(intent)
        setContent {
            ANKPlayerTheme {
                ANKPlayerApp(initialVideo = incomingVideo)
            }
        }
    }
}

@Composable
private fun ANKPlayerApp(initialVideo: Uri?) {
    val context = LocalContext.current
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var recentVideos by remember {
        mutableStateOf(loadRecentVideos(context))
    }

    fun openSelectedVideo(uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some providers grant only temporary access; playback can still proceed.
        }

        val recent = (listOf(RecentVideo(uri, displayName(context, uri))) +
            recentVideos.filterNot { it.uri == uri })
            .take(MAX_RECENT_VIDEOS)

        recentVideos = recent
        context.getSharedPreferences(LIBRARY_PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(RECENT_VIDEO_URIS, recent.joinToString("\n") { it.uri.toString() })
            .apply()

        selectedVideo = uri
    }

    LaunchedEffect(initialVideo) {
        initialVideo?.let { openSelectedVideo(it) }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) openSelectedVideo(uri)
    }

    val openVideo = {
        videoPicker.launch(arrayOf("video/*"))
    }

    if (selectedVideo == null) {
        HomeScreen(
            onOpenVideo = openVideo,
            recentVideos = recentVideos,
            onOpenRecent = { uri -> openSelectedVideo(uri) }
        )
    } else {
        PlayerScreen(
            uri = selectedVideo!!,
            onBack = { selectedVideo = null }
        )
    }
}

private fun incomingVideoUri(intent: Intent): Uri? {
    return when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                legacyStreamUri(intent)
            }
        }
        else -> null
    }
}

@Suppress("DEPRECATION")
private fun legacyStreamUri(intent: Intent): Uri? {
    return intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
}

private fun loadRecentVideos(context: Context): List<RecentVideo> {
    val savedUris = context.getSharedPreferences(LIBRARY_PREFERENCES, Context.MODE_PRIVATE)
        .getString(RECENT_VIDEO_URIS, "")
        .orEmpty()
        .split("\n")
        .filter { it.isNotBlank() }

    return savedUris.mapNotNull { value ->
        runCatching {
            val uri = Uri.parse(value)
            RecentVideo(uri, displayName(context, uri))
        }.getOrNull()
    }.take(MAX_RECENT_VIDEOS)
}

private fun displayName(context: Context, uri: Uri): String {
    var cursor: Cursor? = null
    return try {
        cursor = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )
        if (cursor != null && cursor.moveToFirst()) {
            cursor.getString(0)?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment
                ?: "Vídeo"
        } else {
            uri.lastPathSegment ?: "Vídeo"
        }
    } catch (_: Exception) {
        uri.lastPathSegment ?: "Vídeo"
    } finally {
        cursor?.close()
    }
}
