package com.ank.player.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AnkBackground = Color(0xFF080B13)
private val AnkCyan = Color(0xFF42D9FF)
private val MutedText = Color(0xFFA5B1C2)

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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AnkBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF36DDF7), Color(0xFF477BFF), Color(0xFF8665F8))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ANK",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp
                )
            }

            Spacer(Modifier.width(12.dp))

            Column {
                Text(
                    text = "ANK PLAYER",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "VIDEO PLAYER",
                    color = MutedText,
                    fontSize = 9.sp,
                    letterSpacing = 2.2.sp
                )
            }

            Spacer(Modifier.weight(1f))

            Surface(
                color = Color(0xFF142333),
                shape = CircleShape
            ) {
                Text(
                    text = "0.1.1",
                    color = AnkCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }

        Spacer(Modifier.height(48.dp))

        Text(
            text = "TU CINE.\nA TU MANERA.",
            color = Color.White,
            fontSize = 34.sp,
            lineHeight = 39.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1.2).sp
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Un reproductor rápido, limpio y hecho para disfrutar tus vídeos.",
            color = MutedText,
            fontSize = 15.sp,
            lineHeight = 23.sp
        )

        Spacer(Modifier.height(30.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF172D43), Color(0xFF17213A), Color(0xFF241D42))
                    )
                )
                .padding(22.dp)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF263B59)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "▶",
                            color = AnkCyan,
                            fontSize = 24.sp
                        )
                    }

                    Spacer(Modifier.width(14.dp))

                    Column {
                        Text(
                            text = "LISTO PARA REPRODUCIR",
                            color = AnkCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Abre tu primer vídeo",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "Selecciona un archivo de tu teléfono y empieza a verlo aquí mismo.",
                    color = Color(0xFFD0D9E8),
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )

                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = onOpenVideo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AnkCyan,
                        contentColor = Color(0xFF06131B)
                    )
                ) {
                    Text(
                        text = "ELEGIR VÍDEO",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.1.sp
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(text = "▶", fontSize = 14.sp)
                }

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = onOpenLibrary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(51.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF203B55),
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "ABRIR MI BIBLIOTECA",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(30.dp))

        Text(
            text = "FORMATOS Y COMPATIBILIDAD",
            color = MutedText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("MP4", "MKV", "MOV", "WEBM").forEach { format ->
                Surface(
                    color = Color(0xFF151E2D),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = format,
                        color = Color(0xFFD7E3F2),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 11.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "La compatibilidad real depende de los códecs disponibles en cada dispositivo.",
            color = Color(0xFF78869A),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )

        if (recentVideos.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))

            Text(
                text = "REPRODUCIDOS RECIENTEMENTE",
                color = MutedText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )

            Spacer(Modifier.height(12.dp))

            recentVideos.forEach { recent ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 9.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF131D2B))
                        .clickable { onOpenRecent(recent.uri) }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color(0xFF203B52)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("▶", color = AnkCyan, fontSize = 15.sp)
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = recent.displayName,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "VÍDEO LOCAL",
                            color = Color(0xFF8292A8),
                            fontSize = 9.sp,
                            letterSpacing = 1.1.sp
                        )
                    }

                    Text("›", color = AnkCyan, fontSize = 25.sp)
                }
            }
        }

        Spacer(Modifier.height(34.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AnkCyan)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "REPRODUCCIÓN LOCAL  •  SIN PUBLICIDAD",
                color = Color(0xFF718096),
                fontSize = 9.sp,
                letterSpacing = 1.1.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
