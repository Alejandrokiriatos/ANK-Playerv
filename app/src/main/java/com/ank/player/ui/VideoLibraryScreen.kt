package com.ank.player.ui

import android.Manifest
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ank.player.library.LibraryVideo
import com.ank.player.library.VideoLibraryRepository
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val LibraryBackground = Color(0xFFF4F7FC)
private val LibraryCard = Color(0xFFFFFFFF)
private val LibraryMuted = Color(0xFF6D7C92)
private val LibraryAccent = Color(0xFF1769D2)
private const val MEDIA_STORE_CHANGE_DEBOUNCE_MS = 900L

private data class VideoAccess(
    val allowed: Boolean,
    val fullAccess: Boolean
)

private data class VideoFolder(
    val path: String,
    val videos: List<LibraryVideo>,
    val latestAddedSeconds: Long
)

@Composable
fun VideoLibraryScreen(
    onBack: () -> Unit,
    onOpenVideo: (android.net.Uri) -> Unit
) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(readVideoAccess(context)) }
    var videos by remember { mutableStateOf(emptyList<LibraryVideo>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var folderMode by rememberSaveable { mutableStateOf(true) }
    val welcomePreferences = remember(context) {
        context.getSharedPreferences("ank_player_onboarding", Context.MODE_PRIVATE)
    }
    var showWelcome by remember {
        mutableStateOf(!welcomePreferences.getBoolean("welcome_seen", false))
    }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf("recent") }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        access = readVideoAccess(context)
        refreshKey++
    }

    BackHandler {
        if (selectedFolder != null) {
            selectedFolder = null
            folderMode = true
        } else {
            onBack()
        }
    }

    LaunchedEffect(access.allowed, refreshKey) {
        if (access.allowed) {
            loading = true
            error = null
            try {
                videos = withContext(Dispatchers.IO) {
                    VideoLibraryRepository.scan(context)
                }
            } catch (exception: Exception) {
                error = exception.localizedMessage ?: "No se pudo leer la biblioteca multimedia."
            } finally {
                loading = false
            }
        } else {
            videos = emptyList()
        }
    }

    DisposableEffect(context, access.allowed) {
        if (access.allowed) {
            val resolver = context.contentResolver
            val handler = Handler(Looper.getMainLooper())
            val refreshRunnable = Runnable { refreshKey++ }
            val observer = object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    handler.removeCallbacks(refreshRunnable)
                    handler.postDelayed(refreshRunnable, MEDIA_STORE_CHANGE_DEBOUNCE_MS)
                }
            }

            val observedCollections = runCatching {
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

            var registered = false
            observedCollections.forEach { collectionUri ->
                if (runCatching {
                        resolver.registerContentObserver(collectionUri, true, observer)
                    }.isSuccess
                ) {
                    registered = true
                }
            }
            if (!registered) {
                runCatching {
                    resolver.registerContentObserver(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        true,
                        observer
                    )
                }
            }

            onDispose {
                handler.removeCallbacks(refreshRunnable)
                runCatching { resolver.unregisterContentObserver(observer) }
            }
        } else {
            onDispose {}
        }
    }

    val folders = remember(videos, sortMode) {
        val grouped = videos.groupBy { it.folder }
            .map { (path, folderVideos) ->
                VideoFolder(
                    path = path,
                    videos = folderVideos,
                    latestAddedSeconds = folderVideos.maxOfOrNull { it.dateAddedSeconds } ?: 0L
                )
            }
        when (sortMode) {
            "count" -> grouped.sortedByDescending { it.videos.size }
            "recent" -> grouped.sortedByDescending { it.latestAddedSeconds }
            else -> grouped.sortedBy { it.path.lowercase() }
        }
    }

    val visibleVideos = remember(videos, selectedFolder, searchText, sortMode) {
        val query = searchText.trim()
        val filtered = videos.filter { video ->
            (selectedFolder == null || video.folder == selectedFolder) &&
                (query.isBlank() ||
                    video.name.contains(query, ignoreCase = true) ||
                    video.folder.contains(query, ignoreCase = true))
        }
        when (sortMode) {
            "name" -> filtered.sortedBy { it.name.lowercase() }
            "size" -> filtered.sortedByDescending { it.sizeBytes }
            "duration" -> filtered.sortedByDescending { it.durationMs }
            else -> filtered.sortedByDescending { it.dateAddedSeconds }
        }
    }

    val visibleFolders = remember(folders, searchText) {
        val query = searchText.trim()
        if (query.isBlank()) {
            folders
        } else {
            folders.filter { folder ->
                folder.path.contains(query, ignoreCase = true) ||
                    folder.videos.any { video ->
                        video.name.contains(query, ignoreCase = true)
                    }
            }
        }
    }

    if (showWelcome) {
        AlertDialog(
            onDismissRequest = {
                welcomePreferences.edit().putBoolean("welcome_seen", true).apply()
                showWelcome = false
            },
            containerColor = Color(0xFFFFFFFF),
            title = {
                Text("Bienvenido a ANK Player", color = Color(0xFF17243A), fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text(
                    "Tu reproductor de vídeo local. Explora tus carpetas, busca tus vídeos, reproduce a pantalla completa, cambia pistas de audio y usa subtítulos integrados o externos.\n\nLa compatibilidad depende de los códecs del teléfono.",
                    color = Color(0xFF33445C),
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    welcomePreferences.edit().putBoolean("welcome_seen", true).apply()
                    showWelcome = false
                }) {
                    Text("EMPEZAR", color = LibraryAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LibraryBackground)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "‹",
                color = LibraryAccent,
                fontSize = 34.sp,
                modifier = Modifier
                    .clickable {
                        if (selectedFolder != null) {
                            selectedFolder = null
                            folderMode = true
                        } else {
                            onBack()
                        }
                    }
                    .padding(end = 14.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MI BIBLIOTECA",
                    color = Color(0xFF17243A),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 0.7.sp
                )
                Text(
                    text = if (access.allowed) "${videos.size} vídeos encontrados" else "Biblioteca del dispositivo",
                    color = LibraryMuted,
                    fontSize = 11.sp
                )
            }
            Text(
                text = "↻",
                color = LibraryAccent,
                fontSize = 25.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        access = readVideoAccess(context)
                        if (access.allowed) refreshKey++
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        Spacer(Modifier.height(18.dp))

        if (!access.allowed) {
            Surface(
                color = LibraryCard,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        text = "ANK necesita acceso a tus vídeos",
                        color = Color(0xFF17243A),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Con tu permiso, buscará los vídeos compartidos del teléfono y los ordenará por las carpetas en las que están guardados.",
                        color = LibraryMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            permissionLauncher.launch(videoPermissions())
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LibraryAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("PERMITIR ACCESO A VÍDEOS", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        } else {
            if (!access.fullAccess) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Acceso limitado: solo aparecen los vídeos autorizados.",
                        color = Color(0xFF9A6200),
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            permissionLauncher.launch(videoPermissions())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE4EEFC),
                            contentColor = LibraryAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        shape = RoundedCornerShape(9.dp)
                    ) {
                        Text("CAMBIAR", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(9.dp))
            }

            Surface(
                color = LibraryCard,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                BasicTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color(0xFF17243A),
                        fontSize = 14.sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 13.dp),
                    decorationBox = { innerTextField ->
                        Box {
                            if (searchText.isEmpty()) {
                                Text("Buscar vídeos y carpetas...", color = LibraryMuted, fontSize = 14.sp)
                            }
                            innerTextField()
                        }
                    }
                )
            }

            Spacer(Modifier.height(13.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFEAF1FA), RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                LibraryTab(
                    title = "CARPETAS",
                    selected = folderMode,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        folderMode = true
                        selectedFolder = null
                    }
                )
                LibraryTab(
                    title = "VÍDEOS",
                    selected = !folderMode,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        folderMode = false
                        selectedFolder = null
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (folderMode) "ORDEN DE CARPETAS" else "ORDEN DE VÍDEOS",
                    color = LibraryMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.weight(1f))
                Box {
                    TextButton(onClick = { sortMenuExpanded = true }) {
                        Text(
                            text = if (folderMode) {
                                when (sortMode) {
                                    "count" -> "Más vídeos"
                                    "recent" -> "Más recientes"
                                    else -> "Nombre A–Z"
                                }
                            } else {
                                when (sortMode) {
                                    "name" -> "Nombre A–Z"
                                    "size" -> "Mayor tamaño"
                                    "duration" -> "Más duración"
                                    else -> "Más recientes"
                                }
                            },
                            color = LibraryAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        if (folderMode) {
                            DropdownMenuItem(
                                text = { Text("Nombre A–Z") },
                                onClick = { sortMode = "name"; sortMenuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Más vídeos") },
                                onClick = { sortMode = "count"; sortMenuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Más recientes") },
                                onClick = { sortMode = "recent"; sortMenuExpanded = false }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Más recientes") },
                                onClick = { sortMode = "recent"; sortMenuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Nombre A–Z") },
                                onClick = { sortMode = "name"; sortMenuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Mayor tamaño") },
                                onClick = { sortMode = "size"; sortMenuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Más duración") },
                                onClick = { sortMode = "duration"; sortMenuExpanded = false }
                            )
                        }
                    }
                }
            }

            if (selectedFolder != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "‹  TODAS LAS CARPETAS",
                    color = LibraryAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        selectedFolder = null
                        folderMode = true
                    }
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = selectedFolder.orEmpty(),
                    color = Color(0xFF17243A),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(10.dp))

            when {
                loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Escaneando vídeos del teléfono…", color = LibraryMuted, fontSize = 13.sp)
                    }
                }

                error != null -> {
                    Surface(
                        color = Color(0xFFFFEEEE),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text(
                                "No se pudo actualizar la biblioteca",
                                color = Color(0xFF9B3038),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                error.orEmpty(),
                                color = Color(0xFF8C4850),
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { refreshKey++ },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LibraryAccent,
                                    contentColor = Color(0xFF17243A)
                                ),
                                shape = RoundedCornerShape(11.dp)
                            ) {
                                Text("REINTENTAR", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                videos.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "No se encontraron vídeos en las ubicaciones compartidas.",
                            color = LibraryMuted,
                            fontSize = 13.sp
                        )
                    }
                }

                folderMode && selectedFolder == null -> {
                    if (visibleFolders.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "No hay carpetas que coincidan con la búsqueda.",
                                color = LibraryMuted,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleFolders, key = { it.path }) { folder ->
                                FolderCard(folder = folder) {
                                    selectedFolder = folder.path
                                    folderMode = false
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (visibleVideos.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "No hay vídeos que coincidan con la búsqueda.",
                                color = LibraryMuted,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleVideos, key = { it.uri.toString() }) { video ->
                                VideoRow(video = video, onClick = { onOpenVideo(video.uri) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTab(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Color(0xFFE4EEFC) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            title,
            color = if (selected) LibraryAccent else LibraryMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun FolderCard(folder: VideoFolder, onClick: () -> Unit) {
    Surface(
        color = LibraryCard,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(166.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE7F0FC)),
                contentAlignment = Alignment.Center
            ) {
                // The scan is sorted by newest first; reuse the same thumbnail cache as video rows.
                folder.videos.firstOrNull()?.let { coverVideo ->
                    VideoThumbnail(coverVideo)
                }

                Surface(
                    color = Color(0xE6202836),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                ) {
                    Text(
                        text = folder.videos.size.toString(),
                        color = LibraryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            Column {
                Text(
                    text = folder.path.substringAfterLast('/').ifBlank { "Vídeos" },
                    color = Color(0xFF17243A),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = folder.path,
                    color = LibraryMuted,
                    fontSize = 9.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VideoRow(video: LibraryVideo, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LibraryCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 76.dp, height = 54.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xFFE7F0FC)),
            contentAlignment = Alignment.Center
        ) {
            VideoThumbnail(video)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.name,
                color = Color(0xFF17243A),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = video.folder,
                color = LibraryMuted,
                fontSize = 10.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${formatDuration(video.durationMs)}  •  ${formatSize(video.sizeBytes)}",
                color = Color(0xFF718198),
                fontSize = 9.sp
            )
        }
        Text("›", color = LibraryAccent, fontSize = 24.sp)
    }
}

private fun videoPermissions(): Array<String> {
    return when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

private fun readVideoAccess(context: Context): VideoAccess {
    fun granted(permission: String): Boolean {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    return when {
        Build.VERSION.SDK_INT >= 34 -> {
            val full = granted(Manifest.permission.READ_MEDIA_VIDEO)
            val partial = granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            VideoAccess(allowed = full || partial, fullAccess = full)
        }
        Build.VERSION.SDK_INT >= 33 -> {
            val full = granted(Manifest.permission.READ_MEDIA_VIDEO)
            VideoAccess(allowed = full, fullAccess = full)
        }
        else -> {
            val full = granted(Manifest.permission.READ_EXTERNAL_STORAGE)
            VideoAccess(allowed = full, fullAccess = full)
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

private fun formatSize(sizeBytes: Long): String {
    val megabytes = sizeBytes / (1024.0 * 1024.0)
    return if (megabytes >= 1024) {
        String.format("%.1f GB", megabytes / 1024)
    } else {
        String.format("%.0f MB", megabytes)
    }
}


private object ThumbnailMemoryCache {
    private val maxSizeKb = (Runtime.getRuntime().maxMemory() / 1024L / 12L)
        .coerceIn(1_024L, 16_384L)
        .toInt()

    private val cache = object : LruCache<String, Bitmap>(maxSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        if (cache.get(key) == null) cache.put(key, bitmap)
    }
}

@Composable
private fun VideoThumbnail(video: LibraryVideo) {
    val context = LocalContext.current
    val thumbnailKey = "${video.uri}|${video.sizeBytes}|${video.dateAddedSeconds}"
    val thumbnail by produceState<Bitmap?>(initialValue = null, key1 = thumbnailKey) {
        value = withContext(Dispatchers.IO) {
            ThumbnailMemoryCache.get(thumbnailKey)
                ?: ThumbnailDiskCache.get(context, thumbnailKey)?.also {
                    ThumbnailMemoryCache.put(thumbnailKey, it)
                }
                ?: loadVideoThumbnail(context, video.uri).also { bitmap ->
                    if (bitmap != null) {
                        ThumbnailMemoryCache.put(thumbnailKey, bitmap)
                        ThumbnailDiskCache.put(context, thumbnailKey, bitmap)
                    }
                }
        }
    }

    if (thumbnail != null) {
        Image(
            bitmap = thumbnail!!.asImageBitmap(),
            contentDescription = "Miniatura del vídeo",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    } else {
        Text("VÍDEO", color = LibraryAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

private fun loadVideoThumbnail(context: Context, uri: android.net.Uri): Bitmap? {
    // First ask Android's MediaStore thumbnail provider.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val mediaStoreThumbnail = runCatching {
            context.contentResolver.loadThumbnail(uri, Size(240, 160), null)
        }.getOrNull()
        if (mediaStoreThumbnail != null) return mediaStoreThumbnail
    }

    // Some device/gallery providers fail to return MediaStore thumbnails.
    // Fall back to decoding a frame directly from the content URI.
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                1_000_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                240,
                160
            ) ?: retriever.getScaledFrameAtTime(
                0L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                240,
                160
            ) ?: retriever.getScaledFrameAtTime(
                -1L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                240,
                160
            )
        } else {
            val frame = retriever.getFrameAtTime(
                1_000_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.getFrameAtTime(
                0L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.getFrameAtTime(
                -1L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )

            frame?.let {
                val scale = minOf(
                    240f / it.width,
                    160f / it.height,
                    1f
                )
                val targetWidth = (it.width * scale).toInt().coerceAtLeast(1)
                val targetHeight = (it.height * scale).toInt().coerceAtLeast(1)
                if (targetWidth == it.width && targetHeight == it.height) {
                    it
                } else {
                    Bitmap.createScaledBitmap(it, targetWidth, targetHeight, true)
                        .also { scaled -> if (scaled !== it) it.recycle() }
                }
            }
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
