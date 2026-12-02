package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import kotlinx.coroutines.withTimeoutOrNull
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

private fun normalizeUrlKey(url: String?): String {
    if (url.isNullOrBlank()) return ""
    return url.trim()
        .removePrefix("https://")
        .removePrefix("http://")
        .removePrefix("www.")
        .trimEnd('/')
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
    onSwitchServer: (Int) -> Unit,
    onServersDiscovered: (List<StreamServer>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val userAgent = remember(context) { Lk21WebScraperEngine.buildCompatibleUserAgent(context) }
    val baseHost = remember(baseUrl) {
        runCatching { Uri.parse(baseUrl).host?.lowercase() }.getOrNull().orEmpty()
    }

    var hudVisible by remember { mutableStateOf(false) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var retryCounter by remember { mutableIntStateOf(0) }

    val currentStreamUrlState by rememberUpdatedState(streamUrl)
    val currentDetailUrlState by rememberUpdatedState(detailPageUrl)
    val currentServersState by rememberUpdatedState(servers)

    var snifferWebView by remember { mutableStateOf<WebView?>(null) }
    val snifferHolder = remember { SnifferWebViewHolder() }
    val triedServerIndices = remember { mutableSetOf<Int>() }

    val initialIsDirect = remember(streamUrl) { Lk21StreamExtractor.isDirectMediaUrl(streamUrl) }
    var isPageLoading by remember(streamUrl, retryCounter) { mutableStateOf(!initialIsDirect) }
    var isVerifyingCloudflare by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var lastCloudflareTapMs by remember(streamUrl, retryCounter) { mutableLongStateOf(0L) }
    var pageFinishedOnce by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var hasAutoPlayed by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var hasVideoOrIframeInPage by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var fellBackFromMedia3 by remember(streamUrl, retryCounter) { mutableStateOf(false) }
    var resolvedStream by remember(streamUrl, retryCounter) {
        mutableStateOf<ResolvedVideoStream?>(null)
    }
    var isolatedBlobVideoActive by remember(streamUrl, retryCounter) { mutableStateOf(!initialIsDirect) }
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

    // Keep screen awake + system bars hidden for immersive playback in any device orientation
    DisposableEffect(context, view) {
        val activity = context.findActivity()
        val window = activity?.window

        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
                val failedStreamUrl = resolvedStream?.url
                if (!failedStreamUrl.isNullOrBlank()) {
                    blockedAdStreamUrls.add(failedStreamUrl)
                }
                if (failedStreamUrl != null && failedStreamUrl != currentStreamUrlState && !fellBackFromMedia3) {
                    fellBackFromMedia3 = true
                    resolvedStream = null
                    isolatedBlobVideoActive = true
                    isPageLoading = false
                    return
                }
                val nextIdx = currentServersState.indices.firstOrNull { !triedServerIndices.contains(it) }
                if (nextIdx != null) {
                    onSwitchServer(nextIdx)
                } else {
                    playerError = "Aliran server tidak dapat diputar (${error.errorCodeName}). Pilih server sumber lainnya."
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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    runCatching { snifferHolder.instance?.onPause() }
                    runCatching { exoPlayer.pause() }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (resolvedStream == null) {
                        runCatching { snifferHolder.instance?.onResume() }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
        isPageLoading = false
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

    // Silently skip any detected WebView player ad without cluttering the screen with floating actions
    LaunchedEffect(isolatedBlobVideoActive, streamUrl, retryCounter) {
        while (isolatedBlobVideoActive) {
            delay(2_000L)
            val wv = snifferHolder.instance ?: continue
            runCatching {
                wv.evaluateJavascript(Lk21Scripts.inspectVideoAdStateJs) { raw ->
                    val normalized = raw?.replace("\\\"", "\"")
                    if (normalized?.contains("\"hasAd\":true") == true) {
                        runCatching { wv.evaluateJavascript(Lk21Scripts.skipVideoAdJs, null) }
                    }
                }
            }
        }
    }

    val isPlaybackActive = (resolvedStream != null || isolatedBlobVideoActive) && playerError == null
    val isShortPreRollClip = resolvedStream != null && durationMs in 3_000L..90_000L

    fun performSkipAd() {
        if (isolatedBlobVideoActive) {
            runCatching { snifferHolder.instance?.evaluateJavascript(Lk21Scripts.skipVideoAdJs, null) }
        } else if (resolvedStream != null) {
            val activeUrl = resolvedStream?.url
            if (isShortPreRollClip && activeUrl != null) {
                blockedAdStreamUrls.add(activeUrl)
                val nextIdx = currentServersState.indices.firstOrNull { !triedServerIndices.contains(it) }
                if (nextIdx != null) {
                    onSwitchServer(nextIdx)
                } else {
                    resolvedStream = null
                    snifferHolder.lastRequestKey = ""
                    retryCounter++
                }
            } else {
                val maxDur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                exoPlayer.seekTo((exoPlayer.currentPosition + 20_000L).coerceAtMost(maxDur))
            }
        }
    }

    fun tryPromoteDirectStream(
        candidateUrl: String?,
        referer: String,
        forcedMimeAndLabel: Pair<String?, String>? = null
    ): Boolean {
        if (resolvedStream != null || fellBackFromMedia3 || candidateUrl.isNullOrBlank()) return false
        val cleanUrl = candidateUrl.trim()
        if (blockedAdStreamUrls.contains(cleanUrl)) return false
        if (forcedMimeAndLabel == null && !Lk21StreamExtractor.isDirectMediaUrl(cleanUrl)) return false
        if (Lk21AdBlocker.isSpamOrAdContent(null, cleanUrl)) return false

        runCatching {
            snifferHolder.instance?.apply {
                stopLoading()
                loadUrl("about:blank")
                onPause()
            }
        }
        resolvedStream = Lk21StreamExtractor.buildResolvedStream(
            streamUrl = cleanUrl,
            refererUrl = referer,
            userAgent = userAgent,
            subtitles = discoveredSubs.toList(),
            forcedMimeAndLabel = forcedMimeAndLabel
        )
        isolatedBlobVideoActive = false
        isPageLoading = false
        hasVideoOrIframeInPage = true
        return true
    }

    fun collectServersAndTriggerAutoPlay(wv: WebView) {
        if (resolvedStream != null) return
        val expectedKey = snifferHolder.lastRequestKey
        runCatching {
            wv.evaluateJavascript(Lk21Scripts.checkCloudflareJs) { cfRaw ->
                if (snifferHolder.lastRequestKey != expectedKey) return@evaluateJavascript
                val cleanCf = runCatching {
                    val trimmed = cfRaw?.trim().orEmpty()
                    if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
                        org.json.JSONObject("{\"v\":$trimmed}").getString("v")
                    } else trimmed
                }.getOrNull()
                val cfObj = cleanCf?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
                if (cfObj?.optBoolean("isCloudflare", false) == true) {
                    isVerifyingCloudflare = true
                    isPageLoading = true
                    lastCloudflareTapMs = Lk21WebScraperEngine.tryAutoVerifyCloudflareStep(
                        wv = wv,
                        cfCheck = cfObj,
                        lastTapElapsedMs = lastCloudflareTapMs
                    )
                    return@evaluateJavascript
                }
                if (isVerifyingCloudflare) {
                    isVerifyingCloudflare = false
                    runCatching { CookieManager.getInstance().flush() }
                }

                runCatching {
                    wv.evaluateJavascript(Lk21Scripts.autoPlaySourceVideoJs) { raw ->
                        if (snifferHolder.lastRequestKey != expectedKey) return@evaluateJavascript
                        val (playingNow, hasVid) = Lk21StreamExtractor.parseAutoPlayState(raw)
                        if (playingNow) {
                            hasAutoPlayed = true
                            hasVideoOrIframeInPage = true
                            isPageLoading = false
                        } else if (hasVid) {
                            hasVideoOrIframeInPage = true
                            if (pageFinishedOnce) {
                                isPageLoading = false
                            }
                        }
                    }
                }
                runCatching {
                    wv.evaluateJavascript(Lk21Scripts.extractDirectStreamJs) { raw ->
                        if (snifferHolder.lastRequestKey != expectedKey) return@evaluateJavascript
                        val extracted = Lk21StreamExtractor.parseExtractedJson(raw)
                        extracted.subtitles.forEach { sub ->
                            if (discoveredSubs.none { it.url == sub.url }) {
                                discoveredSubs.add(sub)
                            }
                        }
                        if (extracted.servers.isNotEmpty()) {
                            onServersDiscovered(extracted.servers)
                        }
                        if (extracted.hasBlobVideo || extracted.iframes.isNotEmpty()) {
                            hasVideoOrIframeInPage = true
                        }

                        val activePage = snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }
                        val directCandidate = extracted.streams.firstOrNull { !blockedAdStreamUrls.contains(it) }
                        if (directCandidate != null && tryPromoteDirectStream(directCandidate, activePage)) {
                            return@evaluateJavascript
                        }

                        // Advance automatically from the LK21 movie article page straight to its embed player
                        val activeNorm = normalizeUrlKey(activePage)
                        val detailNorm = normalizeUrlKey(detailPageUrl)
                        if (activeNorm == detailNorm && followedIframes.size < 2) {
                            val candidateEmbed = extracted.iframes.firstOrNull { !followedIframes.contains(it) }
                                ?: extracted.servers.map { it.url }.firstOrNull { url ->
                                    val uNorm = normalizeUrlKey(url)
                                    uNorm != detailNorm && url != streamUrl && !followedIframes.contains(url)
                                }
                            if (candidateEmbed != null) {
                                followedIframes.add(candidateEmbed)
                                snifferHolder.activePageUrl = candidateEmbed
                                runCatching { wv.loadUrl(candidateEmbed, mapOf("Referer" to detailPageUrl)) }
                            }
                        }
                    }
                }
            }
        }
    }

    // Direct playback on LK21 source server with silent Media3 upgrade & automatic playback trigger
    LaunchedEffect(streamUrl, retryCounter, snifferWebView) {
        triedServerIndices.add(selectedServerIndex)

        if (Lk21StreamExtractor.isDirectMediaUrl(streamUrl)) {
            resolvedStream = Lk21StreamExtractor.buildResolvedStream(
                streamUrl = streamUrl,
                refererUrl = detailPageUrl,
                userAgent = userAgent,
                subtitles = discoveredSubs.toList()
            )
            isolatedBlobVideoActive = false
            isPageLoading = false
            return@LaunchedEffect
        }

        playerError = null
        isolatedBlobVideoActive = true

        val initialRef = if (streamUrl == detailPageUrl) baseUrl else detailPageUrl
        var targetLoadUrl = streamUrl
        var targetRef = initialRef

        // Automatically discover mirror servers available for this movie (either from detail page or embed wrapper)
        if (streamUrl == detailPageUrl || currentServersState.size <= 1) {
            isPageLoading = true
            val fastResult = withTimeoutOrNull(3_000L) {
                Lk21StreamExtractor.fastExtractViaOkHttp(
                    client = okHttpClient,
                    startUrl = streamUrl,
                    refererUrl = initialRef,
                    userAgent = userAgent,
                    blockedUrls = blockedAdStreamUrls
                )
            }
            if (fastResult != null) {
                fastResult.subtitles.forEach { sub ->
                    if (discoveredSubs.none { it.url == sub.url }) discoveredSubs.add(sub)
                }
                if (fastResult.discoveredServers.isNotEmpty()) {
                    onServersDiscovered(fastResult.discoveredServers)
                }
                if (fastResult.resolvedStream != null) {
                    resolvedStream = fastResult.resolvedStream
                    isolatedBlobVideoActive = false
                    isPageLoading = false
                    return@LaunchedEffect
                }
                if (streamUrl == detailPageUrl) {
                    targetLoadUrl = fastResult.nextEmbedUrl
                        ?: fastResult.discoveredServers.firstOrNull { it.url != detailPageUrl }?.url
                        ?: streamUrl
                    targetRef = fastResult.finalRefererUrl ?: initialRef
                }
            }
        }

        val wv = snifferWebView ?: return@LaunchedEffect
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

        var dispatchedCenterTap = false
        var step = 1
        var maxSteps = 14
        while (step <= maxSteps) {
            if (resolvedStream != null || hasAutoPlayed || playerError != null) break
            delay(500L)
            if (resolvedStream != null || hasAutoPlayed || playerError != null) break

            if (isVerifyingCloudflare && maxSteps < 28) {
                maxSteps = 28
            }
            if (pageFinishedOnce || step >= 3) {
                collectServersAndTriggerAutoPlay(wv)
                if (pageFinishedOnce && step >= 4 && !isVerifyingCloudflare) {
                    isPageLoading = false
                }
                if (!dispatchedCenterTap && !hasAutoPlayed && !isVerifyingCloudflare &&
                    ((pageFinishedOnce && step >= 4) || step >= 7)
                ) {
                    if (wv.width > 20 && wv.height > 20) {
                        dispatchedCenterTap = true
                        runCatching {
                            dispatchTouchClickToWebView(wv, wv.width / 2f, wv.height / 2f)
                        }
                    }
                }
            }
            step++
        }
        isPageLoading = false
        isVerifyingCloudflare = false

        if (resolvedStream == null && !hasAutoPlayed && !hasVideoOrIframeInPage && playerError == null) {
            val nextIdx = currentServersState.indices.firstOrNull { !triedServerIndices.contains(it) }
            if (nextIdx != null) {
                onSwitchServer(nextIdx)
            } else {
                playerError = "Pemutar video tidak merespons dari server ini. Muat ulang atau pilih server sumber lainnya."
                hudVisible = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                snifferHolder.instance?.apply {
                    stopLoading()
                    loadUrl("about:blank")
                    onPause()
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

    LaunchedEffect(hudVisible, playerError, isPageLoading) {
        when {
            playerError != null -> runCatching { errorFocusRequester.requestFocus() }
            hudVisible -> runCatching { hudFocusRequester.requestFocus() }
            else -> runCatching { playerContainerFocus.requestFocus() }
        }
    }

    LaunchedEffect(hudVisible, hudInteractionTick, isPlaying, playerError, isPageLoading) {
        if (hudVisible && isPlaying && playerError == null && (!isPageLoading || isolatedBlobVideoActive)) {
            delay(4_500L)
            hudVisible = false
        }
    }

    @kotlin.OptIn(ExperimentalLayoutApi::class)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black)
            .focusRequester(playerContainerFocus)
            .focusable()
            .pointerInput(isPlaybackActive, hudVisible, isolatedBlobVideoActive) {
                detectTapGestures(
                    onTap = {
                        if (isPlaybackActive && !isolatedBlobVideoActive) {
                            hudVisible = !hudVisible
                            if (hudVisible) hudInteractionTick++
                        }
                    }
                )
            }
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
                                    hudVisible = true
                                    hudInteractionTick++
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
        val isCompact = maxWidth < 640.dp
        val isShortHeight = maxHeight < 480.dp
        // Full-viewport LK21 source server player WebView (native ExoPlayer used only when direct media URL is opened)
        if (resolvedStream == null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    runCatching {
                        WebView(ctx).apply {
                            setBackgroundColor(Color.BLACK)
                            setLayerType(View.LAYER_TYPE_NONE, null)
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
                            javaScriptCanOpenWindowsAutomatically = false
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
                                val target = request?.url?.toString() ?: return true
                                if (!target.startsWith("http://") && !target.startsWith("https://")) {
                                    return true
                                }
                                if (Lk21AdBlocker.isSpamOrAdContent(null, target)) {
                                    return true
                                }
                                if (Lk21StreamExtractor.isDirectMediaUrl(target) && !blockedAdStreamUrls.contains(target)) {
                                    val expectedKey = snifferHolder.lastRequestKey
                                    val ref = request.requestHeaders["Referer"]
                                        ?: request.requestHeaders["referer"]
                                        ?: snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }
                                    view?.post {
                                        if (snifferHolder.lastRequestKey == expectedKey) {
                                            tryPromoteDirectStream(target, ref)
                                        }
                                    }
                                    return true
                                }
                                if (adBlockEnabled && request.isForMainFrame) {
                                    val activePage = snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }
                                    if (!Lk21AdBlocker.isAllowedInPlayerNavigation(target, activePage, baseUrl)) {
                                        return true
                                    }
                                }
                                return false
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val reqUrl = request?.url?.toString()
                                val expectedKey = snifferHolder.lastRequestKey
                                if (adBlockEnabled && Lk21AdBlocker.isAdRequest(reqUrl)) {
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                }
                                if (reqUrl != null && Lk21StreamExtractor.isSubtitleUrl(reqUrl)) {
                                    view?.post {
                                        if (snifferHolder.lastRequestKey == expectedKey &&
                                            discoveredSubs.none { it.url == reqUrl }
                                        ) {
                                            discoveredSubs.add(
                                                SubtitleTrack(
                                                    url = reqUrl,
                                                    label = "Subtitle",
                                                    mimeType = Lk21StreamExtractor.inferSubtitleMimeType(reqUrl)
                                                )
                                            )
                                        }
                                    }
                                }
                                if (reqUrl != null && resolvedStream == null && !fellBackFromMedia3 && !blockedAdStreamUrls.contains(reqUrl)) {
                                    val reqReferer = request.requestHeaders?.get("Referer")
                                        ?: request.requestHeaders?.get("referer")
                                        ?: snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }
                                    if (Lk21StreamExtractor.isDirectMediaUrl(reqUrl) && !Lk21AdBlocker.isSpamOrAdContent(null, reqUrl)) {
                                        view?.post {
                                            if (snifferHolder.lastRequestKey == expectedKey) {
                                                tryPromoteDirectStream(reqUrl, reqReferer)
                                            }
                                        }
                                    } else {
                                        val activeHost = runCatching {
                                            java.net.URI(snifferHolder.activePageUrl.ifBlank { currentStreamUrlState }).host
                                        }.getOrNull()
                                        if (Lk21StreamExtractor.shouldProbeContentType(reqUrl, activeHost, baseHost) &&
                                            probedUrls.size < 8 &&
                                            probedUrls.add(reqUrl)
                                        ) {
                                            coroutineScope.launch {
                                                val hdrs = Lk21StreamExtractor.buildHeadersForStream(reqUrl, reqReferer, userAgent)
                                                val probed = Lk21StreamExtractor.probeMediaContentType(okHttpClient, reqUrl, hdrs)
                                                if (probed != null && snifferHolder.lastRequestKey == expectedKey) {
                                                    tryPromoteDirectStream(reqUrl, reqReferer, probed)
                                                }
                                            }
                                        }
                                    }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!url.isNullOrBlank() && url.startsWith("http")) {
                                    snifferHolder.activePageUrl = url
                                }
                                pageFinishedOnce = true
                                runCatching { view?.evaluateJavascript(Lk21Scripts.streamHookJs, null) }
                                if (adBlockEnabled) {
                                    runCatching { view?.evaluateJavascript(Lk21Scripts.removeSpamAdsDomJs, null) }
                                }
                                if (view != null && resolvedStream == null) {
                                    collectServersAndTriggerAutoPlay(view)
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                val errUrlKey = normalizeUrlKey(request?.url?.toString())
                                val activeKey = normalizeUrlKey(snifferHolder.activePageUrl.ifBlank { currentStreamUrlState })
                                if (request?.isForMainFrame == true &&
                                    (errUrlKey == activeKey || activeKey.isBlank()) &&
                                    resolvedStream == null
                                ) {
                                    val latestServers = currentServersState
                                    val nextIdx = latestServers.indices.firstOrNull { !triedServerIndices.contains(it) }
                                    if (nextIdx != null) {
                                        onSwitchServer(nextIdx)
                                    } else {
                                        isPageLoading = false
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
                                if (isActiveFrame && resolvedStream == null && !pageFinishedOnce) {
                                    view?.post {
                                        val latestServers = currentServersState
                                        val nextIdx = latestServers.indices.firstOrNull { !triedServerIndices.contains(it) }
                                        if (nextIdx != null) {
                                            onSwitchServer(nextIdx)
                                        } else {
                                            isPageLoading = false
                                            playerError = "Sertifikat SSL server tidak valid. Pilih server lainnya atau periksa waktu perangkat."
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
                            loadUrl("about:blank")
                            onPause()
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

        // Non-blocking loading/buffering pill while server opens or Media3 buffers
        val activeSrvLabel = servers.getOrNull(selectedServerIndex)?.name
            ?: baseHost.ifBlank { "Server Sumber" }
        if ((isPageLoading || (isBuffering && resolvedStream != null)) && playerError == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(if (isCompact) 16.dp else 24.dp)
                    .widthIn(max = 460.dp),
                shape = RoundedCornerShape(20.dp),
                color = CinemaSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, CinemaCardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (isCompact) 18.dp else 24.dp,
                        vertical = if (isCompact) 14.dp else 18.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(
                        color = CinemaCrimson,
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 3.dp
                    )
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = title,
                            style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                resolvedStream != null -> "Memutar $activeSrvLabel…"
                                isVerifyingCloudflare -> "Memverifikasi Cloudflare otomatis…"
                                else -> "Memuat $activeSrvLabel…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Native TV / Mobile Error Card with LK21 Server Choices
        if (playerError != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .safeDrawingPadding()
                    .padding(if (isCompact) 16.dp else 28.dp)
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(22.dp),
                color = CinemaSurfaceElevated,
                border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(if (isCompact) 18.dp else 26.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(26.dp)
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
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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

        // Translucent On-Demand Cinema HUD (hidden during normal playback; opens only on user tap or remote Menu/D-Pad)
        AnimatedVisibility(
            visible = hudVisible && playerError == null && (!isPageLoading || isolatedBlobVideoActive),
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
                    .safeDrawingPadding()
                    .padding(
                        horizontal = if (isCompact) 14.dp else 28.dp,
                        vertical = if (isShortHeight || isCompact) 10.dp else 20.dp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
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
                                    val activeSrvName = servers.getOrNull(selectedServerIndex)?.name ?: "Server LK21"
                                    val badgeText = if (isolatedBlobVideoActive) {
                                        if (servers.size > 1) "$activeSrvName • ${servers.size} Server" else activeSrvName
                                    } else {
                                        "MEDIA3 • ${resolvedStream?.formatLabel ?: "HD"}"
                                    }
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CinemaEmerald,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                if (!isolatedBlobVideoActive && !isCompact) {
                                    Text(
                                        text = resizeOption.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (isCompact) {
                            TvActionButton(
                                label = "Tutup",
                                icon = Icons.Filled.Tune,
                                onClick = { hudVisible = false },
                                testTag = "player_hide_hud"
                            )
                        } else {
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
                    }

                    if (isCompact && !isolatedBlobVideoActive) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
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
                            }
                            item {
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
                            }
                            item {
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
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1040.dp)
                        .align(Alignment.BottomCenter),
                    shape = RoundedCornerShape(18.dp),
                    color = CinemaSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, CinemaCardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = if (isCompact) 14.dp else 20.dp,
                            vertical = if (isShortHeight || isCompact) 10.dp else 14.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isolatedBlobVideoActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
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

                        if (servers.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Server (${servers.size}):",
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
