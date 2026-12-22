package com.ank.shadow

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ank.shadow.ui.ANKShadowTheme
import com.ank.shadow.ui.BrowserScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ANKShadowTheme {
                BrowserScreen(
                    isShadow = false,
                    onOpenShadow = { startActivity(Intent(this, ShadowActivity::class.java)) },
                    onCloseShadow = { finish() }
                )
            }
        }
    }
}
