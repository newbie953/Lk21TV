package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.Lk21AdBlocker
import com.example.data.Lk21Scripts
import com.example.data.Lk21StreamExtractor
import com.example.data.Lk21WebScraperEngine
import com.example.data.ResolvedVideoStream
import com.example.data.SubtitleTrack
import com.example.model.StreamServer
import com.example.ui.components.TvActionButton
import com.example.ui.components.dispatchTouchClickToWebView
import com.example.ui.components.isRemoteConfirmKey
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaEmerald
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

private class SnifferWebViewHolder {
    var instance: WebView? = null
    var lastRequestKey: String = ""
    @Volatile var activePageUrl: String = ""
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private enum class TvResizeOption(val label: String, val mode: Int) {
    FIT("Sesuai Layar", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("Penuh (Zoom)", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    FILL("Lebar Penuh", AspectRatioFrameLayout.RESIZE_MODE_FILL)
}

@OptIn(UnstableApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TvPlayerScreen(
    title: String,
    streamUrl: String,
    servers: List<StreamServer>,
    selectedServerIndex: Int,
    detailPageUrl: String,
    baseUrl: String,
    adBlockEnabled: Boolean,
    cursorSpeed: Float,
    onSwitchServer: (Int) -> Unit,
    onServersDiscovered: (List<StreamServer>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val userAgent = remember(context) { Lk21WebScraperEngine.buildCompatibleUserAgent(context) }

    var hudVisible by remember { mutableStateOf(false) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var retryCounter by remember { mutableIntStateOf(0) }

    val currentStreamUrlState by rememberUpdatedState(streamUrl)
    val currentDetailUrlState by rememberUpdatedState(detailPageUrl)
    val currentServersState by rememberUpdatedState(servers)

    var snifferWebView by remember { mutableStateOf<WebView?>(null) }
    val snifferHolder = remember { SnifferWebViewHolder() }
    val triedServerIndices = remember { mutableSetOf<Int>() }

    var isResolving by remember(streamUrl, retryCounter) { mutableStateOf(true) }
    var resolveStatus by remember(streamUrl, retryCounter) {
        val srvName = servers.getOrNull(selectedServerIndex)?.name ?: "Server LK21"
        mutableStateOf("Menghubungkan $srvName…")
    }
    var resolvedStream by remember(streamUrl, retryCounter) {
        mutableStateOf<ResolvedVideoStream?>(null)
    }
    var isolatedBlobVideoActive by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var hasSeenBlobVideo by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var playerError by remember(streamUrl, retryCounter) { mutableStateOf<String?>(null) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var resizeOption by remember { mutableStateOf(TvResizeOption.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var subtitlesEnabled by remember { mutableStateOf(true) }

    var skipAdDismissed by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var webViewAdDetected by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var skipBannerMessage by remember(streamUrl, retryCounter) { mutableStateOf<String?>(null) }

    val discoveredSubs = remember(streamUrl, retryCounter) { mutableStateListOf<SubtitleTrack>() }
    val followedIframes = remember(streamUrl, retryCounter) { mutableSetOf<String>() }
    val probedUrls = remember(streamUrl, retryCounter) {
        java.util.Collections.synchronizedSet(mutableSetOf<String>())
    }
    val blockedAdStreamUrls = remember(detailPageUrl) {
        java.util.Collections.synchronizedSet(mutableSetOf<String>())
    }

    val hudFocusRequester = remember { FocusRequester() }
    val errorFocusRequester = remember { FocusRequester() }
    val playerContainerFocus = remember { FocusRequester() }

    // Keep screen awake + landscape cinema fullscreen + system bars hidden
    DisposableEffect(context, view) {
        val activity = context.findActivity()
        val window = activity?.window
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            if (previousOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                activity?.requestedOrientation = previousOrientation
            }
        }
    }

    val okHttpClient = remember {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    val exoPlayer = remember(context) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)

        ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build().apply {
                playWhenReady = true
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    playerError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val nextIdx = currentServersState.indices.firstOrNull { !triedServerIndices.contains(it) }
                if (nextIdx != null) {
                    onSwitchServer(nextIdx)
                } else {
                    playerError = "Aliran server tidak dapat diputar (${error.errorCodeName}). Pilih server LK21 lain."
                    hudVisible = true
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, resolvedStream) {
        while (true) {
            if (resolvedStream != null) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0L) durationMs = d
            }
            delay(500L)
        }
    }

    LaunchedEffect(resolvedStream) {
        val stream = resolvedStream ?: return@LaunchedEffect
        isolatedBlobVideoActive = false
        isResolving = false
        playerError = null
        isBuffering = true

        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(stream.headers["User-Agent"] ?: userAgent)
            .setDefaultRequestProperties(stream.headers)

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)

        val subtitleConfigs = stream.subtitles.mapIndexed { idx, sub ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(sub.mimeType)
                .setLanguage("id")
                .setLabel(sub.label.ifBlank { "Subtitle ${idx + 1}" })
                .setSelectionFlags(if (idx == 0) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(stream.url))
        if (!stream.mimeType.isNullOrBlank()) {
            mediaItemBuilder.setMimeType(stream.mimeType)
        }
        if (subtitleConfigs.isNotEmpty()) {
            mediaItemBuilder.setSubtitleConfigurations(subtitleConfigs)
        }

        val mediaSource = mediaSourceFactory.createMediaSource(mediaItemBuilder.build())
        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(subtitlesEnabled) {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
            .build()
    }

    LaunchedEffect(skipBannerMessage) {
        if (skipBannerMessage != null) {
            delay(2_500L)
            skipBannerMessage = null
        }
    }

    LaunchedEffect(isolatedBlobVideoActive, streamUrl, retryCounter) {
        while (isolatedBlobVideoActive) {
            delay(2_000L)
            val wv = snifferHolder.instance ?: continue
            runCatching {
                wv.evaluateJavascript(Lk21Scripts.inspectVideoAdStateJs) { raw ->
                    val cleaned = raw?.trim().orEmpty()
                    val hasAdNow = cleaned.contains("\"hasAd\":true")
                    if (hasAdNow && !webViewAdDetected) {
                        webViewAdDetected = true
                        skipAdDismissed = false
                    } else if (!hasAdNow && webViewAdDetected) {
                        webViewAdDetected = false
                    }
                }
            }
        }
    }

    val isPlaybackActive = (resolvedStream != null || isolatedBlobVideoActive) && !isResolving && playerError == null
    val isShortPreRollClip = resolvedStream != null && durationMs in 3_000L..90_000L
    val isOpeningWindow = (resolvedStream != null && currentPosMs < 90_000L) || isolatedBlobVideoActive
    val showFloatingSkipAd = isPlaybackActive && !hudVisible && !skipAdDismissed &&
        (webViewAdDetected || isShortPreRollClip || isOpeningWindow)

    fun performSkipAd() {
        skipAdDismissed = true
        if (isolatedBlobVideoActive) {
            runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.skipVideoAdJs, null) }
            webViewAdDetected = false
            skipBannerMessage = "Iklan video dilewati"
        } else if (resolvedStream != null) {
            val activeUrl = resolvedStream?.url
            if (isShortPreRollClip && activeUrl != null) {
                blockedAdStreamUrls.add(activeUrl)
                val nextIdx = currentServersState.indices.firstOrNull { !triedServerIndices.contains(it) }
                if (nextIdx != null) {
                    skipBannerMessage = "Melewati video iklan, membuka server utama…"
                    onSwitchServer(nextIdx)
                } else {
                    resolvedStream = null
                    snifferHolder.lastRequestKey = ""
                    retryCounter++
                    skipBannerMessage = "Melewati video iklan…"
                }
            } else {
                val maxDur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                exoPlayer.seekTo((exoPlayer.currentPosition + 20_000L).coerceAtMost(maxDur))
                skipBannerMessage = "Iklan dilewati (+20 detik)"
            }
        }
    }

    fun handleExtractedJson(wv: WebView, raw: String?) {
        if (resolvedStream != null) return
        val extracted = Lk21StreamExtractor.parseExtractedJson(raw)

        if (extracted.hasBlobVideo) {
            hasSeenBlobVideo = true
        }

        extracted.subtitles.forEach { sub ->
            if (discoveredSubs.none { it.url == sub.url }) {
                discoveredSubs.add(sub)
            }
        }

        if (extracted.servers.isNotEmpty()) {
            onServersDiscovered(extracted.servers)
        }

        val firstStream = extracted.streams.firstOrNull { !blockedAdStreamUrls.contains(it) }
        if (firstStream != null) {
            val ref = snifferHolder.activePageUrl.ifBlank { wv.url ?: streamUrl }
            resolvedStream = Lk21StreamExtractor.buildResolvedStream(
                streamUrl = firstStream,
                refererUrl = ref,
                userAgent = userAgent,
                subtitles = discoveredSubs.toList()
            )
            runCatching { wv.stopLoading() }
            return
        }

        val candidateNext = extracted.iframes.firstOrNull { !followedIframes.contains(it) }
            ?: extracted.servers.map { it.url }
                .firstOrNull { url ->
                    url != streamUrl &&
                        url != detailPageUrl &&
                        !followedIframes.contains(url)
                }

        if (candidateNext != null && followedIframes.size < 3) {
            followedIframes.add(candidateNext)
            resolveStatus = "Membuka sumber pemutar LK21…"
            val ref = snifferHolder.activePageUrl.ifBlank { wv.url ?: detailPageUrl }
            snifferHolder.activePageUrl = candidateNext
            runCatching { wv.loadUrl(candidateNext, mapOf("Referer" to ref)) }
        }
    }

    // Fast OkHttp pre-extraction + accelerated WebView extraction from LK21 servers
    LaunchedEffect(streamUrl, retryCounter, snifferWebView) {
        triedServerIndices.add(selectedServerIndex)

        if (Lk21StreamExtractor.isDirectMediaUrl(streamUrl)) {
            resolvedStream = Lk21StreamExtractor.buildResolvedStream(
                streamUrl = streamUrl,
                refererUrl = detailPageUrl,
                userAgent = userAgent,
                subtitles = discoveredSubs.toList()
            )
            isResolving = false
            return@LaunchedEffect
        }

        isResolving = true
        playerError = null
        val activeSrvName = servers.getOrNull(selectedServerIndex)?.name ?: "Server LK21"
        resolveStatus = "Mengekstrak aliran video dari $activeSrvName…"

        // 1) Fast parallel-friendly OkHttp pre-flight before waiting for full WebView DOM/JS
        val initialRef = if (streamUrl == detailPageUrl) baseUrl else detailPageUrl
        val fastResult = Lk21StreamExtractor.fastExtractViaOkHttp(
            client = okHttpClient,
            startUrl = streamUrl,
            refererUrl = initialRef,
            userAgent = userAgent,
            blockedUrls = blockedAdStreamUrls
        )
        fastResult.subtitles.forEach { sub ->
            if (discoveredSubs.none { it.url == sub.url }) discoveredSubs.add(sub)
        }
        if (fastResult.discoveredServers.isNotEmpty()) {
            onServersDiscovered(fastResult.discoveredServers)
        }
        if (fastResult.resolvedStream != null) {
            resolvedStream = fastResult.resolvedStream
            isResolving = false
            return@LaunchedEffect
        }

        val wv = snifferWebView ?: return@LaunchedEffect
        val targetLoadUrl = fastResult.nextEmbedUrl ?: streamUrl
        val targetRef = fastResult.finalRefererUrl ?: initialRef
        val reqKey = "$streamUrl#$retryCounter"
        if (snifferHolder.lastRequestKey != reqKey) {
            snifferHolder.lastRequestKey = reqKey
            snifferHolder.activePageUrl = targetLoadUrl
            if (targetLoadUrl != streamUrl) {
                followedIframes.add(targetLoadUrl)
            }
            runCatching {
                exoPlayer.stop()
                wv.stopLoading()
                wv.loadUrl(targetLoadUrl, mapOf("Referer" to targetRef))
            }
        }

        var blobSeenTicks = 0
        for (step in 1..16) {
            if (resolvedStream != null || isolatedBlobVideoActive || playerError != null) break
            delay(350L)
            if (resolvedStream != null || isolatedBlobVideoActive || playerError != null) break

            // Simulate an earlier isTrusted center tap for embed players that hold back streams until tapped
            if (step == 2 || step == 6) {
                if (wv.width > 20 && wv.height > 20) {
                    runCatching {
                        dispatchTouchClickToWebView(wv, wv.width / 2f, wv.height / 2f)
                    }
                }
            }

            wv.evaluateJavascript(Lk21Scripts.extractDirectStreamJs) { raw ->
                handleExtractedJson(wv, raw)
            }

            if (hasSeenBlobVideo && resolvedStream == null) {
                blobSeenTicks++
                if (blobSeenTicks >= 3) {
                    isolatedBlobVideoActive = true
                    isResolving = false
                    runCatching { wv.evaluateJavascript(Lk21Scripts.enterFullscreenPlayerJs, null) }
                    break
                }
            }
        }

        if (resolvedStream == null && !isolatedBlobVideoActive && playerError == null) {
            if (hasSeenBlobVideo) {
                isolatedBlobVideoActive = true
                isResolving = false
                runCatching { wv.evaluateJavascript(Lk21Scripts.enterFullscreenPlayerJs, null) }
            } else {
                val latestServers = currentServersState
                val nextUntriedIdx = latestServers.indices.firstOrNull { !triedServerIndices.contains(it) }
                if (nextUntriedIdx != null) {
                    resolveStatus = "Beralih ke ${latestServers[nextUntriedIdx].name}…"
                    onSwitchServer(nextUntriedIdx)
                } else {
                    isResolving = false
                    playerError = "Aliran video dari server ini belum tersedia. Pilih server LK21 lainnya atau muat ulang."
                    hudVisible = true
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                snifferHolder.instance?.apply {
                    stopLoading()
                    webChromeClient = null
                    webViewClient = WebViewClient()
                    (parent as? ViewGroup)?.removeView(this)
                    destroy()
                }
            }
            snifferHolder.instance = null
        }
    }

    BackHandler {
        when {
            customFullscreenView != null -> {
                runCatching { customFullscreenCallback?.onCustomViewHidden() }
                customFullscreenView = null
                customFullscreenCallback = null
            }
            hudVisible && (resolvedStream != null || isolatedBlobVideoActive) && playerError == null -> {
                hudVisible = false
            }
            else -> onBack()
        }
    }

    LaunchedEffect(hudVisible, playerError, isResolving) {
        when {
            playerError != null -> runCatching { errorFocusRequester.requestFocus() }
            hudVisible -> runCatching { hudFocusRequester.requestFocus() }
            else -> runCatching { playerContainerFocus.requestFocus() }
        }
    }

    LaunchedEffect(hudVisible, hudInteractionTick, isPlaying, playerError, isResolving) {
        if (hudVisible && isPlaying && playerError == null && !isResolving) {
            delay(4_500L)
            hudVisible = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black)
            .focusRequester(playerContainerFocus)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                when (ev.key) {
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        if (isolatedBlobVideoActive) {
                            runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.togglePlayPauseVideoJs, null) }
                        } else {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        }
                        hudVisible = true
                        hudInteractionTick++
                        true
                    }
                    Key.MediaFastForward -> {
                        if (isolatedBlobVideoActive) {
                            runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.seekRelativeJs(10), null) }
                        } else {
                            val maxDur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur))
                        }
                        hudVisible = true
                        hudInteractionTick++
                        true
                    }
                    Key.MediaRewind -> {
                        if (isolatedBlobVideoActive) {
                            runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.seekRelativeJs(-10), null) }
                        } else {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                        }
                        hudVisible = true
                        hudInteractionTick++
                        true
                    }
                    Key.Menu -> {
                        hudVisible = !hudVisible
                        hudInteractionTick++
                        true
                    }
                    else -> {
                        if (!hudVisible && (resolvedStream != null || isolatedBlobVideoActive) && playerError == null) {
                            when {
                                ev.key == Key.DirectionLeft -> {
                                    if (isolatedBlobVideoActive) {
                                        runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.seekRelativeJs(-10), null) }
                                    } else {
                                        exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                    }
                                    hudVisible = true
                                    hudInteractionTick++
                                    true
                                }
                                ev.key == Key.DirectionRight -> {
                                    if (isolatedBlobVideoActive) {
                                        runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.seekRelativeJs(10), null) }
                                    } else {
                                        val maxDur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                        exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur))
                                    }
                                    hudVisible = true
                                    hudInteractionTick++
                                    true
                                }
                                ev.key == Key.DirectionUp || ev.key == Key.DirectionDown -> {
                                    hudVisible = true
                                    hudInteractionTick++
                                    true
                                }
                                isRemoteConfirmKey(ev.key) -> {
                                    if (showFloatingSkipAd) {
                                        performSkipAd()
                                    } else {
                                        hudVisible = true
                                        hudInteractionTick++
                                    }
                                    true
                                }
                                else -> false
                            }
                        } else {
                            if (hudVisible) hudInteractionTick++
                            false
                        }
                    }
                }
            }
    ) {
        // Full-viewport sniffer WebView (only kept mounted while extracting or playing encrypted blob/MSE; released as soon as native ExoPlayer starts)
        if (resolvedStream == null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    runCatching {
                        WebView(ctx).apply {
                            setBackgroundColor(Color.BLACK)
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            loadsImagesAutomatically = true
                            blockNetworkImage = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            userAgentString = userAgent
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            setSupportMultipleWindows(false)
                        }
                        val wv = this
                        runCatching {
                            CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(wv, true)
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                if (!url.isNullOrBlank() && url.startsWith("http")) {
                                    snifferHolder.activePageUrl = url
                                }
                                runCatching { view?.evaluateJavascript(Lk21Scripts.streamHookJs, null) }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString()
                                if (adBlockEnabled && Lk21AdBlocker.isAdRequest(target)) {
                                    return true
                                }
                                return false
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val reqUrl = request?.url?.toString()
                                val lower = reqUrl?.lowercase().orEmpty()
                                val isFontAsset = lower.contains(".woff") || lower.contains(".ttf") ||
                                    lower.contains(".otf") || lower.contains(".eot")
                                if (isFontAsset || (adBlockEnabled && Lk21AdBlocker.isAdRequest(reqUrl))) {
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                }
                                if (reqUrl != null && Lk21StreamExtractor.isSubtitleUrl(reqUrl)) {
                                    view?.post {
                                        if (discoveredSubs.none { it.url == reqUrl }) {
                                            discoveredSubs.add(
                                                SubtitleTrack(
                                                    url = reqUrl,
                                                    label = "Subtitle",
                                                    mimeType = Lk21StreamExtractor.inferSubtitleMimeType(reqUrl)
                                                )
                                            )
                                        }
                                    }
                                } else if (reqUrl != null &&
                                    !blockedAdStreamUrls.contains(reqUrl) &&
                                    Lk21StreamExtractor.isDirectMediaUrl(reqUrl) &&
                                    resolvedStream == null
                                ) {
                                    val ref = request.requestHeaders?.get("Referer")
                                        ?.takeIf { it.startsWith("http") }
                                        ?: snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }
                                    view?.post {
                                        if (resolvedStream == null) {
                                            resolvedStream = Lk21StreamExtractor.buildResolvedStream(
                                                streamUrl = reqUrl,
                                                refererUrl = ref,
                                                userAgent = userAgent,
                                                subtitles = discoveredSubs.toList()
                                            )
                                            runCatching { view.stopLoading() }
                                        }
                                    }
                                } else if (reqUrl != null &&
                                    !blockedAdStreamUrls.contains(reqUrl) &&
                                    resolvedStream == null &&
                                    probedUrls.size < 18 &&
                                    Lk21StreamExtractor.shouldProbeContentType(
                                        reqUrl,
                                        runCatching { Uri.parse(snifferHolder.activePageUrl).host }.getOrNull()
                                    ) &&
                                    probedUrls.add(reqUrl)
                                ) {
                                    val ref = request.requestHeaders?.get("Referer")
                                        ?.takeIf { it.startsWith("http") }
                                        ?: snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }
                                    val probeHeaders = Lk21StreamExtractor.buildHeadersForStream(reqUrl, ref, userAgent)
                                    coroutineScope.launch {
                                        val probed = Lk21StreamExtractor.probeMediaContentType(okHttpClient, reqUrl, probeHeaders)
                                        if (probed != null && resolvedStream == null) {
                                            resolvedStream = Lk21StreamExtractor.buildResolvedStream(
                                                streamUrl = reqUrl,
                                                refererUrl = ref,
                                                userAgent = userAgent,
                                                subtitles = discoveredSubs.toList(),
                                                forcedMimeAndLabel = probed
                                            )
                                            runCatching { view?.stopLoading() }
                                        }
                                    }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onLoadResource(view: WebView?, url: String?) {
                                super.onLoadResource(view, url)
                                if (url != null &&
                                    !blockedAdStreamUrls.contains(url) &&
                                    Lk21StreamExtractor.isDirectMediaUrl(url) &&
                                    resolvedStream == null
                                ) {
                                    val ref = snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }
                                    view?.post {
                                        if (resolvedStream == null) {
                                            resolvedStream = Lk21StreamExtractor.buildResolvedStream(
                                                streamUrl = url,
                                                refererUrl = ref,
                                                userAgent = userAgent,
                                                subtitles = discoveredSubs.toList()
                                            )
                                            runCatching { view.stopLoading() }
                                        }
                                    }
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!url.isNullOrBlank() && url.startsWith("http")) {
                                    snifferHolder.activePageUrl = url
                                }
                                runCatching { view?.evaluateJavascript(Lk21Scripts.streamHookJs, null) }
                                if (resolvedStream == null && !isolatedBlobVideoActive && view != null) {
                                    runCatching {
                                        view.evaluateJavascript(Lk21Scripts.extractDirectStreamJs) { raw ->
                                            handleExtractedJson(view, raw)
                                        }
                                    }
                                }
                                if (isolatedBlobVideoActive) {
                                    runCatching { view?.evaluateJavascript(Lk21Scripts.enterFullscreenPlayerJs, null) }
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true &&
                                    request.url?.toString() == currentStreamUrlState &&
                                    resolvedStream == null &&
                                    !isolatedBlobVideoActive
                                ) {
                                    val latestServers = currentServersState
                                    val nextIdx = latestServers.indices.firstOrNull { !triedServerIndices.contains(it) }
                                    if (nextIdx != null) {
                                        onSwitchServer(nextIdx)
                                    } else {
                                        isResolving = false
                                        playerError = "Gagal menghubungi server LK21 (${error?.description ?: "jaringan"})."
                                    }
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?
                            ) {
                                handler?.cancel()
                                val errHost = runCatching { Uri.parse(error?.url).host?.lowercase() }.getOrNull()
                                val activeHost = runCatching {
                                    Uri.parse(snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }).host?.lowercase()
                                }.getOrNull()
                                val isActiveFrame = errHost.isNullOrBlank() || activeHost.isNullOrBlank() ||
                                    errHost == activeHost || errHost.endsWith(".$activeHost")
                                if (isActiveFrame && resolvedStream == null && !isolatedBlobVideoActive) {
                                    view?.post {
                                        val latestServers = currentServersState
                                        val nextIdx = latestServers.indices.firstOrNull { !triedServerIndices.contains(it) }
                                        if (nextIdx != null) {
                                            resolveStatus = "Sertifikat server tidak valid, mencoba ${latestServers[nextIdx].name}…"
                                            onSwitchServer(nextIdx)
                                        } else {
                                            isResolving = false
                                            playerError = "Sertifikat SSL server tidak valid. Pilih server LK21 lainnya atau periksa waktu perangkat."
                                            hudVisible = true
                                        }
                                    }
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                runCatching {
                                    (view?.parent as? ViewGroup)?.removeView(view)
                                    view?.destroy()
                                }
                                snifferHolder.instance = null
                                snifferWebView = null
                                return true
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                customFullscreenView = view
                                customFullscreenCallback = callback
                            }

                            override fun onHideCustomView() {
                                customFullscreenView = null
                                customFullscreenCallback = null
                            }
                        }
                        snifferHolder.instance = this
                        snifferWebView = this
                    }
                    }.getOrElse {
                        View(ctx)
                    }
                },
                onRelease = { view ->
                    runCatching {
                        (view as? WebView)?.apply {
                            stopLoading()
                            webChromeClient = null
                            webViewClient = WebViewClient()
                            (parent as? ViewGroup)?.removeView(this)
                            destroy()
                        }
                    }
                    if (snifferHolder.instance === view) {
                        snifferHolder.instance = null
                        snifferWebView = null
                    }
                }
            )
        }

        if (customFullscreenView != null && isolatedBlobVideoActive) {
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

        // Opaque black curtain during extraction so WebView frames never flash while alpha=0f
        if (resolvedStream == null && !isolatedBlobVideoActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black)
            )
        }

        // Native Media3 Fullscreen PlayerView (TextureView surface avoids HWC/rendernode failures inside Compose)
        if (resolvedStream != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("native_media3_player"),
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_tv_player, null, false) as PlayerView).apply {
                        setBackgroundColor(Color.BLACK)
                        useController = false
                        keepScreenOn = true
                        resizeMode = resizeOption.mode
                        player = exoPlayer
                    }
                },
                update = { pv ->
                    pv.resizeMode = resizeOption.mode
                    if (pv.player !== exoPlayer) {
                        pv.player = exoPlayer
                    }
                }
            )
        }

        // Native Cinema Extracting / Buffering Overlay
        if (isResolving || (isBuffering && resolvedStream != null && playerError == null)) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(22.dp),
                color = CinemaSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, CinemaCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CinemaCrimson,
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp
                        )
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isResolving) resolveStatus else "Memuat buffer video (${resolvedStream?.formatLabel ?: "HD"})…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                    if (isResolving) {
                        LinearProgressIndicator(
                            color = CinemaCrimson,
                            trackColor = CinemaSurfaceElevated,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (servers.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(
                                    items = servers,
                                    key = { idx, srv -> "load_${idx}_${srv.url}" }
                                ) { idx, srv ->
                                    TvActionButton(
                                        label = srv.name,
                                        isPrimary = idx == selectedServerIndex,
                                        onClick = { onSwitchServer(idx) },
                                        testTag = "player_loading_server_$idx"
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvActionButton(
                                label = stringResource(R.string.action_back),
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                onClick = onBack,
                                testTag = "player_loading_back"
                            )
                            if (servers.size > 1) {
                                val nextIdx = (selectedServerIndex + 1) % servers.size
                                TvActionButton(
                                    label = "Coba ${servers[nextIdx].name}",
                                    icon = Icons.Filled.SkipNext,
                                    onClick = { onSwitchServer(nextIdx) },
                                    testTag = "player_loading_next_server"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Native TV Error Card with LK21 Server Choices
        if (playerError != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
                    .widthIn(max = 700.dp),
                shape = RoundedCornerShape(22.dp),
                color = CinemaSurfaceElevated,
                border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(26.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Pemutar Video Native",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = playerError.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    if (servers.size > 1) {
                        Text(
                            text = "Server LK21 Tersedia:",
                            style = MaterialTheme.typography.labelLarge,
                            color = CinemaGold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(
                                items = servers,
                                key = { idx, srv -> "err_${idx}_${srv.url}" }
                            ) { idx, srv ->
                                TvActionButton(
                                    label = srv.name,
                                    isPrimary = idx == selectedServerIndex,
                                    onClick = {
                                        playerError = null
                                        resolvedStream = null
                                        onSwitchServer(idx)
                                    },
                                    testTag = "player_error_srv_$idx"
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (servers.size > 1) {
                            val nextIdx = (selectedServerIndex + 1) % servers.size
                            TvActionButton(
                                label = "Putar ${servers[nextIdx].name}",
                                icon = Icons.Filled.SkipNext,
                                isPrimary = true,
                                onClick = {
                                    playerError = null
                                    resolvedStream = null
                                    onSwitchServer(nextIdx)
                                },
                                modifier = Modifier.focusRequester(errorFocusRequester),
                                testTag = "player_error_next_server"
                            )
                        }
                        TvActionButton(
                            label = "Muat Ulang",
                            icon = Icons.Filled.Refresh,
                            isPrimary = servers.size <= 1,
                            onClick = {
                                playerError = null
                                resolvedStream = null
                                snifferHolder.lastRequestKey = ""
                                retryCounter++
                            },
                            modifier = if (servers.size <= 1) Modifier.focusRequester(errorFocusRequester) else Modifier,
                            testTag = "player_error_retry"
                        )
                        TvActionButton(
                            label = stringResource(R.string.action_back),
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onBack,
                            testTag = "player_error_back"
                        )
                    }
                }
            }
        }

        // Floating "Skip Iklan" Overlay Pill on Video (D-pad OK or click/tap)
        AnimatedVisibility(
            visible = showFloatingSkipAd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 36.dp, bottom = 36.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CinemaObsidian.copy(alpha = 0.88f),
                border = BorderStroke(1.5.dp, CinemaGold.copy(alpha = 0.85f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvActionButton(
                        label = if (isShortPreRollClip || webViewAdDetected) "Skip Iklan • OK" else "Skip Iklan (+20d)",
                        icon = Icons.Filled.SkipNext,
                        isPrimary = true,
                        onClick = { performSkipAd() },
                        testTag = "player_skip_ad_floating"
                    )
                    TvActionButton(
                        label = "Tutup",
                        onClick = { skipAdDismissed = true },
                        testTag = "player_skip_ad_dismiss"
                    )
                }
            }
        }

        // Confirmation Banner after skipping ad
        AnimatedVisibility(
            visible = skipBannerMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 24.dp, end = 28.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CinemaSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, CinemaEmerald.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = null,
                        tint = CinemaEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = skipBannerMessage.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }
        }

        // Translucent Android TV Cinema HUD
        AnimatedVisibility(
            visible = hudVisible && playerError == null && !isResolving,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                CinemaObsidian.copy(alpha = 0.84f),
                                androidx.compose.ui.graphics.Color.Transparent,
                                CinemaObsidian.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .padding(horizontal = 28.dp, vertical = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvActionButton(
                        label = stringResource(R.string.action_back),
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onBack,
                        testTag = "player_back_button"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CinemaEmerald.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, CinemaEmerald.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = if (isolatedBlobVideoActive) "SERVER LK21 • FULLSCREEN" else "MEDIA3 • ${resolvedStream?.formatLabel ?: "HD"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CinemaEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            if (!isolatedBlobVideoActive) {
                                Text(
                                    text = resizeOption.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                    if (!isolatedBlobVideoActive) {
                        TvActionButton(
                            label = resizeOption.label,
                            icon = Icons.Filled.AspectRatio,
                            onClick = {
                                hudInteractionTick++
                                val entries = TvResizeOption.entries
                                resizeOption = entries[(resizeOption.ordinal + 1) % entries.size]
                            },
                            testTag = "player_aspect_ratio"
                        )
                        TvActionButton(
                            label = "${playbackSpeed}x",
                            icon = Icons.Filled.Speed,
                            onClick = {
                                hudInteractionTick++
                                val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
                                val next = speeds[(speeds.indexOf(playbackSpeed) + 1) % speeds.size]
                                playbackSpeed = next
                            },
                            testTag = "player_speed"
                        )
                        TvActionButton(
                            label = if (subtitlesEnabled) "Sub: ON" else "Sub: OFF",
                            icon = Icons.Filled.ClosedCaption,
                            isPrimary = subtitlesEnabled,
                            onClick = {
                                hudInteractionTick++
                                subtitlesEnabled = !subtitlesEnabled
                            },
                            testTag = "player_subtitle_toggle"
                        )
                    }
                    TvActionButton(
                        label = "Tutup HUD",
                        icon = Icons.Filled.Tune,
                        onClick = { hudVisible = false },
                        testTag = "player_hide_hud"
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    shape = RoundedCornerShape(20.dp),
                    color = CinemaSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, CinemaCardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!isolatedBlobVideoActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = formatDurationMs(currentPosMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                val safeDuration = durationMs.coerceAtLeast(1L)
                                Slider(
                                    value = (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                                    onValueChange = { fraction ->
                                        hudInteractionTick++
                                        if (durationMs > 0L) {
                                            val targetMs = (fraction * durationMs).toLong()
                                            exoPlayer.seekTo(targetMs)
                                            currentPosMs = targetMs
                                        }
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = FocusRingWhite,
                                        activeTrackColor = CinemaCrimson,
                                        inactiveTrackColor = CinemaCardBorder
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (durationMs > 0L) formatDurationMs(durationMs) else "LIVE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary
                                )
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                TvActionButton(
                                    label = if (isolatedBlobVideoActive) "Putar / Jeda" else if (isPlaying) "Jeda" else "Putar",
                                    icon = if (isPlaying && !isolatedBlobVideoActive) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    isPrimary = true,
                                    onClick = {
                                        hudInteractionTick++
                                        if (isolatedBlobVideoActive) {
                                            runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.togglePlayPauseVideoJs, null) }
                                        } else {
                                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                        }
                                    },
                                    modifier = Modifier.focusRequester(hudFocusRequester),
                                    testTag = "player_play_pause"
                                )
                            }
                            if (!isolatedBlobVideoActive) {
                                item {
                                    TvActionButton(
                                        label = "-30d",
                                        icon = Icons.Filled.FastRewind,
                                        onClick = {
                                            hudInteractionTick++
                                            exoPlayer.seekTo((exoPlayer.currentPosition - 30_000L).coerceAtLeast(0L))
                                        },
                                        testTag = "player_rewind_30"
                                    )
                                }
                            }
                            item {
                                TvActionButton(
                                    label = "-10d",
                                    icon = Icons.Filled.Replay10,
                                    onClick = {
                                        hudInteractionTick++
                                        if (isolatedBlobVideoActive) {
                                            runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.seekRelativeJs(-10), null) }
                                        } else {
                                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                        }
                                    },
                                    testTag = "player_rewind"
                                )
                            }
                            item {
                                TvActionButton(
                                    label = "+10d",
                                    icon = Icons.Filled.Forward10,
                                    onClick = {
                                        hudInteractionTick++
                                        if (isolatedBlobVideoActive) {
                                            runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.seekRelativeJs(10), null) }
                                        } else {
                                            exoPlayer.seekTo(
                                                (exoPlayer.currentPosition + 10_000L).coerceAtMost(
                                                    exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                                )
                                            )
                                        }
                                    },
                                    testTag = "player_forward"
                                )
                            }
                            if (!isolatedBlobVideoActive) {
                                item {
                                    TvActionButton(
                                        label = "+30d",
                                        icon = Icons.Filled.FastForward,
                                        onClick = {
                                            hudInteractionTick++
                                            exoPlayer.seekTo(
                                                (exoPlayer.currentPosition + 30_000L).coerceAtMost(
                                                    exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                                )
                                            )
                                        },
                                        testTag = "player_forward_30"
                                    )
                                }
                            }
                            item {
                                TvActionButton(
                                    label = "Skip Iklan",
                                    icon = Icons.Filled.SkipNext,
                                    onClick = {
                                        hudInteractionTick++
                                        performSkipAd()
                                    },
                                    testTag = "player_skip_ad_hud"
                                )
                            }
                            item {
                                TvActionButton(
                                    label = "Muat Ulang",
                                    icon = Icons.Filled.Refresh,
                                    onClick = {
                                        hudInteractionTick++
                                        resolvedStream = null
                                        isolatedBlobVideoActive = false
                                        snifferHolder.lastRequestKey = ""
                                        retryCounter++
                                    },
                                    testTag = "player_reload"
                                )
                            }
                        }

                        if (servers.size > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Server LK21:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    itemsIndexed(
                                        items = servers,
                                        key = { idx, srv -> "${idx}_${srv.url}" }
                                    ) { idx, srv ->
                                        TvActionButton(
                                            label = srv.name,
                                            isPrimary = idx == selectedServerIndex,
                                            onClick = {
                                                hudInteractionTick++
                                                onSwitchServer(idx)
                                            },
                                            testTag = "player_server_$idx"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
