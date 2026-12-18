package com.ank.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.ank.player.downloads.DownloadQueueRepository
import com.ank.player.downloads.DownloadRules
import com.ank.player.downloads.VideoDownloadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val DownloadBlue = Color(0xFF1769D2)
private val DownloadInk = Color(0xFF17243A)
private val DownloadMuted = Color(0xFF6D7C92)

@Composable
fun DownloadsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    var url by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var entries by remember { mutableStateOf(emptyList<WorkInfo>()) }

    LaunchedEffect(Unit) {
        while (true) {
            entries = withContext(Dispatchers.IO) {
                runCatching {
                    WorkManager.getInstance(context)
                        .getWorkInfosByTag(VideoDownloadWorker.TAG)
                        .get()
                        .sortedByDescending { it.state == WorkInfo.State.RUNNING }
                }.getOrDefault(emptyList())
            }
            delay(1500)
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text("Descargas", color = DownloadInk, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Prepara vídeos para verlos sin conexión.",
            color = DownloadMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 3.dp, bottom = 16.dp)
        )

        Card(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Añadir enlace de vídeo", color = DownloadInk, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; message = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Enlace directo al archivo") },
                    placeholder = { Text("https://servidor.com/video.mp4") },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Nombre (opcional)") },
                    placeholder = { Text("Mi vídeo") },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "La aplicación conserva el archivo parcial y reintenta cuando vuelve la conexión. La reanudación exacta depende de que el servidor admita solicitudes HTTP Range.",
                    color = DownloadMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val validation = DownloadRules.validateDirectVideoUrl(url)
                        if (validation != null) {
                            message = validation
                        } else {
                            DownloadQueueRepository.enqueue(context, url, title)
                            message = "Añadido a la cola. Se descargará cuando haya conexión."
                            url = ""
                            title = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DownloadBlue)
                ) {
                    Text("AÑADIR A DESCARGAS", fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                }
                message?.let {
                    Text(it, color = DownloadBlue, fontSize = 12.sp, modifier = Modifier.padding(top = 9.dp))
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Cola de descargas", color = DownloadInk, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("${entries.size}", color = DownloadMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))

        if (entries.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF5FF)),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("Todavía no hay descargas", color = DownloadInk, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Los vídeos terminados se guardan en Películas/ANK Player.",
                        color = DownloadMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(entries, key = { it.id.toString() }) { item ->
                    DownloadItem(item = item, onPause = {
                        WorkManager.getInstance(context).cancelWorkById(item.id)
                    }, onResume = {
                        DownloadQueueRepository.enqueue(
                            context,
                            item.inputData.getString(VideoDownloadWorker.KEY_URL).orEmpty(),
                            item.inputData.getString(VideoDownloadWorker.KEY_TITLE).orEmpty()
                        )
                    })
                }
            }
        }
    }
}

@Composable
private fun DownloadItem(item: WorkInfo, onPause: () -> Unit, onResume: () -> Unit) {
    val title = item.progress.getString(VideoDownloadWorker.KEY_TITLE)
        ?: item.inputData.getString(VideoDownloadWorker.KEY_TITLE)
        ?: "Vídeo"
    val downloaded = item.progress.getLong(VideoDownloadWorker.KEY_DOWNLOADED, 0L)
    val total = item.progress.getLong(VideoDownloadWorker.KEY_TOTAL, -1L)
    val percent = item.progress.getInt(VideoDownloadWorker.KEY_PROGRESS, 0)
    val running = item.state == WorkInfo.State.RUNNING
    val waiting = item.state == WorkInfo.State.ENQUEUED || item.state == WorkInfo.State.BLOCKED
    val retryable = item.state == WorkInfo.State.CANCELLED || item.state == WorkInfo.State.FAILED
    val status = when (item.state) {
        WorkInfo.State.ENQUEUED -> "En espera de conexión"
        WorkInfo.State.BLOCKED -> "En cola"
        WorkInfo.State.RUNNING -> if (total > 0L) "Descargando · $percent%" else "Descargando"
        WorkInfo.State.SUCCEEDED -> "Guardado en el teléfono"
        WorkInfo.State.FAILED -> item.outputData.getString(VideoDownloadWorker.KEY_ERROR) ?: "No se pudo descargar"
        WorkInfo.State.CANCELLED -> "Pausada · archivo parcial conservado"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = DownloadInk, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(status, color = DownloadMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            if (running || waiting) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { if (total > 0L) percent / 100f else 0f },
                    modifier = Modifier.fillMaxWidth(),
                    color = DownloadBlue,
                    trackColor = Color(0xFFE4ECF8)
                )
                if (downloaded > 0L) {
                    Text(
                        if (total > 0L) "${formatBytes(downloaded)} de ${formatBytes(total)}" else "${formatBytes(downloaded)} recibidos",
                        color = DownloadMuted,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            if (running || retryable) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = if (running) onPause else onResume,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (running) Color(0xFFEAF1FB) else DownloadBlue,
                            contentColor = if (running) DownloadBlue else Color.White
                        ),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                    ) {
                        Text(if (running) "Pausar" else "Reanudar")
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}
