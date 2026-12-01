package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.Lk21AdBlocker
import com.example.data.Lk21Scripts
import com.example.data.Lk21StreamExtractor
import com.example.data.Lk21WebScraperEngine
import com.example.ui.components.TvActionButton
import com.example.ui.components.VirtualCursorPointer
import com.example.ui.components.dispatchTouchClickToWebView
import com.example.ui.components.isRemoteConfirmKey
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.TextSecondary
import org.json.JSONObject
import java.io.ByteArrayInputStream

private class PortalWebViewHolder {
    var instance: WebView? = null
}

private tailrec fun Context.findPortalActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPortalActivity()
    else -> null
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TvPortalBrowserScreen(
    initialUrl: String,
    baseUrl: String,
    adBlockEnabled: Boolean,
    cursorSpeed: Float,
    onCatalogExtracted: (rawJson: String, sourceUrl: String) -> Unit,
    onPlayDirectStream: ((streamUrl: String, pageTitle: String, pageUrl: String) -> Unit)? = null,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier,
    showBackToNativeButton: Boolean = true
) {
    val webViewHolder = remember { PortalWebViewHolder() }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var cursorActive by remember { mutableStateOf(true) }
    var toolbarVisible by remember { mutableStateOf(true) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    var cursorX by remember { mutableFloatStateOf(400f) }
    var cursorY by remember { mutableFloatStateOf(260f) }
    var containerWidthPx by remember { mutableFloatStateOf(1280f) }
    var containerHeightPx by remember { mutableFloatStateOf(720f) }

    val webContainerFocus = remember { FocusRequester() }
    val toolbarFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { webContainerFocus.requestFocus() }
    }

    BackHandler(enabled = showBackToNativeButton || !toolbarVisible || customFullscreenView != null || webViewHolder.instance?.canGoBack() == true) {
        when {
            customFullscreenView != null -> {
                runCatching { customFullscreenCallback?.onCustomViewHidden() }
                customFullscreenView = null
                customFullscreenCallback = null
            }
            !toolbarVisible -> {
                toolbarVisible = true
            }
            webViewHolder.instance?.canGoBack() == true -> {
                runCatching { webViewHolder.instance?.goBack() }
            }
            showBackToNativeButton -> onBackToHome()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewHolder.instance?.apply {
                    stopLoading()
                    webChromeClient = null
                    webViewClient = WebViewClient()
                    (parent as? ViewGroup)?.removeView(this)
                    destroy()
                }
            }
            webViewHolder.instance = null
        }
    }

    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(customFullscreenView) {
        val activity = context.findPortalActivity()
        val window = activity?.window
        if (customFullscreenView != null && window != null) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (customFullscreenView != null && window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaObsidian)
    ) {
        if (customFullscreenView == null && toolbarVisible) {
        Surface(
            color = CinemaSurface,
            tonalElevation = 4.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showBackToNativeButton) {
                            item {
                                TvActionButton(
                                    label = "Tampilan TV",
                                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                                    onClick = onBackToHome,
                                    modifier = Modifier.focusRequester(toolbarFocus),
                                    testTag = "portal_back_home"
                                )
                            }
                        }
                        item {
                            TvActionButton(
                                label = "Beranda LK21",
                                icon = Icons.Filled.Home,
                                onClick = { runCatching { webViewHolder.instance?.loadUrl(baseUrl) } },
                                modifier = if (!showBackToNativeButton) Modifier.focusRequester(toolbarFocus) else Modifier,
                                testTag = "portal_home_url"
                            )
                        }
                        item {
                            TvActionButton(
                                label = if (cursorActive) "Kursor: ON" else "Kursor: OFF",
                                icon = Icons.Filled.Mouse,
                                isPrimary = cursorActive,
                                onClick = {
                                    cursorActive = !cursorActive
                                    if (cursorActive) {
                                        runCatching { webContainerFocus.requestFocus() }
                                    }
                                },
                                testTag = "portal_toggle_cursor"
                            )
                        }
                        item {
                            TvActionButton(
                                label = "Gulir Atas",
                                icon = Icons.Filled.ArrowUpward,
                                onClick = { runCatching { webViewHolder.instance?.scrollBy(0, -320) } },
                                testTag = "portal_scroll_up"
                            )
                        }
                        item {
                            TvActionButton(
                                label = "Gulir Bawah",
                                icon = Icons.Filled.ArrowDownward,
                                onClick = { runCatching { webViewHolder.instance?.scrollBy(0, 320) } },
                                testTag = "portal_scroll_down"
                            )
                        }
                        item {
                            TvActionButton(
                                label = "Sinkron Katalog",
                                icon = Icons.Filled.Sync,
                                onClick = {
                                    runCatching {
                                        webViewHolder.instance?.evaluateJavascript(Lk21Scripts.extractCatalogJs) { raw ->
                                            val clean = runCatching {
                                                if (raw != null && raw != "null") {
                                                    JSONObject("{\"v\":$raw}").getString("v")
                                                } else null
                                            }.getOrNull()
                                            if (clean != null) {
                                                onCatalogExtracted(clean, currentUrl)
                                                statusNotice = "Katalog TV berhasil disinkronkan!"
                                            }
                                        }
                                    }
                                },
                                testTag = "portal_sync_catalog"
                            )
                        }
                        item {
                            TvActionButton(
                                label = "Putar Native",
                                icon = Icons.Filled.PlayArrow,
                                isPrimary = true,
                                onClick = {
                                    val activeUrl = currentUrl
                                    val pageTitle = webViewHolder.instance?.title
                                        ?.substringBefore(" - ")
                                        ?.ifBlank { "Film LK21" }
                                        ?: "Film LK21"
                                    onPlayDirectStream?.invoke(activeUrl, pageTitle, activeUrl)
                                },
                                testTag = "portal_play_native"
                            )
                        }
                        item {
                            TvActionButton(
                                label = "Layar Penuh",
                                icon = Icons.Filled.Fullscreen,
                                onClick = {
                                    toolbarVisible = false
                                    runCatching { webContainerFocus.requestFocus() }
                                },
                                testTag = "portal_fullscreen"
                            )
                        }
                        item {
                            TvActionButton(
                                label = "Muat Ulang",
                                icon = Icons.Filled.Refresh,
                                onClick = { runCatching { webViewHolder.instance?.reload() } },
                                testTag = "portal_reload"
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = currentUrl,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (statusNotice != null) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = statusNotice.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = CinemaGold
                        )
                    }
                }

                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        color = CinemaCrimson,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusRequester(webContainerFocus)
                .focusable()
                .onPreviewKeyEvent { ev ->
                    if (!cursorActive || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val step = cursorSpeed * 1.4f
                    val maxX = containerWidthPx.coerceAtLeast(100f)
                    val maxY = containerHeightPx.coerceAtLeast(100f)
                    when (ev.key) {
                        Key.DirectionLeft -> {
                            cursorX = (cursorX - step).coerceIn(16f, maxX - 16f)
                            true
                        }
                        Key.DirectionRight -> {
                            cursorX = (cursorX + step).coerceIn(16f, maxX - 16f)
                            true
                        }
                        Key.DirectionUp -> {
                            if (cursorY <= 24f && toolbarVisible) {
                                runCatching { toolbarFocus.requestFocus() }
                                true
                            } else {
                                cursorY = (cursorY - step).coerceIn(16f, maxY - 16f)
                                true
                            }
                        }
                        Key.DirectionDown -> {
                            val nextY = cursorY + step
                            if (nextY >= maxY - 24f) {
                                runCatching { webViewHolder.instance?.scrollBy(0, 180) }
                            }
                            cursorY = nextY.coerceIn(16f, maxY - 16f)
                            true
                        }
                        else -> {
                            if (isRemoteConfirmKey(ev.key)) {
                                webViewHolder.instance?.let {
                                    runCatching { dispatchTouchClickToWebView(it, cursorX, cursorY) }
                                }
                                true
                            } else {
                                false
                            }
                        }
                    }
                }
        ) {
            val density = LocalDensity.current
            LaunchedEffect(maxWidth, maxHeight) {
                with(density) {
                    containerWidthPx = maxWidth.toPx()
                    containerHeightPx = maxHeight.toPx()
                    cursorX = containerWidthPx / 2f
                    cursorY = containerHeightPx / 2f
                }
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    runCatching {
                        WebView(ctx).apply {
                            setBackgroundColor(Color.parseColor("#0A0D14"))
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                userAgentString = Lk21WebScraperEngine.buildCompatibleUserAgent(ctx)
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            }
                            val portalWebView = this
                            runCatching {
                                CookieManager.getInstance().apply {
                                    setAcceptCookie(true)
                                    setAcceptThirdPartyCookies(portalWebView, true)
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    if (adBlockEnabled && Lk21AdBlocker.isAdRequest(request?.url?.toString())) {
                                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString()
                                    if (target != null && Lk21StreamExtractor.isDirectMediaUrl(target) && onPlayDirectStream != null) {
                                        val title = view?.title?.substringBefore(" - ")?.ifBlank { "Film LK21" } ?: "Film LK21"
                                        onPlayDirectStream.invoke(target, title, currentUrl)
                                        return true
                                    }
                                    if (adBlockEnabled && !Lk21AdBlocker.shouldAllowNavigation(target, baseUrl)) {
                                        statusNotice = "Iklan pop-up diblokir"
                                        return true
                                    }
                                    return false
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    handler?.cancel()
                                    statusNotice = "Koneksi TLS ditolak oleh sertifikat"
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?
                                ): Boolean {
                                    runCatching {
                                        (view?.parent as? ViewGroup)?.removeView(view)
                                        view?.destroy()
                                    }
                                    webViewHolder.instance = null
                                    statusNotice = "Halaman dimuat ulang"
                                    return true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (url != null) currentUrl = url
                                    runCatching {
                                        view?.evaluateJavascript(Lk21Scripts.extractCatalogJs) { raw ->
                                            val clean = runCatching {
                                                if (raw != null && raw != "null") {
                                                    JSONObject("{\"v\":$raw}").getString("v")
                                                } else null
                                            }.getOrNull()
                                            if (clean != null && clean.contains("\"movies\":[{")) {
                                                onCatalogExtracted(clean, url ?: baseUrl)
                                            }
                                        }
                                    }
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    customFullscreenView = view
                                    customFullscreenCallback = callback
                                }

                                override fun onHideCustomView() {
                                    customFullscreenView = null
                                    customFullscreenCallback = null
                                }
                            }
                            loadUrl(initialUrl)
                            webViewHolder.instance = this
                        }
                    }.getOrElse {
                        statusNotice = "WebView sistem tidak tersedia"
                        View(ctx)
                    }
                }
            )

            if (customFullscreenView != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            setBackgroundColor(Color.BLACK)
                            runCatching {
                                (customFullscreenView?.parent as? ViewGroup)?.removeView(customFullscreenView)
                                addView(
                                    customFullscreenView,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        }
                    }
                )
            }

            VirtualCursorPointer(
                cursorX = cursorX,
                cursorY = cursorY,
                visible = cursorActive && customFullscreenView == null
            )
        }
    }
}
