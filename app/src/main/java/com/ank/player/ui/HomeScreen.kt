package com.ank.player.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AnkBlue = Color(0xFF1769D2)
private val AnkNavy = Color(0xFF15243B)
private val AnkTextMuted = Color(0xFF6D7C92)
private val AnkPage = Color(0xFFF4F7FC)
private val AnkPaleBlue = Color(0xFFEAF2FF)

data class RecentVideo(
    val uri: Uri,
    val displayName: String
)

@Composable
fun HomeScreen(
    onOpenVideo: () -> Unit,
    onOpenLibrary: () -> Unit,
    recentVideos: List<RecentVideo>,
    onOpenRecent: (Uri) -> Unit
) {
    var destination by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        containerColor = AnkPage,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 4.dp) {
                NavigationBarItem(
                    selected = destination == 0,
                    onClick = { destination = 0 },
                    icon = { Text("⌂", fontSize = 21.sp) },
                    label = { Text("Inicio", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = destination == 1,
                    onClick = { destination = 1 },
                    icon = { Text("▷", fontSize = 19.sp) },
                    label = { Text("YouTube", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = destination == 2,
                    onClick = { destination = 2 },
                    icon = { Text("↓", fontSize = 22.sp) },
                    label = { Text("Descargas", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { onOpenLibrary() },
                    icon = { Text("▦", fontSize = 19.sp) },
                    label = { Text("Biblioteca", fontSize = 10.sp) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(AnkPage)
        ) {
            when (destination) {
                1 -> YouTubeScreen(Modifier.fillMaxSize())
                2 -> DownloadsScreen(Modifier.fillMaxSize())
                else -> HomeDashboard(
                    onOpenVideo = onOpenVideo,
                    onOpenLibrary = onOpenLibrary,
                    onOpenYouTube = { destination = 1 },
                    onOpenDownloads = { destination = 2 },
                    recentVideos = recentVideos,
                    onOpenRecent = onOpenRecent
                )
            }
        }
    }
}

@Composable
private fun HomeDashboard(
    onOpenVideo: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenDownloads: () -> Unit,
    recentVideos: List<RecentVideo>,
    onOpenRecent: (Uri) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(AnkBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Text("ANK", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
                Column(Modifier.padding(start = 10.dp)) {
                    Text("ANK PLAYER", color = AnkNavy, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp)
                    Text("TU CENTRO DE VÍDEOS", color = AnkTextMuted, fontSize = 9.sp, letterSpacing = 1.4.sp)
                }
                Spacer(Modifier.weight(1f))
                Surface(color = Color.White, shape = CircleShape) {
                    Text("0.5.0", color = AnkBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                }
            }
        }

        item {
            Column(Modifier.padding(top = 8.dp)) {
                Text("Tus vídeos.", color = AnkNavy, fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                Text("A tu ritmo.", color = AnkBlue, fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                Text(
                    "Mira online, organiza tus archivos y prepara tu biblioteca para cuando no tengas conexión.",
                    color = AnkTextMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { onOpenYouTube() },
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 2.dp
            ) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(AnkPaleBlue),
                        contentAlignment = Alignment.Center
                    ) { Text("⌕", color = AnkBlue, fontSize = 25.sp, fontWeight = FontWeight.Bold) }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("Buscar en YouTube", color = AnkNavy, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Encuentra vídeos desde la aplicación", color = AnkTextMuted, fontSize = 11.sp)
                    }
                    Text("›", color = AnkBlue, fontSize = 27.sp)
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = AnkBlue,
                shadowElevation = 3.dp
            ) {
                Column(Modifier.padding(19.dp)) {
                    Text("TU BIBLIOTECA, SIN INTERNET", color = Color.White.copy(alpha = 0.78f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Text("""Prepara ahora.
Disfruta después.""", color = Color.White, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
                    Text("Las descargas compatibles continúan cuando vuelve la conexión y guardan los archivos en el teléfono.", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
                    Button(
                        onClick = onOpenDownloads,
                        modifier = Modifier.padding(top = 14.dp).height(44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = AnkBlue),
                        shape = RoundedCornerShape(13.dp)
                    ) { Text("ABRIR DESCARGAS", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                }
            }
        }

        item {
            Text("ACCESOS RÁPIDOS", color = AnkTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickAction("Abrir archivo", "Elegir un vídeo", "＋", onOpenVideo, Modifier.weight(1f))
                QuickAction("Biblioteca", "Tus carpetas", "▦", onOpenLibrary, Modifier.weight(1f))
            }
        }

        if (recentVideos.isNotEmpty()) {
            item {
                Text("VISTOS RECIENTEMENTE", color = AnkTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
            items(recentVideos, key = { it.uri.toString() }) { recent ->
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenRecent(recent.uri) },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(AnkPaleBlue),
                            contentAlignment = Alignment.Center
                        ) { Text("▶", color = AnkBlue, fontSize = 16.sp) }
                        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                            Text(recent.displayName, color = AnkNavy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("ARCHIVO LOCAL", color = AnkTextMuted, fontSize = 9.sp, letterSpacing = 1.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                        Text("›", color = AnkBlue, fontSize = 24.sp)
                    }
                }
            }
        }

        item {
            Text(
                "ANK PLAYER · BLANCO Y AZUL · SIN PUBLICIDAD",
                color = AnkTextMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp)
            )
        }
    }
}

@Composable
private fun QuickAction(
    title: String,
    subtitle: String,
    glyph: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(13.dp)) {
            Text(glyph, color = AnkBlue, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text(title, color = AnkNavy, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            Text(subtitle, color = AnkTextMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
