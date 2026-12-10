package com.ank.player

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.ank.player.ui.HomeScreen
import com.ank.player.ui.PlayerScreen
import com.ank.player.ui.theme.ANKPlayerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ANKPlayerTheme {
                ANKPlayerApp()
            }
        }
    }
}

@Composable
private fun ANKPlayerApp() {
    val context = LocalContext.current
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not offer persistable permissions.
            }
            selectedVideo = uri
        }
    }

    val openVideo = {
        videoPicker.launch(arrayOf("video/*"))
    }

    if (selectedVideo == null) {
        HomeScreen(onOpenVideo = openVideo)
    } else {
        BackHandler {
            selectedVideo = null
        }
        PlayerScreen(
            uri = selectedVideo!!,
            onBack = { selectedVideo = null }
        )
    }
}
