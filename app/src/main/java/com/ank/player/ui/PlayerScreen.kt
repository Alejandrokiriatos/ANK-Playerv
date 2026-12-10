package com.ank.player.ui

import android.content.Intent
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import android.view.GestureDetector
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TrackSelectionDialogBuilder

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(uri: Uri, onBack: () -> Unit) {
    val context = LocalContext.current
    var playbackError by remember(uri) { mutableStateOf<String?>(null) }
    var subtitleStatus by remember(uri) { mutableStateOf("Subtítulos integrados") }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var playbackSpeed by remember(uri) { mutableStateOf(1f) }

    val activePlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { subtitleUri ->
        if (subtitleUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    subtitleUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Playback can still use the temporary URI grant for this session.
            }

            val mimeType = subtitleMimeType(context.contentResolver.getType(subtitleUri), subtitleName(context.contentResolver, subtitleUri))
            if (mimeType == null) {
                playbackError = "Formato de subtítulos no compatible. Usa SRT, VTT, SSA o TTML."
            } else {
                val currentItem = activePlayer.currentMediaItem
                if (currentItem == null) {
                    playbackError = "No se encontró el vídeo activo."
                } else {
                    val subtitle = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
                        .setMimeType(mimeType)
                        .setLanguage("und")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                    val updatedItem = currentItem.buildUpon()
                        .setSubtitleConfigurations(
                            currentItem.localConfiguration?.subtitleConfigurations.orEmpty() + subtitle
                        )
                        .build()
                    val position = activePlayer.currentPosition
                    val wasPlaying = activePlayer.isPlaying || activePlayer.playWhenReady
                    activePlayer.setMediaItem(updatedItem, position)
                    activePlayer.prepare()
                    activePlayer.playWhenReady = wasPlaying
                    subtitleStatus = "Subtítulo externo cargado"
                    playbackError = null
                }
            }
        }
    }

    DisposableEffect(activePlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage
                    ?: "No se pudo reproducir este archivo."
            }
        }

        activePlayer.addListener(listener)

        onDispose {
            activePlayer.removeListener(listener)
            activePlayer.release()
        }
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070B))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B111B))
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "‹",
                color = Color(0xFF42D9FF),
                fontSize = 34.sp,
                lineHeight = 34.sp,
                modifier = Modifier
                    .clickable(onClick = onBack)
                    .padding(end = 14.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ANK PLAYER",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "REPRODUCIENDO VÍDEO",
                    color = Color(0xFF8D9AAF),
                    fontSize = 9.sp,
                    letterSpacing = 1.3.sp
                )
            }

            Text(
                text = "ANK",
                color = Color(0xFF42D9FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Black
            )
        }

        AndroidView(
            factory = { viewContext ->
                AnkGesturePlayerView(viewContext, activePlayer).apply {
                    player = activePlayer
                    useController = true
                    controllerAutoShow = true
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            update = { playerView ->
                playerView.player = activePlayer
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF101827))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            TrackAction(
                label = "PISTA DE AUDIO",
                modifier = Modifier.weight(1f),
                onClick = {
                    showTrackDialog(
                        context = context,
                        player = activePlayer,
                        trackType = C.TRACK_TYPE_AUDIO,
                        title = "Pista de audio"
                    )
                }
            )
            TrackAction(
                label = "SUBTÍTULOS",
                modifier = Modifier.weight(1f),
                onClick = {
                    showTrackDialog(
                        context = context,
                        player = activePlayer,
                        trackType = C.TRACK_TYPE_TEXT,
                        title = "Subtítulos"
                    )
                }
            )
            TrackAction(
                label = "CARGAR",
                modifier = Modifier.weight(0.72f),
                onClick = {
                    subtitlePicker.launch(arrayOf("*/*"))
                }
            )
            Box(modifier = Modifier.weight(0.92f)) {
                TrackAction(
                    label = "${playbackSpeed}X",
                    onClick = { showSpeedMenu = true }
                )
                DropdownMenu(
                    expanded = showSpeedMenu,
                    onDismissRequest = { showSpeedMenu = false }
                ) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { speed ->
                        DropdownMenuItem(
                            text = { Text("${speed}X") },
                            onClick = {
                                activePlayer.setPlaybackParameters(PlaybackParameters(speed))
                                playbackSpeed = speed
                                showSpeedMenu = false
                            }
                        )
                    }
                }
            }
        }

        Text(
            text = subtitleStatus,
            color = Color(0xFF8190A5),
            fontSize = 10.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B111B))
                .padding(horizontal = 18.dp, vertical = 5.dp)
        )

        playbackError?.let { message ->
            Text(
                text = message,
                color = Color(0xFFFFB4AB),
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B111B))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MOTOR DE REPRODUCCIÓN",
                    color = Color(0xFF7F8DA2),
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Media3",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "0.1.1",
                color = Color(0xFF42D9FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(Color(0xFF162638), RoundedCornerShape(9.dp))
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun TrackAction(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Text(
        text = label,
        color = Color(0xFFEAF7FF),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.35.sp,
        modifier = modifier
            .background(Color(0xFF1B2A3D), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp)
            .wrapContentWidth(Alignment.CenterHorizontally)
    )
}

@OptIn(UnstableApi::class)
private fun showTrackDialog(
    context: android.content.Context,
    player: Player,
    trackType: Int,
    title: String
) {
    val hasTracks = player.currentTracks.groups.any { group: Tracks.Group ->
        group.type == trackType && group.isSupported
    }
    if (!hasTracks) {
        val message = if (trackType == C.TRACK_TYPE_AUDIO) {
            "No hay pistas de audio adicionales."
        } else {
            "No hay subtítulos integrados en este vídeo."
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        return
    }
    TrackSelectionDialogBuilder(context, title, player, trackType)
        .setShowDisableOption(trackType == C.TRACK_TYPE_TEXT)
        .build()
        .show()
}

private fun subtitleName(
    resolver: android.content.ContentResolver,
    uri: Uri
): String {
    var cursor: Cursor? = null
    return try {
        cursor = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        if (cursor != null && cursor.moveToFirst()) {
            cursor.getString(0) ?: uri.lastPathSegment.orEmpty()
        } else {
            uri.lastPathSegment.orEmpty()
        }
    } catch (_: Exception) {
        uri.lastPathSegment.orEmpty()
    } finally {
        cursor?.close()
    }
}

private fun subtitleMimeType(providerType: String?, displayName: String): String? {
    val extension = displayName.substringAfterLast('.', "").lowercase()
    return when {
        extension == "srt" || providerType == "application/x-subrip" -> "application/x-subrip"
        extension == "vtt" || providerType == "text/vtt" -> "text/vtt"
        extension == "ass" || extension == "ssa" || providerType == "text/x-ssa" -> "text/x-ssa"
        extension == "ttml" || extension == "xml" || providerType == "application/ttml+xml" -> "application/ttml+xml"
        else -> null
    }
}


@OptIn(UnstableApi::class)
private class AnkGesturePlayerView(
    context: Context,
    private val mediaPlayer: Player
) : PlayerView(context) {

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(event: MotionEvent): Boolean = true

            override fun onDoubleTap(event: MotionEvent): Boolean {
                val controlsAreaHeight = 76f * resources.displayMetrics.density
                if (event.y >= height - controlsAreaHeight || width <= 0) return false

                val current = mediaPlayer.currentPosition
                val duration = mediaPlayer.duration
                val target = when {
                    event.x < width * 0.35f -> (current - 10_000L).coerceAtLeast(0L)
                    event.x > width * 0.65f -> {
                        val forward = current + 10_000L
                        if (duration > 0L) forward.coerceAtMost(duration) else forward
                    }
                    else -> return false
                }

                mediaPlayer.seekTo(target)
                return true
            }
        }
    )

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return super.dispatchTouchEvent(event)
    }
}
