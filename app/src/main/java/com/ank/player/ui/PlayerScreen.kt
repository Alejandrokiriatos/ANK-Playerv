package com.ank.player.ui

import com.ank.player.R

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
    var playbackNotice by remember(uri) { mutableStateOf<String?>(null) }
    var subtitleStatus by remember(uri) { mutableStateOf<String?>(null) }
    var toolsMenuExpanded by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var playbackPosition by remember { mutableLongStateOf(0L) }
    var playbackDuration by remember { mutableLongStateOf(0L) }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxMusicVolume = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumeFraction by remember(audioManager) { mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxMusicVolume) }
    var brightnessFraction by remember(hostActivity) {
        mutableFloatStateOf((hostActivity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f }
            ?: runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f)).coerceIn(0.05f, 1f))
    }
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

    var observedPlaybackState by remember(activePlayer) { mutableIntStateOf(activePlayer.playbackState) }
    var observedIsPlaying by remember(activePlayer) { mutableStateOf(activePlayer.isPlaying) }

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
                playbackNotice = "Subtítulo no compatible. Usa SRT, VTT, SSA o TTML."
            } else {
                val currentItem = activePlayer.currentMediaItem
                if (currentItem == null) {
                    playbackNotice = "No se encontró el vídeo activo."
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
                    playbackNotice = null
                }
            }
        }
    }

    LaunchedEffect(activePlayer) {
        while (true) {
            playbackPosition = activePlayer.currentPosition.coerceAtLeast(0L)
            playbackDuration = activePlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
            observedPlaybackState = activePlayer.playbackState
            observedIsPlaying = activePlayer.isPlaying
            volumeFraction = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxMusicVolume.toFloat()
            delay(400L)
        }
    }
    LaunchedEffect(controlsVisible, toolsMenuExpanded) {
        if (controlsVisible && !toolsMenuExpanded) { delay(4_500L); controlsVisible = false }
    }
    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(900L)
            gestureFeedback = null
        }
    }
    LaunchedEffect(subtitleStatus) {
        if (subtitleStatus != null) {
            delay(2_500L)
            subtitleStatus = null
        }
    }
    LaunchedEffect(playbackNotice) {
        if (playbackNotice != null) {
            delay(3_000L)
            playbackNotice = null
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                AnkGesturePlayerView(
                context = viewContext,
                mediaPlayer = activePlayer,
                onGestureFeedback = { gestureFeedback = it },
                onToggleControls = { controlsVisible = !controlsVisible },
                onShowControls = { controlsVisible = true },
                onBrightnessChanged = { brightnessFraction = it },
                onVolumeChanged = { volumeFraction = it }
            ).apply {
                    player = activePlayer
                    useController = false
                    keepScreenOn = true
                    resizeMode = aspectMode
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            update = { it.player = activePlayer; it.resizeMode = aspectMode },
            modifier = Modifier.fillMaxSize()
        )
        if (controlsVisible) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = arrayOf(0f to Color(0xCC000000), 0.22f to Color.Transparent, 0.68f to Color.Transparent, 1f to Color(0xE6000000))))) {
                Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    PremiumPlayerAction(R.drawable.ic_player_back, "Volver", onBack)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("ANK Player", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(subtitleName(context.contentResolver, uri), color = Color(0xFFCAD2DE), fontSize = 11.sp, maxLines = 1)
                    }
                    PremiumPlayerAction(R.drawable.ic_player_subtitles, "Subtítulos", { showTrackDialog(context, activePlayer, C.TRACK_TYPE_TEXT, "Subtítulos") })
                    Box {
                        PremiumPlayerAction(R.drawable.ic_player_more, "Más opciones", { toolsMenuExpanded = true })
                        DropdownMenu(expanded = toolsMenuExpanded, onDismissRequest = { toolsMenuExpanded = false }, modifier = Modifier.background(Color(0xFF151B24))) {
                            DropdownMenuItem(
                                text = { Text("Velocidad: ${activePlayer.playbackParameters.speed}x", color = Color.White) },
                                onClick = {
                                    showSpeedDialog = true
                                    toolsMenuExpanded = false
                                }
                            )
                            DropdownMenuItem(text = { Text("Pista de audio", color = Color.White) }, onClick = { toolsMenuExpanded = false; showTrackDialog(context, activePlayer, C.TRACK_TYPE_AUDIO, "Pistas de audio") })
                            DropdownMenuItem(text = { Text("Subtítulos integrados", color = Color.White) }, onClick = { toolsMenuExpanded = false; showTrackDialog(context, activePlayer, C.TRACK_TYPE_TEXT, "Subtítulos integrados") })
                            DropdownMenuItem(text = { Text("Cargar subtítulos externos", color = Color.White) }, onClick = { toolsMenuExpanded = false; subtitlePicker.launch(arrayOf("*/*")) })
                            DropdownMenuItem(text = { Text("Ajustar a pantalla", color = Color.White) }, onClick = { aspectMode = AspectRatioFrameLayout.RESIZE_MODE_FIT; toolsMenuExpanded = false })
                            DropdownMenuItem(text = { Text("Ampliar para llenar", color = Color.White) }, onClick = { aspectMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM; toolsMenuExpanded = false })
                            DropdownMenuItem(text = { Text("Estirar imagen", color = Color.White) }, onClick = { aspectMode = AspectRatioFrameLayout.RESIZE_MODE_FILL; toolsMenuExpanded = false })
                        }
                    }
                }
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PremiumPlayerAction(R.drawable.ic_player_rewind, "Retroceder 10 segundos", { activePlayer.seekTo((activePlayer.currentPosition - 10_000L).coerceAtLeast(0L)) }, Modifier.size(48.dp))
                    Surface(color = Color(0xB52A303A), shape = RoundedCornerShape(50), modifier = Modifier.size(64.dp).clickable { if (activePlayer.isPlaying) activePlayer.pause() else activePlayer.play() }) {
                        Box(contentAlignment = Alignment.Center) { Icon(painter = painterResource(if (observedIsPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play), contentDescription = if (activePlayer.isPlaying) "Pausar" else "Reproducir", tint = Color.White, modifier = Modifier.size(30.dp)) }
                    }
                    PremiumPlayerAction(R.drawable.ic_player_forward, "Avanzar 10 segundos", { val end = if (playbackDuration > 0L) playbackDuration else Long.MAX_VALUE; activePlayer.seekTo((activePlayer.currentPosition + 10_000L).coerceAtMost(end)) }, Modifier.size(48.dp))
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatPlaybackTime(playbackPosition), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("  /  ", color = Color(0xFF9AA4B2), fontSize = 12.sp)
                        Text(formatPlaybackTime(playbackDuration), color = Color(0xFFD1D7E0), fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                        Text(if (observedIsPlaying) "REPRODUCIENDO" else "EN PAUSA", color = Color(0xFFB7C4D3), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                    Slider(value = if (playbackDuration > 0L) playbackPosition.coerceIn(0L, playbackDuration).toFloat() / playbackDuration.toFloat() else 0f, onValueChange = { fraction -> if (playbackDuration > 0L) playbackPosition = (playbackDuration * fraction).toLong() }, onValueChangeFinished = { if (playbackDuration > 0L) activePlayer.seekTo(playbackPosition.coerceIn(0L, playbackDuration)) }, enabled = playbackDuration > 0L, modifier = Modifier.fillMaxWidth(), colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF12B8F2), inactiveTrackColor = Color(0xFF515966)))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painter = painterResource(R.drawable.ic_player_brightness), contentDescription = "Brillo", tint = Color.White, modifier = Modifier.size(20.dp))
                        Slider(
                            value = brightnessFraction,
                            onValueChange = { value ->
                                brightnessFraction = value
                                hostActivity?.let { activity ->
                                    val attrs = activity.window.attributes
                                    attrs.screenBrightness = value.coerceIn(0.05f, 1f)
                                    activity.window.attributes = attrs
                                }
                            },
                            modifier = Modifier.weight(1f).padding(horizontal = 5.dp),
                            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF12B8F2), inactiveTrackColor = Color(0xFF515966))
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(painter = painterResource(R.drawable.ic_player_volume), contentDescription = "Volumen", tint = Color.White, modifier = Modifier.size(20.dp))
                        Slider(
                            value = volumeFraction,
                            onValueChange = { value ->
                                volumeFraction = value
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (value * maxMusicVolume).roundToInt().coerceIn(0, maxMusicVolume), 0)
                            },
                            modifier = Modifier.weight(1f).padding(start = 5.dp),
                            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF12B8F2), inactiveTrackColor = Color(0xFF515966))
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        PremiumPlayerAction(R.drawable.ic_player_aspect, "Ajuste de imagen", { aspectMode = if (aspectMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT })
                        PremiumPlayerAction(R.drawable.ic_player_subtitles, "Subtítulos", { showTrackDialog(context, activePlayer, C.TRACK_TYPE_TEXT, "Subtítulos") })
                        PremiumPlayerAction(R.drawable.ic_player_fullscreen, "Ocultar controles", { controlsVisible = false })
                    }
                }
            }
        }
        gestureFeedback?.let { feedback -> Surface(color = Color(0xE6171D27), shape = RoundedCornerShape(10.dp), modifier = Modifier.align(Alignment.Center)) { Text(feedback, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) } }
        when {
            playbackError != null -> Surface(
                color = Color(0xF01A202B),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.align(Alignment.Center).padding(28.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No se pudo reproducir", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(playbackError.orEmpty(), color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            playbackError = null
                            activePlayer.prepare()
                            activePlayer.play()
                        }) {
                            Text("REINTENTAR", color = Color(0xFF42D9FF), fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = onBack) {
                            Text("VOLVER", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            observedPlaybackState == Player.STATE_BUFFERING -> Surface(
                color = Color(0xCC111823),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color(0xFF42D9FF),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Cargando vídeo…", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            observedPlaybackState == Player.STATE_ENDED -> Surface(
                color = Color(0xF01A202B),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.align(Alignment.Center).padding(28.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Vídeo terminado", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("La reproducción ha llegado al final.", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = {
                        activePlayer.seekTo(0L)
                        activePlayer.play()
                    }) {
                        Text("REPRODUCIR DE NUEVO", color = Color(0xFF42D9FF), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        playbackNotice?.let { message -> Surface(color = Color(0xDD361C24), shape = RoundedCornerShape(10.dp), modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp)) { Text(message, color = Color(0xFFFFDAD6), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) } }
        subtitleStatus?.let { message -> Text(message, color = Color.White, fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 10.dp).background(Color(0x99080B13), RoundedCornerShape(8.dp)).padding(horizontal = 9.dp, vertical = 6.dp)) }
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
    if (showSpeedDialog) {
        val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = Color(0xFF151B24),
            title = { Text("Velocidad de reproducción", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    speedOptions.forEach { speed ->
                        TextButton(
                            onClick = {
                                activePlayer.setPlaybackSpeed(speed)
                                showSpeedDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (speed == 1f) "Normal · 1.0x" else "${speed}x",
                                    color = if (activePlayer.playbackParameters.speed == speed) Color(0xFF12B8F2) else Color.White,
                                    fontWeight = if (activePlayer.playbackParameters.speed == speed) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text("CERRAR", color = Color(0xFF12B8F2), fontWeight = FontWeight.Bold)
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
    private val onGestureFeedback: (String) -> Unit,
    private val onToggleControls: () -> Unit,
    private val onShowControls: () -> Unit,
    private val onBrightnessChanged: (Float) -> Unit,
    private val onVolumeChanged: (Float) -> Unit
) : PlayerView(context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var volumeRemainder = 0f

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
                    val currentBrightness = if (attributes.screenBrightness >= 0f) {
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
                    attributes.screenBrightness = nextBrightness
                    activity.window.attributes = attributes
                    onBrightnessChanged(nextBrightness)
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
                onVolumeChanged(volume.toFloat() / maxVolume.toFloat())
                onGestureFeedback("Volumen  $volume/$maxVolume")
                return true
            }

            override fun onSingleTapConfirmed(event: MotionEvent): Boolean {
                onToggleControls()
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
                onShowControls()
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

@Composable
private fun PremiumPlayerAction(
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(48.dp)
) {
    Box(
        modifier = modifier.clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}
