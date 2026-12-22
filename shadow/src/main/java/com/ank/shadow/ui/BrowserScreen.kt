package com.ank.shadow.ui

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Environment
import android.view.View
import android.webkit.URLUtil
import android.widget.Toast
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import androidx.compose.ui.viewinterop.AndroidView
import com.ank.shadow.browser.BrowserAddressResolver
import com.ank.shadow.browser.BrowserTabsState
import com.ank.shadow.browser.BrowserBookmark
import com.ank.shadow.browser.BrowserHistoryEntry
import com.ank.shadow.browser.BrowserLibraryState
import com.ank.shadow.browser.BrowserLibraryStore
import com.ank.shadow.browser.BrowserDownloadEntry
import com.ank.shadow.browser.BrowserDownloadFilename
import com.ank.shadow.browser.HostBlocklistRepository
import com.ank.shadow.browser.SearchProvider

@Composable
fun BrowserScreen(
    isShadow: Boolean,
    onOpenShadow: () -> Unit,
    onCloseShadow: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val prefs = remember { context.getSharedPreferences("ank_shadow_preferences", Context.MODE_PRIVATE) }

    var providerId by rememberSaveable {
        mutableStateOf(prefs.getString("search_provider", "google") ?: "google")
    }
    val provider = SearchProvider.fromId(providerId)
    var providerMenu by remember { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf("") }
    var currentUrl by rememberSaveable { mutableStateOf("") }
    var tabsState by rememberSaveable(stateSaver = BrowserTabsState.Saver) {
        mutableStateOf(BrowserTabsState())
    }
    val tabs = tabsState.tabs
    val activeTabId = tabsState.activeTabId
    var showHome by rememberSaveable { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var pageError by remember { mutableStateOf<String?>(null) }
    val webRef = remember { mutableStateOf<WebView?>(null) }
    val blocklist = remember { HostBlocklistRepository(context.applicationContext) }
    var blockingEnabled by rememberSaveable {
        mutableStateOf(prefs.getBoolean("ad_block_enabled", true))
    }
    val blockingFlag = remember { AtomicBoolean(blockingEnabled) }
    val blockedRequests = remember { AtomicInteger(0) }
    var blockedCount by remember { mutableIntStateOf(0) }
    var updatingBlocklist by remember { mutableStateOf(false) }
    var blocklistMessage by remember {
        mutableStateOf("Lista local · StevenBlack (MIT)")
    }
    val libraryStore = remember { BrowserLibraryStore(context.applicationContext) }
    var libraryState by remember(isShadow) { mutableStateOf(if (isShadow) BrowserLibraryState() else libraryStore.load()) }
    var libraryDialog by rememberSaveable { mutableStateOf("none") }
    var pageTitle by rememberSaveable { mutableStateOf("") }

    fun persistLibrary(updated: BrowserLibraryState) {
        libraryState = updated
        if (!isShadow) libraryStore.save(updated)
    }
    fun recordVisit(url: String, title: String) {
        if (isShadow) return
        val normalized = url.trim()
        if (normalized.startsWith("https://", true) || normalized.startsWith("http://", true)) {
            persistLibrary(libraryState.recordVisit(normalized, title, System.currentTimeMillis()))
        }
    }
    fun toggleCurrentBookmark() {
        if (isShadow || currentUrl.isBlank()) return
        val updated = if (libraryState.isBookmarked(currentUrl)) libraryState.removeBookmark(currentUrl)
        else libraryState.addBookmark(currentUrl, pageTitle.ifBlank { currentUrl.substringAfter("://").substringBefore('/') })
        persistLibrary(updated)
    }

    fun updateBlocklist() {
        if (updatingBlocklist) return
        updatingBlocklist = true
        blocklistMessage = "Actualizando lista…"
        blocklist.updateAsync { result ->
            updatingBlocklist = false
            if (result.isSuccess) {
                blocklistMessage = "Lista actualizada correctamente."
            } else {
                blocklistMessage = "No se pudo actualizar; se conserva la lista actual."
            }
        }
    }

    fun refreshNavigation(view: WebView) {
        canBack = view.canGoBack()
        canForward = view.canGoForward()
    }

    fun navigate(value: String) {
        val target = BrowserAddressResolver.resolve(value, provider) ?: return
        address = target
        currentUrl = target
        pageTitle = ""
        tabsState = tabsState.updateActiveUrl(target)
        pageError = null
        showHome = false
        webRef.value?.loadUrl(target)
    }

    fun replaceVisiblePage(url: String) {
        webRef.value?.apply {
            stopLoading()
            clearHistory()
            loadUrl(url.ifBlank { "about:blank" })
        }
    }

    fun openTab() {
        val updated = tabsState.open()
        if (updated == tabsState) return
        tabsState = updated
        address = ""
        currentUrl = ""
        pageTitle = ""
        pageError = null
        loading = false
        progress = 0
        showHome = true
        canBack = false
        canForward = false
        replaceVisiblePage("")
    }

    fun selectTab(id: String) {
        val updated = tabsState.select(id)
        if (updated == tabsState) return
        tabsState = updated
        val url = tabsState.activeTab.url
        currentUrl = url
        address = url
        pageTitle = ""
        showHome = url.isBlank()
        pageError = null
        loading = false
        progress = 0
        canBack = false
        canForward = false
        replaceVisiblePage(url)
    }

    fun closeTab(id: String) {
        val wasActive = id == activeTabId
        val updated = tabsState.close(id)
        if (updated == tabsState) return
        tabsState = updated
        if (wasActive) {
            val url = tabsState.activeTab.url
            currentUrl = url
            address = url
            pageTitle = ""
            showHome = url.isBlank()
            pageError = null
            loading = false
            progress = 0
            canBack = false
            canForward = false
            replaceVisiblePage(url)
        }
    }

    fun goHome() {
        address = ""
        currentUrl = ""
        pageTitle = ""
        tabsState = tabsState.updateActiveUrl("")
        pageError = null
        loading = false
        progress = 0
        showHome = true
        canBack = false
        canForward = false
        webRef.value?.loadUrl("about:blank")
    }

    BackHandler(enabled = canBack || !showHome || isShadow) {
        when {
            canBack -> webRef.value?.goBack()
            !showHome -> goHome()
            isShadow -> onCloseShadow()
        }
    }

    DisposableEffect(isShadow) {
        onDispose {
            val view = webRef.value
            // Rotation destroys the composition too; clear only when the Activity is actually closing.
            if (isShadow && activity?.isFinishing == true) clearShadowSession(view, context)
            else view?.stopLoading()
            view?.destroy()
            webRef.value = null
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ANK", color = AnkInk, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.4).sp)
                    Spacer(Modifier.width(3.dp))
                    Box(Modifier.width(5.dp).height(20.dp).clip(RoundedCornerShape(4.dp)).background(AnkRed))
                }
                Text("SHADOW", color = AnkMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp)
            }
            Spacer(Modifier.weight(1f))
            Surface(
                shape = CircleShape,
                color = if (isShadow) Color(0xFFFFEAEB) else AnkPaleBlue
            ) {
                Text(
                    if (isShadow) "SESIÓN SOMBRA" else "MODO NORMAL",
                    color = if (isShadow) AnkRed else AnkBlue,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (isShadow) {
                TextButton(onClick = onCloseShadow) {
                    Text("CERRAR", color = AnkRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            } else {
                TextButton(onClick = onOpenShadow) {
                    Text("SOMBRA", color = AnkRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val id = tab.id
                val selected = id == activeTabId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) AnkPaleBlue else AnkCanvas,
                    modifier = Modifier.padding(end = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { selectTab(id) }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp)) {
                            Text("Pestaña ${index + 1}", color = if (selected) AnkBlue else AnkMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { closeTab(id) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                            Text("×", color = AnkRed, fontSize = 15.sp)
                        }
                    }
                }
            }
            TextButton(onClick = { openTab() }, enabled = tabs.size < BrowserTabsState.MAX_TABS, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("+", color = AnkRed, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                TextButton(onClick = { providerMenu = true }) {
                    Text(provider.shortLabel, color = AnkBlue, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                }
                DropdownMenu(expanded = providerMenu, onDismissRequest = { providerMenu = false }) {
                    SearchProvider.entries.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.label) },
                            onClick = {
                                providerId = item.id
                                prefs.edit().putString("search_provider", item.id).apply()
                                providerMenu = false
                            }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Buscar o escribir dirección", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(15.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Text),
                keyboardActions = KeyboardActions(onGo = { navigate(address) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AnkBlue,
                    unfocusedBorderColor = Color(0xFFDDE3ED),
                    cursorColor = AnkBlue
                )
            )
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = { navigate(address) },
                modifier = Modifier.height(50.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AnkRed),
                contentPadding = PaddingValues(horizontal = 13.dp)
            ) {
                Text("IR", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Switch(
                checked = blockingEnabled,
                onCheckedChange = {
                    blockingEnabled = it
                    blockingFlag.set(it)
                    prefs.edit().putBoolean("ad_block_enabled", it).apply()
                },
                modifier = Modifier.height(30.dp)
            )
            Text("ESCUDO", color = AnkInk, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Text(
                "${blocklist.ruleCount} reglas · $blockedCount bloqueos",
                color = AnkMuted,
                fontSize = 9.sp
            )
            TextButton(onClick = { updateBlocklist() }, enabled = !updatingBlocklist) {
                Text(if (updatingBlocklist) "…" else "ACTUALIZAR", color = AnkBlue, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            blocklistMessage,
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 2.dp),
            color = AnkMuted,
            fontSize = 9.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { toggleCurrentBookmark() }, enabled = !isShadow && currentUrl.isNotBlank()) {
                Text(if (libraryState.isBookmarked(currentUrl)) "★ QUITAR" else "☆ GUARDAR", color = AnkRed, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
            TextButton(onClick = { libraryDialog = "bookmarks" }, enabled = !isShadow) {
                Text("MARCADORES ${libraryState.bookmarks.size}", color = AnkBlue, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
            TextButton(onClick = { libraryDialog = "history" }, enabled = !isShadow) {
                Text("HISTORIAL ${libraryState.history.size}", color = AnkBlue, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
            TextButton(onClick = { libraryDialog = "downloads" }, enabled = !isShadow) {
                Text("DESCARGAS ${libraryState.downloads.size}", color = AnkBlue, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                // Keep the blank WebView from painting over the Compose home screen on first launch.
                // It becomes visible as soon as a URL is opened.
                
                factory = { context ->
                    WebView(context).apply {
                        visibility = if (showHome) View.INVISIBLE else View.VISIBLE
                        setBackgroundColor(AndroidColor.WHITE)
                        overScrollMode = View.OVER_SCROLL_NEVER
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            javaScriptCanOpenWindowsAutomatically = false
                            setSupportMultipleWindows(false)
                            mediaPlaybackRequiresUserGesture = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            cacheMode = WebSettings.LOAD_DEFAULT
                            loadsImagesAutomatically = true
                            setGeolocationEnabled(false)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest
                            ): android.webkit.WebResourceResponse? {
                                val host = request.url.host
                                if (
                                    blockingFlag.get() &&
                                    !request.isForMainFrame &&
                                    blocklist.shouldBlock(host)
                                ) {
                                    blockedRequests.incrementAndGet()
                                    return android.webkit.WebResourceResponse(
                                        "text/plain",
                                        "utf-8",
                                        ByteArrayInputStream(ByteArray(0))
                                    )
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                if (!url.isNullOrBlank() && url != "about:blank") {
                                    currentUrl = url
                                    pageTitle = ""
                                    tabsState = tabsState.updateActiveUrl(url)
                                    address = url
                                    showHome = false
                                    pageError = null
                                }
                                loading = true
                                refreshNavigation(this@apply)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                loading = false
                                progress = 100
                                blockedCount = blockedRequests.get()
                                currentUrl = view?.url?.takeIf { it != "about:blank" }.orEmpty()
                                pageTitle = view?.title.orEmpty()
                                tabsState = tabsState.updateActiveUrl(currentUrl)
                                address = currentUrl
                                if (currentUrl.isNotBlank()) recordVisit(currentUrl, pageTitle)
                                refreshNavigation(this@apply)
                            }

                            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    loading = false
                                    pageError = error?.description?.toString() ?: "No se pudo cargar la página."
                                }
                            }
                        }

                        setDownloadListener { rawUrl, userAgent, contentDisposition, mimeType, _ ->
                            if (isShadow) {
                                Toast.makeText(context, "Descargas desactivadas en modo Sombra.", Toast.LENGTH_SHORT).show()
                            } else {
                                val downloadUrl = rawUrl.orEmpty()
                                val downloadUri = runCatching { Uri.parse(downloadUrl) }.getOrNull()
                                val scheme = downloadUri?.scheme?.lowercase()
                                if (downloadUri == null || (scheme != "http" && scheme != "https")) {
                                    Toast.makeText(context, "Esta dirección de descarga no es compatible.", Toast.LENGTH_SHORT).show()
                                } else {
                                    runCatching {
                                        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                        val guessedName = URLUtil.guessFileName(downloadUrl, contentDisposition, mimeType)
                                        val downloadsDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                                        val fileName = BrowserDownloadFilename.uniqueName(guessedName) {
                                            File(downloadsDirectory, it).exists()
                                        }
                                        val request = DownloadManager.Request(downloadUri)
                                            .setTitle(fileName)
                                            .setDescription("Descargando desde ANK Shadow")
                                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                            .setAllowedOverRoaming(false)
                                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                                        mimeType?.takeIf { it.isNotBlank() }?.let { request.setMimeType(it) }
                                        userAgent?.takeIf { it.isNotBlank() }?.let { request.addRequestHeader("User-Agent", it) }
                                        request.allowScanningByMediaScanner()
                                        val downloadId = manager.enqueue(request)
                                        persistLibrary(libraryState.recordDownload(BrowserDownloadEntry(downloadId, downloadUrl, fileName, System.currentTimeMillis())))
                                        Toast.makeText(context, "Descarga en cola: $fileName", Toast.LENGTH_LONG).show()
                                    }.onFailure {
                                        Toast.makeText(context, "No se pudo iniciar la descarga.", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                pageTitle = title.orEmpty()
                                view?.url?.let { loadedUrl ->
                                    if (loadedUrl.isNotBlank() && loadedUrl != "about:blank") recordVisit(loadedUrl, pageTitle)
                                }
                                super.onReceivedTitle(view, title)
                            }

                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress.coerceIn(0, 100)
                                loading = newProgress < 100
                                blockedCount = blockedRequests.get()
                                super.onProgressChanged(view, newProgress)
                            }

                            override fun onPermissionRequest(request: PermissionRequest) {
                                request.deny()
                            }

                            override fun onGeolocationPermissionsShowPrompt(
                                origin: String,
                                callback: android.webkit.GeolocationPermissions.Callback
                            ) {
                                callback.invoke(origin, false, false)
                            }
                        }

                        webRef.value = this
                        loadUrl(currentUrl.takeIf { it.isNotBlank() } ?: "about:blank")
                    }
                },
                update = { view ->
                    view.visibility = if (showHome) View.INVISIBLE else View.VISIBLE
                    if (webRef.value !== view) webRef.value = view
                }
            )

            if (showHome) {
                HomeLanding(
                    isShadow = isShadow,
                    selectedProvider = provider,
                    blockingEnabled = blockingEnabled,
                    ruleCount = blocklist.ruleCount,
                    onSelectProvider = {
                        providerId = it.id
                        prefs.edit().putString("search_provider", it.id).apply()
                    },
                    onSearch = { navigate(it) }
                )
            }

            if (loading && !showHome) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    color = AnkRed,
                    trackColor = AnkPaleBlue
                )
            }

            pageError?.let { message ->
                Card(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF2F2))
                ) {
                    Column(Modifier.padding(17.dp)) {
                        Text("No se pudo abrir esta página", color = AnkInk, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(5.dp))
                        Text(message, color = AnkMuted, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = { navigate(currentUrl.ifBlank { address }) }) {
                            Text("REINTENTAR", color = AnkRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        BrowserControls(
            canGoBack = canBack,
            canGoForward = canForward,
            canReload = currentUrl.isNotBlank(),
            onBack = { webRef.value?.goBack() },
            onForward = { webRef.value?.goForward() },
            onHome = { goHome() },
            onReload = { webRef.value?.reload() }
        )
        if (libraryDialog != "none") {
            BrowserLibraryDialog(
                showHistory = libraryDialog == "history",
                bookmarks = libraryState.bookmarks,
                history = libraryState.history,
                downloads = libraryState.downloads,
                showDownloads = libraryDialog == "downloads",
                onDismiss = { libraryDialog = "none" },
                onOpen = { url -> libraryDialog = "none"; navigate(url) },
                onRemoveBookmark = { url -> persistLibrary(libraryState.removeBookmark(url)) },
                onClearHistory = { persistLibrary(libraryState.clearHistory()) },
                onClearDownloads = { persistLibrary(libraryState.clearDownloads()) },
                onOpenDownloads = {
                    runCatching { context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
                        .onFailure { Toast.makeText(context, "Abre la carpeta Descargas del teléfono.", Toast.LENGTH_SHORT).show() }
                }
            )
        }
    }
}

@Composable
private fun HomeLanding(
    isShadow: Boolean,
    selectedProvider: SearchProvider,
    blockingEnabled: Boolean,
    ruleCount: Int,
    onSelectProvider: (SearchProvider) -> Unit,
    onSearch: (String) -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Card(shape = RoundedCornerShape(25.dp), colors = CardDefaults.cardColors(containerColor = AnkInk)) {
            Column(Modifier.padding(22.dp)) {
                Text("TU PRIVACIDAD. TU CONTROL.", color = Color(0xFFFFB9BD), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(12.dp))
                Text("Navega a tu manera.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.7).sp)
                Spacer(Modifier.height(8.dp))
                Text("Un navegador ANK rápido, claro y sin complicaciones.", color = Color(0xFFD7DFED), fontSize = 14.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(17.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = AnkRed) {
                    Text(
                        if (isShadow) "PERFIL TEMPORAL ACTIVO" else "PERFIL NORMAL",
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(23.dp))
        Text("ELIGE TU BUSCADOR", color = AnkMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.3.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SearchProvider.entries.forEach { item ->
                AssistChip(
                    onClick = { onSelectProvider(item) },
                    label = { Text(item.label, fontSize = 12.sp) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (item == selectedProvider) AnkPaleBlue else AnkCanvas,
                        labelColor = if (item == selectedProvider) AnkBlue else AnkInk
                    )
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Card(shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = AnkCanvas)) {
            Column(Modifier.padding(17.dp)) {
                Text(if (isShadow) "Sesión Sombra" else "Modo Normal", color = AnkInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (isShadow) {
                        "Este perfil WebView está separado del modo Normal. Al cerrar se eliminan cookies, caché y almacenamiento web de este perfil."
                    } else {
                        "Conserva las cookies de los sitios para no iniciar sesión cada vez. El historial y los marcadores se guardan localmente; el modo Sombra no registra tus visitas."
                    },
                    color = AnkMuted,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(AnkRed))
            Spacer(Modifier.width(8.dp))
            Text(
                if (blockingEnabled) {
                    "El escudo filtra solicitudes a dominios publicitarios y de seguimiento conocidos ($ruleCount reglas). Algunos anuncios pueden pasar si comparten servidor con la página."
                } else {
                    "El escudo está desactivado. Puedes activarlo desde la barra superior del navegador."
                },
                color = AnkMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(Modifier.height(25.dp))
        Text("ANK SHADOW  •  TU NAVEGADOR", color = AnkMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun BrowserControls(
    canGoBack: Boolean,
    canGoForward: Boolean,
    canReload: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onReload: () -> Unit
) {
    Surface(color = Color.White, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControlButton("‹", "ATRÁS", canGoBack, onBack)
            ControlButton("›", "ADELANTE", canGoForward, onForward)
            ControlButton("⌂", "INICIO", true, onHome)
            ControlButton("↻", "RECARGAR", canReload, onReload)
        }
    }
}

@Composable
private fun ControlButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.height(48.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(symbol, fontSize = 21.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
            Text(label, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.35.sp)
        }
    }
}

@Composable
private fun BrowserLibraryDialog(
    showHistory: Boolean,
    bookmarks: List<BrowserBookmark>,
    history: List<BrowserHistoryEntry>,
    downloads: List<BrowserDownloadEntry>,
    showDownloads: Boolean,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearDownloads: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when { showDownloads -> "Descargas"; showHistory -> "Historial"; else -> "Marcadores" }) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 410.dp).verticalScroll(rememberScrollState())) {
                if (showDownloads && downloads.isEmpty()) {
                    Text("Todavía no has iniciado descargas desde el perfil Normal.", color = AnkMuted, fontSize = 13.sp)
                } else if (showDownloads) {
                    downloads.forEach { entry ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.fileName, color = AnkInk, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                Text(entry.url, color = AnkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 10.sp)
                                Text(dateFormatter.format(Date(entry.startedAt)), color = AnkMuted, fontSize = 9.sp)
                            }
                        }
                        HorizontalDivider(color = AnkCanvas)
                    }
                    Text("El progreso y la finalización se muestran en las notificaciones y en Descargas de Android.", color = AnkMuted, fontSize = 10.sp)
                } else if (showHistory && history.isEmpty()) {
                    Text("Todavía no hay páginas visitadas en el perfil Normal.", color = AnkMuted, fontSize = 13.sp)
                } else if (!showHistory && !showDownloads && bookmarks.isEmpty()) {
                    Text("Guarda una página con ☆ GUARDAR para encontrarla aquí.", color = AnkMuted, fontSize = 13.sp)
                } else if (showHistory) {
                    history.forEach { entry ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, color = AnkInk, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                Text(entry.url, color = AnkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 10.sp)
                                Text(dateFormatter.format(Date(entry.visitedAt)), color = AnkMuted, fontSize = 9.sp)
                            }
                            TextButton(onClick = { onOpen(entry.url) }) { Text("ABRIR", color = AnkBlue, fontWeight = FontWeight.Bold, fontSize = 10.sp) }
                        }
                        HorizontalDivider(color = AnkCanvas)
                    }
                } else {
                    bookmarks.forEach { bookmark ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(bookmark.title, color = AnkInk, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                Text(bookmark.url, color = AnkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 10.sp)
                            }
                            TextButton(onClick = { onOpen(bookmark.url) }) { Text("ABRIR", color = AnkBlue, fontWeight = FontWeight.Bold, fontSize = 10.sp) }
                            TextButton(onClick = { onRemoveBookmark(bookmark.url) }) { Text("×", color = AnkRed, fontSize = 18.sp) }
                        }
                        HorizontalDivider(color = AnkCanvas)
                    }
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showDownloads) {
                    if (downloads.isNotEmpty()) TextButton(onClick = onClearDownloads) {
                        Text("LIMPIAR LISTA", color = AnkRed, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                    TextButton(onClick = onOpenDownloads) {
                        Text("VER DESCARGAS", color = AnkBlue, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                } else if (showHistory && history.isNotEmpty()) TextButton(onClick = onClearHistory) {
                    Text("BORRAR", color = AnkRed, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
                TextButton(onClick = onDismiss) { Text("CERRAR", color = AnkBlue, fontWeight = FontWeight.Bold, fontSize = 10.sp) }
            }
        }
    )
}

private fun clearShadowSession(view: WebView?, context: Context) {
    view?.apply {
        stopLoading()
        clearHistory()
        clearCache(true)
        clearFormData()
        clearSslPreferences()
    }
    WebStorage.getInstance().deleteAllData()
    WebViewDatabase.getInstance(context).clearFormData()
    WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
    CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush() }
    CookieManager.getInstance().flush()
}
