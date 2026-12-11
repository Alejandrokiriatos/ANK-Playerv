package com.ank.player.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.database.Cursor
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.ank.player.playback.PlaybackService
import com.ank.player.playback.PlaybackProgressPolicy
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(uri: Uri, onBack: () -> Unit) {
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findActivity() }
    val originalWindowBrightness = remember(hostActivity) {
        hostActivity?.window?.attributes?.screenBrightness ?: -1f
    }

    DisposableEffect(hostActivity) {
        onDispose {
            hostActivity?.let { activity ->
                runCatching {
                    val restoredAttributes = activity.window.attributes
                    restoredAttributes.screenBrightness = originalWindowBrightness
                    activity.window.attributes = restoredAttributes
                }
            }
        }
    }

    var playbackError by remember(uri) { mutableStateOf<String?>(null) }
    var subtitleStatus by remember(uri) { mutableStateOf<String?>(null) }
    var toolsMenuExpanded by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var aspectMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var gestureFeedback by remember { mutableStateOf<String?>(null) }
    val playbackPreferences = remember(context) {
        context.getSharedPreferences("ank_player_playback", Context.MODE_PRIVATE)
    }
    val progressKey = remember(uri) { playbackProgressKey(uri) }
    val savedPositionMs = remember(uri, playbackPreferences) {
        playbackPreferences.getLong(progressKey, 0L).coerceAtLeast(0L)
    }
    var showResumePrompt by remember(uri) {
        mutableStateOf(savedPositionMs >= 10_000L)
    }

    val sessionToken = remember(context) {
        SessionToken(context, ComponentName(context, PlaybackService::class.java))
    }
    var connectedController by remember(uri) { mutableStateOf<MediaController?>(null) }

    DisposableEffect(uri, sessionToken) {
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        var disposed = false

        controllerFuture.addListener({
            try {
                val connected = controllerFuture.get()
                if (disposed) return@addListener

                connectedController = connected
                val currentUri = connected.currentMediaItem?.localConfiguration?.uri
                if (currentUri?.toString() != uri.toString()) {
                    val resumePosition = if (savedPositionMs >= 10_000L) savedPositionMs else 0L
                    val metadata = MediaMetadata.Builder()
                        .setTitle(subtitleName(context.contentResolver, uri))
                        .build()
                    val item = MediaItem.Builder()
                        .setUri(uri)
                        .setMediaMetadata(metadata)
                        .build()

                    connected.setMediaItem(item, resumePosition)
                    connected.prepare()
                    connected.playWhenReady = resumePosition == 0L
                } else {
                    // The service already owns this video; reconnect without resetting its position.
                    showResumePrompt = false
                    if (connected.playbackState == Player.STATE_ENDED) {
                        connected.seekTo(0L)
                        connected.play()
                    }
                }
            } catch (error: Exception) {
                if (!disposed) {
                    playbackError = error.localizedMessage
                        ?: "No se pudo conectar con el reproductor."
                }
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            connectedController = null
            MediaController.releaseFuture(controllerFuture)
        }
    }

    BackHandler(onBack = onBack)

    val activePlayer = connectedController
    if (activePlayer == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF080D17)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = playbackError ?: "CONECTANDO CON ANK PLAYER…",
                color = Color(0xFF70E4FF),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        return
    }

    DisposableEffect(activePlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage
                    ?: "No se pudo reproducir este archivo."
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    playbackPreferences.edit().remove(progressKey).apply()
                }
            }
        }

        activePlayer.addListener(listener)

        onDispose {
            savePlaybackProgress(playbackPreferences, progressKey, activePlayer)
            activePlayer.removeListener(listener)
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
                // Temporary URI permissions are enough for this playback session.
            }

            val displayName = subtitleName(context.contentResolver, subtitleUri)
            val mimeType = subtitleMimeType(
                context.contentResolver.getType(subtitleUri),
                displayName
            )

            if (mimeType == null) {
                playbackError = "Subtítulo no compatible. Usa SRT, VTT, SSA o TTML."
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
                    val wasPlaying = activePlayer.playWhenReady
                    activePlayer.setMediaItem(updatedItem, position)
                    activePlayer.prepare()
                    activePlayer.playWhenReady = wasPlaying
                    subtitleStatus = "Subtítulo cargado: $displayName"
                    playbackError = null
                }
            }
        }
    }

    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(900L)
            gestureFeedback = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { viewContext ->
                AnkGesturePlayerView(viewContext, activePlayer) { gestureFeedback = it }.apply {
                    player = activePlayer
                    useController = true
                    controllerAutoShow = true
                    keepScreenOn = true
                    resizeMode = aspectMode
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    setControllerShowTimeoutMs(4_000)
                    setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility: Int ->
                        controlsVisible = visibility == View.VISIBLE
                        if (!controlsVisible) toolsMenuExpanded = false
                    })
                }
            },
            update = { playerView ->
                playerView.player = activePlayer
                playerView.resizeMode = aspectMode
            },
            modifier = Modifier.fillMaxSize()
        )

        if (controlsVisible) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xB805070B), Color.Transparent)
                        )
                    )
                    .padding(start = 14.dp, top = 12.dp, bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0x66202A39),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.clickable(onClick = onBack)
                ) {
                    Text(
                        text = "‹",
                        color = Color.White,
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 4.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 82.dp)
            ) {
                Surface(
                    color = Color(0xDD172638),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .size(46.dp)
                        .clickable { toolsMenuExpanded = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "⋮",
                            color = Color(0xFF70E4FF),
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                DropdownMenu(
                    expanded = toolsMenuExpanded,
                    onDismissRequest = { toolsMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Pista de audio") },
                        onClick = {
                            toolsMenuExpanded = false
                            showTrackDialog(context, activePlayer, C.TRACK_TYPE_AUDIO, "Pistas de audio")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Subtítulos integrados") },
                        onClick = {
                            toolsMenuExpanded = false
                            showTrackDialog(context, activePlayer, C.TRACK_TYPE_TEXT, "Subtítulos integrados")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Cargar subtítulos externos") },
                        onClick = {
                            toolsMenuExpanded = false
                            subtitlePicker.launch(arrayOf("*/*"))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ajustar a pantalla") },
                        onClick = {
                            aspectMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            toolsMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ampliar para llenar") },
                        onClick = {
                            aspectMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            toolsMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Estirar imagen") },
                        onClick = {
                            aspectMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
                            toolsMenuExpanded = false
                        }
                    )
                }
            }
        }

        gestureFeedback?.let { feedback ->
            Surface(
                color = Color(0xE6172638),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = feedback,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp)
                )
            }
        }

        playbackError?.let { message ->
            Surface(
                color = Color(0xDD361C24),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(14.dp)
            ) {
                Text(
                    text = message,
                    color = Color(0xFFFFDAD6),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        subtitleStatus?.let { message ->
            Text(
                text = message,
                color = Color.White,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp, bottom = 10.dp)
                    .background(Color(0x99080B13), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            )
        }
    }

    if (showResumePrompt) {
        AlertDialog(
            onDismissRequest = {
                showResumePrompt = false
                activePlayer.playWhenReady = true
            },
            containerColor = Color(0xFF172338),
            title = {
                Text(
                    "¿Continuar viendo?",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    "Dejaste este vídeo en ${formatPlaybackTime(savedPositionMs)}.",
                    color = Color(0xFFD0D9E8)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResumePrompt = false
                    activePlayer.playWhenReady = true
                }) {
                    Text("CONTINUAR", color = Color(0xFF42D9FF), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    playbackPreferences.edit().remove(progressKey).apply()
                    activePlayer.seekTo(0L)
                    activePlayer.playWhenReady = true
                    showResumePrompt = false
                }) {
                    Text("DESDE EL INICIO", color = Color.White)
                }
            }
        )
    }
}

private fun playbackProgressKey(uri: Uri): String = "position_$uri"

private fun savePlaybackProgress(
    preferences: SharedPreferences,
    key: String,
    player: Player
) {
    val position = player.currentPosition.coerceAtLeast(0L)
    val duration = player.duration
    if (PlaybackProgressPolicy.shouldClearSavedPosition(
            position,
            duration,
            player.playbackState == Player.STATE_ENDED
        )
    ) {
        preferences.edit().remove(key).apply()
    } else if (PlaybackProgressPolicy.shouldStorePosition(
            position,
            duration,
            player.playbackState == Player.STATE_ENDED
        )
    ) {
        preferences.edit().putLong(key, position).apply()
    }
}

private fun formatPlaybackTime(positionMs: Long): String {
    val seconds = (positionMs / 1_000L).coerceAtLeast(0L)
    val hours = seconds / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    val remainingSeconds = seconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, remainingSeconds)
    } else {
        String.format("%d:%02d", minutes, remainingSeconds)
    }
}

@OptIn(UnstableApi::class)
private fun showTrackDialog(
    context: Context,
    player: Player,
    trackType: Int,
    title: String
) {
    val hasTracks = player.currentTracks.groups.any { group: Tracks.Group ->
        group.type == trackType && group.isSupported
    }

    if (!hasTracks) {
        val message = if (trackType == C.TRACK_TYPE_TEXT) {
            "Este vídeo no contiene subtítulos integrados."
        } else {
            "No hay pistas de audio adicionales."
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        return
    }

    androidx.media3.ui.TrackSelectionDialogBuilder(context, title, player, trackType)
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
        cursor = resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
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
    private val mediaPlayer: Player,
    private val onGestureFeedback: (String) -> Unit
) : PlayerView(context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var volumeRemainder = 0f
    private var gestureBrightness: Float? = null

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(event: MotionEvent): Boolean = true

            override fun onScroll(
                first: MotionEvent?,
                current: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                val start = first ?: return false
                if (height <= 0 || kotlin.math.abs(current.y - start.y) <
                    kotlin.math.abs(current.x - start.x) * 1.2f
                ) return false

                if (start.x < width * 0.5f) {
                    val activity = context.findActivity() ?: return false
                    val attributes = activity.window.attributes
                    val currentBrightness = gestureBrightness
                        ?: if (attributes.screenBrightness >= 0f) {
                            attributes.screenBrightness
                        } else {
                            runCatching {
                                Settings.System.getInt(
                                    context.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS
                                ) / 255f
                            }.getOrDefault(0.5f)
                        }
                    val nextBrightness = (currentBrightness + distanceY / height * 1.5f)
                        .coerceIn(0.05f, 1f)
                    gestureBrightness = nextBrightness
                    attributes.screenBrightness = nextBrightness
                    activity.window.attributes = attributes
                    onGestureFeedback("Brillo  ${(nextBrightness * 100).roundToInt()}%")
                    return true
                }

                val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                if (maxVolume <= 0) return false
                volumeRemainder += distanceY / height * maxVolume * 1.5f
                val steps = volumeRemainder.toInt()
                if (steps != 0) {
                    val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    val nextVolume = (currentVolume + steps).coerceIn(0, maxVolume)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVolume, 0)
                    volumeRemainder -= steps
                }
                val volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                onGestureFeedback("Volumen  $volume/$maxVolume")
                return true
            }

            override fun onDoubleTap(event: MotionEvent): Boolean {
                val bottomControllerArea = 96f * resources.displayMetrics.density
                val topOverlayArea = 64f * resources.displayMetrics.density
                if (event.y >= height - bottomControllerArea ||
                    event.y <= topOverlayArea ||
                    width <= 0
                ) return false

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
                showController()
                return true
            }
        }
    )

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return super.dispatchTouchEvent(event)
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is android.content.ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
