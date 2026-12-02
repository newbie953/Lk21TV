package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.EpisodeItem
import com.example.model.GenreLink
import com.example.model.MovieCategoryRow
import com.example.model.MovieDetail
import com.example.model.MovieItem
import com.example.model.StreamServer
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.InetAddress
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class ScrapedCatalogPayload(
    val isChallengePending: Boolean,
    val rows: List<MovieCategoryRow>,
    val genres: List<GenreLink>,
    val finalUrl: String = "",
    val redirectCandidate: String = "",
    val errorMessage: String? = null
)

data class ScrapedDetailPayload(
    val isChallengePending: Boolean,
    val detail: MovieDetail?
)

class Lk21WebScraperEngine(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scrapeMutex = Mutex()
    private val _isCloudflareVerifying = MutableStateFlow(false)
    val isCloudflareVerifying: StateFlow<Boolean> = _isCloudflareVerifying.asStateFlow()

    @Volatile
    private var cfCancelRequested = false

    @Volatile
    private var attachedWebView: WebView? = null
    @Volatile
    private var fallbackWebView: WebView? = null
    private val compatibleUserAgent: String by lazy { buildCompatibleUserAgent(appContext) }

    private val bootstrapDnsClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    private val dohFallbackDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val sysResult = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull()
            if (!sysResult.isNullOrEmpty()) return sysResult

            val endpoints = listOf(
                "https://1.1.1.1/dns-query?name=$hostname&type=A",
                "https://dns.google/resolve?name=$hostname&type=A"
            )
            for (ep in endpoints) {
                val resolved = runCatching {
                    val req = Request.Builder()
                        .url(ep)
                        .header("Accept", "application/dns-json")
                        .get()
                        .build()
                    bootstrapDnsClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use emptyList()
                        val body = resp.body?.string() ?: return@use emptyList()
                        val answers = JSONObject(body).optJSONArray("Answer") ?: return@use emptyList()
                        buildList {
                            for (i in 0 until answers.length()) {
                                val ans = answers.optJSONObject(i) ?: continue
                                if (ans.optInt("type") == 1) {
                                    val ip = ans.optString("data").trim()
                                    if (ip.isNotEmpty()) {
                                        runCatching { add(InetAddress.getByName(ip)) }
                                    }
                                }
                            }
                        }
                    }
                }.getOrDefault(emptyList())
                if (resolved.isNotEmpty()) return resolved
            }
            throw UnknownHostException("Unable to resolve $hostname via System or DoH")
        }
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(dohFallbackDns)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    companion object {
        fun buildCompatibleUserAgent(context: Context): String {
            return runCatching {
                WebSettings.getDefaultUserAgent(context)
            }.getOrElse {
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            }
        }

        fun tryAutoVerifyCloudflareStep(
            wv: WebView,
            cfCheck: JSONObject?,
            lastTapElapsedMs: Long,
            nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()
        ): Long {
            if (cfCheck == null || !cfCheck.optBoolean("isCloudflare", false)) return lastTapElapsedMs
            runCatching { wv.evaluateJavascript(Lk21Scripts.verifyCloudflareJs, null) }
            val hasWidget = cfCheck.optBoolean("hasWidget", false)
            val hasToken = cfCheck.optBoolean("hasToken", false)
            val xRatio = cfCheck.optDouble("tapXRatio", -1.0)
            val yRatio = cfCheck.optDouble("tapYRatio", -1.0)
            if (hasWidget && !hasToken && xRatio in 0.02..0.98 && yRatio in 0.02..0.98 &&
                (nowElapsedMs - lastTapElapsedMs >= 7_500L) && wv.width > 40 && wv.height > 40
            ) {
                val tapX = (xRatio.toFloat() * wv.width).coerceIn(8f, wv.width - 8f)
                val tapY = (yRatio.toFloat() * wv.height).coerceIn(8f, wv.height - 8f)
                runCatching { com.example.ui.components.dispatchTouchClickToWebView(wv, tapX, tapY) }
                return nowElapsedMs
            }
            return lastTapElapsedMs
        }

        internal fun decodeHtmlEntities(input: String): String {
            return input
                .replace("&amp;", "&")
                .replace("&#038;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#039;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&nbsp;", " ")
        }

        fun parseCatalogHtml(html: String, baseUrl: String): ScrapedCatalogPayload {
            val origin = runCatching {
                val uri = URI(baseUrl)
                "${uri.scheme}://${uri.authority}"
            }.getOrElse { baseUrl.trimEnd('/') }

            fun resolve(raw: String): String {
                val u = decodeHtmlEntities(raw).trim()
                return when {
                    u.isEmpty() || u.startsWith("data:") || u.startsWith("javascript:") -> ""
                    u.startsWith("//") -> "https:$u"
                    u.startsWith("/") -> "$origin$u"
                    u.startsWith("http") -> u
                    else -> "$origin/$u"
                }
            }

            val cardRegex = Regex(
                """<(?:article|figure)\b[^>]*>[\s\S]*?</(?:article|figure)>|<div\b[^>]*class=["'][^"']*(?:mega-item|grid-item|movie-item|movie-card|\bitem\b)[^"']*["'][^>]*>[\s\S]*?</div>""",
                RegexOption.IGNORE_CASE
            )
            val anchorWithImgRegex = Regex("""<a\b[^>]*\bhref=["']([^"']+)["'][^>]*>[\s\S]{0,700}?<img\b[^>]*>[\s\S]{0,250}?</a>""", RegexOption.IGNORE_CASE)
            val hrefRegex = Regex("""<a\b[^>]*\bhref=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            val imgRegex = Regex("""<img\b[^>]*?\b(?:data-src|data-lazy-src|data-original|data-litespeed-src|src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            val altRegex = Regex("""\b(?:alt|title)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            val headingRegex = Regex("""<(?:h[1-4]|figcaption)\b[^>]*>([\s\S]*?)</(?:h[1-4]|figcaption)>""", RegexOption.IGNORE_CASE)
            val qualityRegex = Regex("""class=["'][^"']*(?:quality|qlty|label|badge)[^"']*["'][^>]*>([^<]+)<""", RegexOption.IGNORE_CASE)
            val ratingRegex = Regex("""class=["'][^"']*(?:rating|imdb|score)[^"']*["'][^>]*>([^<]+)<""", RegexOption.IGNORE_CASE)
            val yearRegex = Regex("""\b(19|20)\d{2}\b""")
            val taxonomyRegex = Regex("""/(genre|country|year|tag|author|page|wp-content|wp-json|category|director|actor|quality|negara|tahun|star|cast|login|register|dmca|privacy|contact|about)/""", RegexOption.IGNORE_CASE)

            val seen = linkedSetOf<String>()
            val items = mutableListOf<MovieItem>()

            fun processBlock(block: String) {
                if (items.size >= 36) return
                val allHrefs = hrefRegex.findAll(block)
                    .map { resolve(it.groupValues[1]) }
                    .filter { it.isNotBlank() && it != "$origin/" && !taxonomyRegex.containsMatchIn(it) }
                    .toList()
                val href = allHrefs.firstOrNull().orEmpty()
                if (href.isBlank() || !seen.add(href)) return

                val poster = resolve(imgRegex.find(block)?.groupValues?.getOrNull(1).orEmpty())
                val rawHeading = headingRegex.find(block)?.groupValues?.getOrNull(1)
                    ?.replace(Regex("<[^>]+>"), " ")
                    ?.let(::decodeHtmlEntities)
                    ?.trim()
                    .orEmpty()
                val title = rawHeading.ifBlank {
                    decodeHtmlEntities(altRegex.find(block)?.groupValues?.getOrNull(1).orEmpty()).trim()
                }.replace(Regex("\\s+"), " ")
                if (title.length < 2 || Lk21AdBlocker.isSpamOrAdContent(title, href)) return

                val quality = decodeHtmlEntities(qualityRegex.find(block)?.groupValues?.getOrNull(1).orEmpty())
                    .trim().take(14).ifBlank { "HD" }
                val rating = ratingRegex.find(block)?.groupValues?.getOrNull(1)
                    ?.replace(Regex("[^0-9.]"), "")?.take(5).orEmpty()
                val year = yearRegex.find(title)?.value.orEmpty()

                items.add(
                    MovieItem(
                        id = href,
                        title = title,
                        detailUrl = href,
                        posterUrl = poster,
                        quality = quality,
                        rating = rating,
                        year = year,
                        category = "Film Terbaru"
                    )
                )
            }

            cardRegex.findAll(html).forEach { processBlock(it.value) }
            if (items.size < 2) {
                anchorWithImgRegex.findAll(html).forEach { processBlock(it.value) }
            }

            val genreSeen = linkedSetOf<String>()
            val genres = mutableListOf<GenreLink>()
            val genreAnchorRegex = Regex("""<a\b[^>]*\bhref=["']([^"']*?/(?:genre|country|populer|latest|terbaru|series)/[^"']*)["'][^>]*>([^<]{2,28})</a>""", RegexOption.IGNORE_CASE)
            genreAnchorRegex.findAll(html).forEach { m ->
                val gUrl = resolve(m.groupValues[1])
                val gName = decodeHtmlEntities(m.groupValues[2]).replace(Regex("\\s+"), " ").trim()
                if (gUrl.isNotBlank() && gName.isNotBlank() && genreSeen.add(gUrl) && genres.size < 24) {
                    genres.add(GenreLink(name = gName, url = gUrl))
                }
            }

            val rows = if (items.isNotEmpty()) {
                listOf(MovieCategoryRow(title = "Film Terbaru", movies = items))
            } else {
                emptyList()
            }
            return ScrapedCatalogPayload(isChallengePending = false, rows = rows, genres = genres, finalUrl = baseUrl)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configureWebView(wv: WebView) {
        runCatching {
            wv.visibility = View.INVISIBLE
            wv.setLayerType(View.LAYER_TYPE_NONE, null)
            wv.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                loadsImagesAutomatically = true
                blockNetworkImage = false
                useWideViewPort = true
                loadWithOverviewMode = true
                userAgentString = buildCompatibleUserAgent(appContext)
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                cacheMode = WebSettings.LOAD_DEFAULT
                mediaPlaybackRequiresUserGesture = true
            }
            wv.webViewClient = object : WebViewClient() {
                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    if (view === attachedWebView) attachedWebView = null
                    if (view === fallbackWebView) fallbackWebView = null
                    runCatching {
                        (view?.parent as? ViewGroup)?.removeView(view)
                        view?.destroy()
                    }
                    return true
                }
            }
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(wv, true)
            }
        }
    }

    fun attachWindowWebView(wv: WebView) {
        configureWebView(wv)
        attachedWebView = wv
    }

    fun pauseAttachedWebView() {
        mainHandler.post {
            runCatching { attachedWebView?.onPause() }
            runCatching { fallbackWebView?.onPause() }
        }
    }

    fun resumeAttachedWebViewIfVerifying() {
        if (!_isCloudflareVerifying.value) return
        mainHandler.post {
            runCatching {
                attachedWebView?.apply {
                    visibility = View.VISIBLE
                    onResume()
                }
            }
        }
    }

    private fun parkScraperWebViewIdle(wv: WebView?) {
        if (wv == null) return
        mainHandler.post {
            runCatching {
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.onPause()
                wv.visibility = View.INVISIBLE
            }
        }
    }

    private suspend fun ensureWebView(): WebView? {
        attachedWebView?.let { return it }
        fallbackWebView?.let { return it }
        return withContext(Dispatchers.Main) {
            attachedWebView?.let { return@withContext it }
            runCatching {
                WebView(appContext).also {
                    configureWebView(it)
                    fallbackWebView = it
                }
            }.getOrNull()
        }
    }

    private suspend fun tryFetchHtmlWithFinalUrl(url: String, referer: String? = null): Pair<String, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", compatibleUserAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
                .apply {
                    if (!referer.isNullOrBlank()) header("Referer", referer)
                    if (!cookie.isNullOrBlank()) header("Cookie", cookie)
                }
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                body to resp.request.url.toString()
            }
        }.getOrNull()
    }

    private fun isCloudflareChallengeHtml(html: String): Boolean {
        val lower = html.lowercase()
        return lower.contains("just a moment") ||
            lower.contains("tunggu sebentar") ||
            lower.contains("cf-browser-verification") ||
            lower.contains("cf-turnstile") ||
            lower.contains("challenges.cloudflare.com") ||
            lower.contains("checking your browser") ||
            lower.contains("checking if the site connection is secure") ||
            lower.contains("verify you are human") ||
            lower.contains("verifying you are human") ||
            lower.contains("enable javascript and cookies") ||
            lower.contains("ddos protection by cloudflare")
    }

    fun cancelCloudflareVerification() {
        cfCancelRequested = true
        _isCloudflareVerifying.value = false
        parkScraperWebViewIdle(attachedWebView)
    }

    suspend fun probeMirrorReachable(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", compatibleUserAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .get()
                .build()
            bootstrapDnsClient.newBuilder()
                .dns(dohFallbackDns)
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .build()
                .newCall(req)
                .execute()
                .use { resp ->
                    if (resp.code in 200..499) resp.request.url.toString() else null
                }
        }.getOrNull()
    }

    private suspend fun handleCloudflareStep(
        wv: WebView,
        lastTapElapsedMs: Long,
        cfSeenCount: Int
    ): Triple<Boolean, Long, JSONObject?> {
        val cfCheck = evaluateJsonOn(wv, Lk21Scripts.checkCloudflareJs)
        val isWaiting = cfCheck?.optBoolean("isCloudflare", false) == true
        if (!isWaiting) {
            if (_isCloudflareVerifying.value) {
                _isCloudflareVerifying.value = false
            }
            runCatching { CookieManager.getInstance().flush() }
            return Triple(false, lastTapElapsedMs, cfCheck)
        }
        val hasWidget = cfCheck?.optBoolean("hasWidget", false) == true
        if ((hasWidget && cfSeenCount >= 2) || cfSeenCount >= 4) {
            _isCloudflareVerifying.value = true
            mainHandler.post {
                runCatching {
                    wv.visibility = View.VISIBLE
                    wv.onResume()
                }
            }
        }
        // Let Managed Challenge verify cleanly for ~2s (cfSeenCount >= 3) before dispatching synthetic tap
        val effectiveLastTap = if (lastTapElapsedMs == 0L && cfSeenCount < 3) {
            android.os.SystemClock.elapsedRealtime()
        } else {
            lastTapElapsedMs
        }
        val updatedTapMs = if (cfSeenCount >= 3) {
            withContext(Dispatchers.Main) {
                tryAutoVerifyCloudflareStep(wv, cfCheck, effectiveLastTap)
            }
        } else {
            effectiveLastTap
        }
        return Triple(true, updatedTapMs, cfCheck)
    }

    suspend fun loadAndScrapeCatalog(url: String, refererUrl: String? = null): ScrapedCatalogPayload {
        // Fast OkHttp path uses persisted CookieManager cf_clearance when available
        val fastResult = tryFetchHtmlWithFinalUrl(url, referer = refererUrl)
        if (fastResult != null) {
            val (fastHtml, finalUrl) = fastResult
            if (!isCloudflareChallengeHtml(fastHtml)) {
                val fastCatalog = parseCatalogFromHtml(fastHtml, finalUrl)
                if (fastCatalog.rows.isNotEmpty()) {
                    return fastCatalog.copy(finalUrl = finalUrl)
                }
            }
        }

        return scrapeMutex.withLock {
            cfCancelRequested = false
            try {
                val wv = ensureWebView() ?: return@withLock ScrapedCatalogPayload(
                    isChallengePending = false,
                    rows = emptyList(),
                    genres = emptyList(),
                    errorMessage = "Komponen browser internal belum siap."
                )
                val (loaded, loadErr) = loadUrlAndWaitReady(wv, url)
                if (!loaded) {
                    return@withLock ScrapedCatalogPayload(
                        isChallengePending = false,
                        rows = emptyList(),
                        genres = emptyList(),
                        errorMessage = loadErr ?: "Koneksi ke $url gagal dimuat."
                    )
                }

                var attempts = 0
                var maxAttempts = 16
                var cfSeenCount = 0
                var lastCfTapMs = 0L
                var scrolledForLazy = false

                while (attempts < maxAttempts && !cfCancelRequested) {
                    val (isWaiting, nextTapMs, cfCheck) = handleCloudflareStep(wv, lastCfTapMs, cfSeenCount)
                    lastCfTapMs = nextTapMs
                    if (isWaiting) {
                        cfSeenCount++
                        if (maxAttempts < 28) maxAttempts = 28
                        delay(700L)
                        attempts++
                        continue
                    }

                    val bodyLen = cfCheck?.optInt("bodyLen", 0) ?: 0
                    val readyState = cfCheck?.optString("readyState", "").orEmpty()
                    if (cfSeenCount > 0 && bodyLen < 40 && readyState != "complete" && attempts < maxAttempts - 3) {
                        delay(500L)
                        attempts++
                        continue
                    }

                    if (!scrolledForLazy) {
                        scrolledForLazy = true
                        withContext(Dispatchers.Main) {
                            runCatching { wv.evaluateJavascript("try{window.scrollTo(0,360);}catch(e){}", null) }
                        }
                        delay(200L)
                    }

                    val rawJson = evaluateRawOn(wv, Lk21Scripts.extractCatalogJs)
                    if (rawJson != null) {
                        val parsed = parseCatalogJson(rawJson)
                        if (parsed.rows.isNotEmpty()) {
                            runCatching { CookieManager.getInstance().flush() }
                            return@withLock parsed
                        }
                        if (parsed.redirectCandidate.isNotBlank() && attempts >= 3) {
                            return@withLock parsed
                        }
                    }
                    delay(450L)
                    attempts++
                }

                val finalRaw = evaluateRawOn(wv, Lk21Scripts.extractCatalogJs)
                val finalParsed = if (finalRaw != null) parseCatalogJson(finalRaw) else null
                if (finalParsed != null && finalParsed.rows.isNotEmpty()) {
                    runCatching { CookieManager.getInstance().flush() }
                    return@withLock finalParsed
                }

                val cfStillActive = evaluateJsonOn(wv, Lk21Scripts.checkCloudflareJs)?.optBoolean("isCloudflare", false) == true
                ScrapedCatalogPayload(
                    isChallengePending = cfStillActive,
                    rows = emptyList(),
                    genres = finalParsed?.genres.orEmpty(),
                    finalUrl = finalParsed?.finalUrl.orEmpty(),
                    redirectCandidate = finalParsed?.redirectCandidate.orEmpty(),
                    errorMessage = if (cfStillActive) {
                        "Verifikasi Cloudflare belum selesai. Periksa koneksi lalu tekan Coba Lagi."
                    } else null
                )
            } finally {
                _isCloudflareVerifying.value = false
                parkScraperWebViewIdle(attachedWebView ?: fallbackWebView)
            }
        }
    }

    private suspend fun expandMirrorServersIfNeeded(detail: MovieDetail, articleUrl: String): MovieDetail {
        val currentServers = detail.servers
        if (currentServers.isEmpty()) return detail
        // Automatically inspect embed wrapper (e.g. playeriframe) to discover mirror servers like TURBOVIP, HYDRAX, P2P
        val wrapperTarget = currentServers.firstOrNull { srv ->
            srv.url != articleUrl && Regex("""playeriframe|/embed|/iframe|/player""", RegexOption.IGNORE_CASE).containsMatchIn(srv.url)
        } ?: return detail
        if (currentServers.size > 2) return detail

        val embedHtml = withTimeoutOrNull(3_000L) {
            tryFetchHtmlWithFinalUrl(wrapperTarget.url, referer = articleUrl)?.first
        } ?: return detail
        if (isCloudflareChallengeHtml(embedHtml)) return detail

        val nested = Lk21StreamExtractor.extractFromHtml(embedHtml, wrapperTarget.url)
        val expanded = (currentServers + nested.servers + nested.iframes.mapIndexed { idx, u ->
            StreamServer(Lk21StreamExtractor.inferServerName(u, idx + 1), u, detail.movie.quality.ifBlank { "HD" })
        }).groupBy { it.url }
            .values
            .map { group ->
                group.firstOrNull { !it.name.startsWith("Server ", ignoreCase = true) } ?: group.first()
            }
            .take(12)
        return if (expanded.size > currentServers.size || expanded != currentServers) {
            detail.copy(servers = expanded)
        } else {
            detail
        }
    }

    suspend fun loadAndScrapeMovieDetail(
        movie: MovieItem,
        sourceBaseUrl: String? = null
    ): ScrapedDetailPayload {
        val fastResult = tryFetchHtmlWithFinalUrl(movie.detailUrl, referer = sourceBaseUrl)
        val fastHtml = fastResult?.first
        val fastFinalUrl = fastResult?.second?.takeIf { it.startsWith("http") } ?: movie.detailUrl
        if (!fastHtml.isNullOrBlank() && !isCloudflareChallengeHtml(fastHtml)) {
            val effectiveMovie = if (fastFinalUrl != movie.detailUrl) movie.copy(detailUrl = fastFinalUrl) else movie
            val fastDetail = parseDetailFromHtml(effectiveMovie, fastHtml)
            if (fastDetail != null && fastDetail.servers.isNotEmpty()) {
                return ScrapedDetailPayload(
                    isChallengePending = false,
                    detail = expandMirrorServersIfNeeded(fastDetail, fastFinalUrl)
                )
            }
        }

        return scrapeMutex.withLock {
            cfCancelRequested = false
            try {
                val wv = ensureWebView() ?: return@withLock ScrapedDetailPayload(isChallengePending = false, detail = null)
                val (loaded, _) = loadUrlAndWaitReady(wv, movie.detailUrl)
                if (!loaded) {
                    return@withLock ScrapedDetailPayload(isChallengePending = false, detail = null)
                }

                var bestDetail: MovieDetail? = null
                var attempts = 0
                var maxAttempts = 16
                var cfSeenCount = 0
                var lastCfTapMs = 0L
                while (attempts < maxAttempts && !cfCancelRequested) {
                    val (isWaiting, nextTapMs, _) = handleCloudflareStep(wv, lastCfTapMs, cfSeenCount)
                    lastCfTapMs = nextTapMs
                    if (isWaiting) {
                        cfSeenCount++
                        if (maxAttempts < 28) maxAttempts = 28
                        delay(700L)
                        attempts++
                        continue
                    }

                    val rawJson = evaluateRawOn(wv, Lk21Scripts.extractDetailJs)
                    if (rawJson != null) {
                        val detail = parseDetailJson(movie, rawJson, allowFallbackServer = false)
                        bestDetail = detail
                        if (detail.servers.isNotEmpty()) {
                            runCatching { CookieManager.getInstance().flush() }
                            return@withLock ScrapedDetailPayload(
                                isChallengePending = false,
                                detail = expandMirrorServersIfNeeded(detail, movie.detailUrl)
                            )
                        }
                    }
                    delay(450L)
                    attempts++
                }

                val rawJson = evaluateRawOn(wv, Lk21Scripts.extractDetailJs)
                if (rawJson != null) {
                    val detail = parseDetailJson(movie, rawJson, allowFallbackServer = true)
                    return@withLock ScrapedDetailPayload(
                        isChallengePending = false,
                        detail = expandMirrorServersIfNeeded(detail, movie.detailUrl)
                    )
                }
                val fallbackDetail = bestDetail?.let { d ->
                    if (d.servers.isNotEmpty()) d else d.copy(
                        servers = listOf(StreamServer("Server Utama", movie.detailUrl, movie.quality.ifBlank { "HD" }))
                    )
                }
                val cfActive = evaluateJsonOn(wv, Lk21Scripts.checkCloudflareJs)?.optBoolean("isCloudflare", false) == true
                ScrapedDetailPayload(isChallengePending = cfActive, detail = fallbackDetail)
            } finally {
                _isCloudflareVerifying.value = false
                parkScraperWebViewIdle(attachedWebView ?: fallbackWebView)
            }
        }
    }

    private suspend fun loadUrlAndWaitReady(wv: WebView, url: String): Pair<Boolean, String?> = withContext(Dispatchers.Main) {
        withTimeoutOrNull(20_000L) {
            suspendCancellableCoroutine { cont: CancellableContinuation<Pair<Boolean, String?>> ->
                var resumed = false
                var mainFrameFailed = false
                var pendingRunnable: Runnable? = null

                fun safeResume(success: Boolean, reason: String? = null) {
                    pendingRunnable?.let { mainHandler.removeCallbacks(it) }
                    pendingRunnable = null
                    if (!resumed && cont.isActive) {
                        resumed = true
                        cont.resume(success to reason)
                    }
                }

                wv.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString()
                        val lower = reqUrl?.lowercase().orEmpty()
                        val isFontOrMedia = lower.contains(".woff") || lower.contains(".ttf") ||
                            lower.contains(".otf") || lower.contains(".eot") ||
                            lower.contains(".mp4") || lower.contains(".mp3") || lower.contains(".m3u8") ||
                            lower.contains(".webm") || lower.contains(".ts") ||
                            lower.contains(".mpd") || lower.contains(".m4s")
                        if (Lk21AdBlocker.isAdRequest(reqUrl) || isFontOrMedia) {
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                        super.onPageFinished(view, finishedUrl)
                        if (mainFrameFailed || finishedUrl == "about:blank") {
                            safeResume(false, "Halaman tidak merespons.")
                        } else {
                            val r = Runnable { safeResume(true, null) }
                            pendingRunnable = r
                            mainHandler.postDelayed(r, 250)
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            mainFrameFailed = true
                            val desc = error?.description?.toString().orEmpty()
                            safeResume(false, "Gagal terhubung (${desc.ifBlank { "Koneksi terputus" }}).")
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?
                    ) {
                        handler?.cancel()
                        val errHost = runCatching { android.net.Uri.parse(error?.url).host?.lowercase() }.getOrNull()
                        val targetHost = runCatching { android.net.Uri.parse(url).host?.lowercase() }.getOrNull()
                        val isMainHostError = errHost.isNullOrBlank() || targetHost.isNullOrBlank() ||
                            errHost == targetHost || errHost.endsWith(".$targetHost") || targetHost.endsWith(".$errHost")
                        if (isMainHostError) {
                            mainFrameFailed = true
                            safeResume(false, "Sertifikat keamanan SSL situs tidak valid.")
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        mainFrameFailed = true
                        if (view === attachedWebView) attachedWebView = null
                        if (view === fallbackWebView) fallbackWebView = null
                        runCatching {
                            (view?.parent as? ViewGroup)?.removeView(view)
                            view?.destroy()
                        }
                        safeResume(false, "Proses pemuat halaman terhenti.")
                        return true
                    }
                }

                cont.invokeOnCancellation {
                    pendingRunnable?.let { mainHandler.removeCallbacks(it) }
                    mainHandler.post { runCatching { wv.stopLoading() } }
                }

                runCatching {
                    wv.onResume()
                    wv.loadUrl(url)
                }.onFailure {
                    safeResume(false, "Tidak dapat membuka alamat $url.")
                }
            }
        } ?: (false to "Waktu tunggu koneksi habis.")
    }

    private suspend fun evaluateJsonOn(wv: WebView, script: String): JSONObject? {
        val raw = evaluateRawOn(wv, script) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private suspend fun evaluateRawOn(wv: WebView, script: String): String? = withContext(Dispatchers.Main) {
        withTimeoutOrNull(5_000L) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    wv.evaluateJavascript(script) { result ->
                        val cleaned = unescapeJsString(result)
                        if (cont.isActive) cont.resume(cleaned)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    private fun unescapeJsString(raw: String?): String? {
        if (raw == null || raw == "null") return null
        return runCatching {
            if (raw.startsWith("\"") && raw.endsWith("\"")) {
                JSONObject("{\"v\":$raw}").getString("v")
            } else {
                raw
            }
        }.getOrNull()
    }

    fun parseCatalogJson(rawJson: String): ScrapedCatalogPayload {
        return runCatching {
            val root = JSONObject(rawJson)
            val sectionsJson = root.optJSONArray("sections")
            val rows = buildList {
                if (sectionsJson != null) {
                    for (i in 0 until sectionsJson.length()) {
                        val secObj = sectionsJson.optJSONObject(i) ?: continue
                        val secTitle = secObj.optString("title").ifBlank { "Film Pilihan" }
                        val moviesArr = secObj.optJSONArray("movies") ?: continue
                        val movies = buildList {
                            for (j in 0 until moviesArr.length()) {
                                val m = moviesArr.optJSONObject(j) ?: continue
                                val title = m.optString("title")
                                val detailUrl = m.optString("detailUrl")
                                if (title.isNotBlank() && detailUrl.isNotBlank() && !Lk21AdBlocker.isSpamOrAdContent(title, detailUrl)) {
                                    add(
                                        MovieItem(
                                            id = m.optString("id", detailUrl),
                                            title = title,
                                            detailUrl = detailUrl,
                                            posterUrl = m.optString("posterUrl"),
                                            quality = m.optString("quality", "HD"),
                                            rating = m.optString("rating"),
                                            year = m.optString("year"),
                                            duration = m.optString("duration"),
                                            category = m.optString("category", secTitle)
                                        )
                                    )
                                }
                            }
                        }
                        if (movies.isNotEmpty()) {
                            add(MovieCategoryRow(title = secTitle, movies = movies))
                        }
                    }
                }
            }

            val genresArr = root.optJSONArray("genres")
            val genres = buildList {
                if (genresArr != null) {
                    for (i in 0 until genresArr.length()) {
                        val g = genresArr.optJSONObject(i) ?: continue
                        val name = g.optString("name")
                        val url = g.optString("url")
                        if (name.isNotBlank() && url.isNotBlank()) {
                            add(GenreLink(name = name, url = url))
                        }
                    }
                }
            }

            ScrapedCatalogPayload(
                isChallengePending = false,
                rows = rows,
                genres = genres,
                finalUrl = root.optString("currentUrl"),
                redirectCandidate = root.optString("redirectUrl")
            )
        }.getOrElse {
            ScrapedCatalogPayload(isChallengePending = false, rows = emptyList(), genres = emptyList())
        }
    }

    private fun parseDetailJson(
        movie: MovieItem,
        rawJson: String,
        allowFallbackServer: Boolean = true
    ): MovieDetail {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return MovieDetail(movie = movie)
        val genresArr = obj.optJSONArray("genres")
        val genres = buildList {
            if (genresArr != null) {
                for (i in 0 until genresArr.length()) {
                    val g = genresArr.optString(i)
                    if (g.isNotBlank()) add(g)
                }
            }
        }

        val serversArr = obj.optJSONArray("servers")
        val extractedServers = buildList {
            if (serversArr != null) {
                for (i in 0 until serversArr.length()) {
                    val s = serversArr.optJSONObject(i) ?: continue
                    val url = s.optString("url")
                    val name = s.optString("name", "Server ${i + 1}")
                    if (url.isNotBlank() && !Lk21AdBlocker.isSpamOrAdContent(name, url)) {
                        add(
                            StreamServer(
                                name = name,
                                url = url,
                                quality = s.optString("quality", "HD")
                            )
                        )
                    }
                }
            }
        }
        val servers = if (extractedServers.isNotEmpty() || !allowFallbackServer) {
            extractedServers
        } else {
            listOf(StreamServer(name = "Server Utama", url = movie.detailUrl, quality = movie.quality.ifBlank { "HD" }))
        }

        val episodesArr = obj.optJSONArray("episodes")
        val episodes = buildList {
            if (episodesArr != null) {
                for (i in 0 until episodesArr.length()) {
                    val ep = episodesArr.optJSONObject(i) ?: continue
                    val t = ep.optString("title")
                    val u = ep.optString("url")
                    if (t.isNotBlank() && u.isNotBlank()) {
                        add(EpisodeItem(title = t, url = u))
                    }
                }
            }
        }

        val relatedArr = obj.optJSONArray("related")
        val related = buildList {
            if (relatedArr != null) {
                for (i in 0 until relatedArr.length()) {
                    val r = relatedArr.optJSONObject(i) ?: continue
                    val t = r.optString("title")
                    val u = r.optString("detailUrl")
                    if (t.isNotBlank() && u.isNotBlank()) {
                        add(
                            MovieItem(
                                id = r.optString("id", u),
                                title = t,
                                detailUrl = u,
                                posterUrl = r.optString("posterUrl"),
                                quality = r.optString("quality", "HD")
                            )
                        )
                    }
                }
            }
        }

        val updatedPoster = obj.optString("posterUrl").ifBlank { movie.posterUrl }
        val updatedMovie = movie.copy(
            posterUrl = updatedPoster,
            backdropUrl = updatedPoster,
            genre = genres.joinToString(" • ")
        )

        return MovieDetail(
            movie = updatedMovie,
            synopsis = obj.optString("synopsis"),
            director = obj.optString("director"),
            actors = obj.optString("actors"),
            country = obj.optString("country"),
            genres = genres,
            servers = servers,
            episodes = episodes,
            relatedMovies = related
        )
    }

    internal fun parseCatalogFromHtml(html: String, baseUrl: String): ScrapedCatalogPayload {
        return parseCatalogHtml(html, baseUrl)
    }

    internal fun parseDetailFromHtml(movie: MovieItem, html: String): MovieDetail? {
        val origin = runCatching {
            val uri = URI(movie.detailUrl)
            "${uri.scheme}://${uri.authority}"
        }.getOrElse { movie.detailUrl.trimEnd('/') }

        fun resolve(raw: String): String {
            val u = decodeHtmlEntities(raw).trim()
            return when {
                u.isEmpty() || u == "about:blank" || u.startsWith("#") || u.startsWith("javascript:") || u.startsWith("data:") -> ""
                u.startsWith("//") -> "https:$u"
                u.startsWith("/") -> "$origin$u"
                u.startsWith("http") -> u
                else -> "$origin/$u"
            }
        }

        val serverSeen = linkedSetOf<String>()
        val servers = mutableListOf<StreamServer>()
        val nonMovieEmbedRegex = Regex(
            """(challenges\.cloudflare|facebook|twitter|instagram|whatsapp|t\.me|googletagmanager|google-analytics|recaptcha|youtube\.com|youtu\.be|vimeo\.com|disqus\.com|gravatar\.com|wp-json|oembed|doubleclick|googlesyndication)""",
            RegexOption.IGNORE_CASE
        )
        fun addServer(name: String, rawUrl: String) {
            val resolved = resolve(rawUrl)
            if (resolved.isBlank() || Lk21AdBlocker.isSpamOrAdContent(name, resolved)) return
            if (Regex("""\.(jpg|jpeg|png|gif|webp|svg|ico|css|js)(\?|$|#)""", RegexOption.IGNORE_CASE).containsMatchIn(resolved)) return
            if (nonMovieEmbedRegex.containsMatchIn(resolved)) return
            if (serverSeen.add(resolved)) {
                val cleanName = decodeHtmlEntities(name).replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                val label = cleanName.takeIf { it.isNotBlank() && it.length <= 32 }
                    ?: Lk21StreamExtractor.inferServerName(resolved, servers.size + 1)
                servers.add(
                    StreamServer(
                        name = label,
                        url = resolved,
                        quality = movie.quality.ifBlank { "HD" }
                    )
                )
            }
        }

        val attrServerRegex = Regex(
            """<(?:a|button|li|option|span|div)\b[^>]*?\b(?:data-url|data-src|data-href|data-link|data-iframe|data-player|data-video|data-server|data-embed|value)=["']([^"']+)["'][^>]*>([\s\S]*?)</(?:a|button|li|option|span|div)>""",
            RegexOption.IGNORE_CASE
        )
        attrServerRegex.findAll(html).forEach { m ->
            val u = m.groupValues[1]
            if (u.startsWith("http") || u.startsWith("//") || u.startsWith("/embed") || u.startsWith("/player") || u.startsWith("/iframe")) {
                addServer(m.groupValues[2], u)
            }
        }

        val anchorServerRegex = Regex(
            """<a\b([^>]*\bhref=["']([^"']+)["'][^>]*)>([\s\S]*?)</a>""",
            RegexOption.IGNORE_CASE
        )
        anchorServerRegex.findAll(html).forEach { m ->
            val attrs = m.groupValues[1]
            val href = m.groupValues[2]
            val label = m.groupValues[3]
            val isServerAttr = attrs.contains("target=\"iframe\"", ignoreCase = true) ||
                attrs.contains("target='iframe'", ignoreCase = true) ||
                attrs.contains("target=\"player\"", ignoreCase = true) ||
                attrs.contains("target='player'", ignoreCase = true)
            val isEmbedHref = Regex(
                """(playeriframe|/embed|/player|/iframe|turbovip|turkvip|filemoon|vidhide|streamwish|hydrax|dood|rpmshare|upns|short\.ink|emturbo|smoothpre|[?&](?:sv|server|mirror)=)""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(href)
            if ((isServerAttr || isEmbedHref) && (href.startsWith("http") || href.startsWith("//") || href.startsWith("/"))) {
                addServer(label, href)
            }
        }

        val onclickServerRegex = Regex(
            """<(?:a|button|li|span|div)\b[^>]*\bonclick=["'][^"']*?(https?://[^"'\s)]+|/(?:embed|player|iframe|watch|stream)[^"'\s)]*)[^"']*["'][^>]*>([\s\S]*?)</(?:a|button|li|span|div)>""",
            RegexOption.IGNORE_CASE
        )
        onclickServerRegex.findAll(html).forEach { m ->
            addServer(m.groupValues[2], m.groupValues[1])
        }

        val iframeRegex = Regex("""<iframe\b[^>]*?\b(?:src|data-src|data-lazy-src|data-embed)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        iframeRegex.findAll(html).forEach { m ->
            val resolved = resolve(m.groupValues[1])
            val inferred = if (resolved.isNotBlank()) Lk21StreamExtractor.inferServerName(resolved, servers.size + 1) else ""
            addServer(inferred, m.groupValues[1])
        }

        val inlineEmbedRegex = Regex(
            """https?://[^\s"'<>\\]*(?:playeriframe|turbovip|turkvip|filemoon|vidhide|streamwish|hydrax|dood|rpmshare|upns|emturbo|smoothpre)[^\s"'<>\\]*""",
            RegexOption.IGNORE_CASE
        )
        inlineEmbedRegex.findAll(html).take(12).forEach { m ->
            addServer(Lk21StreamExtractor.inferServerName(m.value, servers.size + 1), m.value)
        }

        if (servers.isEmpty()) return null

        val synMatch = Regex("""<(?:blockquote|div[^>]*class=["'][^"']*synopsis[^"']*["'])[^>]*>([\s\S]*?)</(?:blockquote|div)>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
            ?.replace(Regex("<[^>]+>"), " ")
            ?.let(::decodeHtmlEntities)
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            .orEmpty()

        return MovieDetail(
            movie = movie,
            synopsis = synMatch,
            servers = servers.take(12)
        )
    }

    fun destroy() {
        mainHandler.post {
            runCatching {
                fallbackWebView?.apply {
                    stopLoading()
                    (parent as? ViewGroup)?.removeView(this)
                    destroy()
                }
            }
            fallbackWebView = null
            attachedWebView = null
        }
    }
}
