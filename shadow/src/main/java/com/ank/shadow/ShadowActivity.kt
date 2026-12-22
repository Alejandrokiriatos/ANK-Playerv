package com.ank.shadow

import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ank.shadow.ui.ANKShadowTheme
import com.ank.shadow.ui.BrowserScreen

/** A separate process and WebView data directory keep Sombra isolated from Normal. */
class ShadowActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must happen before WebView or CookieManager initializes in this process.
        WebView.setDataDirectorySuffix("ank_shadow")
        super.onCreate(savedInstanceState)

        // Remove leftovers if Android previously killed the private process.
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies {
            CookieManager.getInstance().flush()
            runOnUiThread {
                setContent {
                    ANKShadowTheme {
                        BrowserScreen(
                            isShadow = true,
                            onOpenShadow = {},
                            onCloseShadow = { finish() }
                        )
                    }
                }
            }
        }
    }
}
