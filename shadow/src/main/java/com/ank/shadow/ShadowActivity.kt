package com.ank.shadow

import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ank.shadow.ui.ANKShadowTheme
import com.ank.shadow.ui.BrowserScreen

/** Sombra uses a separate WebView data directory and clears it between sessions. */
class ShadowActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val firstActivityInProcess = !webViewDirectoryConfigured
        if (firstActivityInProcess) {
            // Must run once per process, before any WebView or CookieManager initializes.
            WebView.setDataDirectorySuffix("ank_shadow")
            webViewDirectoryConfigured = true
        }
        super.onCreate(savedInstanceState)

        // A restored Activity in the same process is a rotation: preserve the current session.
        // A cold process start or a fresh launch starts a new private session and clears leftovers.
        val isNewSession = firstActivityInProcess || savedInstanceState == null
        if (isNewSession) {
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies {
                CookieManager.getInstance().flush()
                runOnUiThread { showBrowser() }
            }
        } else {
            showBrowser()
        }
    }

    private fun showBrowser() {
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

    private companion object {
        @Volatile
        var webViewDirectoryConfigured: Boolean = false
    }
}
