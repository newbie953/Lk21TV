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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class ScrapedCatalogPayload(
    val isChallengePending: Boolean,
    val rows: List<MovieCategoryRow>,
    val genres: List<GenreLink>
)

data class ScrapedDetailPayload(
    val isChallengePending: Boolean,
    val detail: MovieDetail?
)

class Lk21WebScraperEngine(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var attachedWebView: WebView? = null
    private var fallbackWebView: WebView? = null
    private val compatibleUserAgent: String by lazy { buildCompatibleUserAgent(appContext) }
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    companion object {
        fun buildCompatibleUserAgent(context: Context): String {
            return runCatching {
                WebSettings.getDefaultUserAgent(context).replace("; wv)", ")")
            }.getOrElse {
                "Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configureWebView(wv: WebView) {
        runCatching {
            wv.visibility = View.INVISIBLE
            wv.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            wv.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                loadsImagesAutomatically = false
                blockNetworkImage = true
                useWideViewPort = true
                loadWithOverviewMode = true
                userAgentString = buildCompatibleUserAgent(appContext)
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                cacheMode = WebSettings.LOAD_DEFAULT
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

    private suspend fun ensureWebView(): WebView? {
        attachedWebView?.let { return it }
        fallbackWebView?.let { return it }
        return withContext(Dispatchers.Main) {
            runCatching {
                WebView(appContext).also {
                    configureWebView(it)
                    fallbackWebView = it
                }
            }.getOrNull()
        }
    }

    private suspend fun tryFetchHtml(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", compatibleUserAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
                .apply {
                    if (!cookie.isNullOrBlank()) header("Cookie", cookie)
                }
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }

    private fun isCloudflareChallengeHtml(html: String): Boolean {
        val lower = html.lowercase()
        return lower.contains("just a moment") ||
            lower.contains("cf-browser-verification") ||
            lower.contains("challenges.cloudflare.com") ||
            lower.contains("checking your browser")
    }

    suspend fun loadAndScrapeCatalog(url: String): ScrapedCatalogPayload {
        // Fast OkHttp path avoids spawning Chromium WebView GPU/rendernode on cold start when HTML is directly accessible
        val fastHtml = tryFetchHtml(url)
        if (!fastHtml.isNullOrBlank() && !isCloudflareChallengeHtml(fastHtml)) {
            val fastCatalog = parseCatalogFromHtml(fastHtml, url)
            if (fastCatalog.rows.isNotEmpty()) {
                return fastCatalog
            }
        }

        val loaded = loadUrlAndWaitReady(url)
        if (!loaded) {
            return ScrapedCatalogPayload(isChallengePending = false, rows = emptyList(), genres = emptyList())
        }

        var attempts = 0
        while (attempts < 8) {
            val cfCheck = evaluateJson(Lk21Scripts.checkCloudflareJs)
            val isWaiting = cfCheck?.optBoolean("isCloudflare", false) == true
            if (!isWaiting) {
                val rawJson = evaluateRaw(Lk21Scripts.extractCatalogJs)
                if (rawJson != null) {
                    val parsed = parseCatalogJson(rawJson)
                    if (parsed.rows.isNotEmpty()) {
                        return parsed
                    }
                }
            }
            delay(1000)
            attempts++
        }

        val finalRaw = evaluateRaw(Lk21Scripts.extractCatalogJs)
        val finalParsed = if (finalRaw != null) parseCatalogJson(finalRaw) else null
        if (finalParsed != null && finalParsed.rows.isNotEmpty()) {
            return finalParsed
        }

        val cfStillActive = evaluateJson(Lk21Scripts.checkCloudflareJs)?.optBoolean("isCloudflare", false) == true
        return ScrapedCatalogPayload(isChallengePending = cfStillActive, rows = emptyList(), genres = emptyList())
    }

    suspend fun loadAndScrapeMovieDetail(movie: MovieItem): ScrapedDetailPayload {
        val fastHtml = tryFetchHtml(movie.detailUrl)
        if (!fastHtml.isNullOrBlank() && !isCloudflareChallengeHtml(fastHtml)) {
            val fastDetail = parseDetailFromHtml(movie, fastHtml)
            if (fastDetail != null && fastDetail.servers.isNotEmpty()) {
                return ScrapedDetailPayload(isChallengePending = false, detail = fastDetail)
            }
        }

        val loaded = loadUrlAndWaitReady(movie.detailUrl)
        if (!loaded) {
            return ScrapedDetailPayload(isChallengePending = false, detail = null)
        }

        var bestDetail: MovieDetail? = null
        var attempts = 0
        while (attempts < 7) {
            val cfCheck = evaluateJson(Lk21Scripts.checkCloudflareJs)
            if (cfCheck?.optBoolean("isCloudflare", false) != true) {
                val rawJson = evaluateRaw(Lk21Scripts.extractDetailJs)
                if (rawJson != null) {
                    val detail = parseDetailJson(movie, rawJson, allowFallbackServer = false)
                    bestDetail = detail
                    if (detail.servers.isNotEmpty()) {
                        return ScrapedDetailPayload(isChallengePending = false, detail = detail)
                    }
                }
            }
            delay(950)
            attempts++
        }

        val rawJson = evaluateRaw(Lk21Scripts.extractDetailJs)
        if (rawJson != null) {
            return ScrapedDetailPayload(
                isChallengePending = false,
                detail = parseDetailJson(movie, rawJson, allowFallbackServer = true)
            )
        }
        val fallbackDetail = bestDetail?.let { d ->
            if (d.servers.isNotEmpty()) d else d.copy(
                servers = listOf(StreamServer("Server Utama", movie.detailUrl, movie.quality.ifBlank { "HD" }))
            )
        }
        val cfActive = evaluateJson(Lk21Scripts.checkCloudflareJs)?.optBoolean("isCloudflare", false) == true
        return ScrapedDetailPayload(isChallengePending = cfActive, detail = fallbackDetail)
    }

    private suspend fun loadUrlAndWaitReady(url: String): Boolean = withContext(Dispatchers.Main) {
        val wv = ensureWebView() ?: return@withContext false
        withTimeoutOrNull(18_000L) {
            suspendCancellableCoroutine { cont: CancellableContinuation<Boolean> ->
                var resumed = false
                var mainFrameFailed = false
                var pendingRunnable: Runnable? = null

                fun safeResume(value: Boolean) {
                    pendingRunnable?.let { mainHandler.removeCallbacks(it) }
                    pendingRunnable = null
                    if (!resumed && cont.isActive) {
                        resumed = true
                        cont.resume(value)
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
                            lower.contains(".mp4") || lower.contains(".mp3") || lower.contains(".m3u8")
                        if (Lk21AdBlocker.isAdRequest(reqUrl) || isFontOrMedia) {
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                        super.onPageFinished(view, finishedUrl)
                        if (mainFrameFailed || finishedUrl == "about:blank") {
                            safeResume(false)
                        } else {
                            val r = Runnable { safeResume(true) }
                            pendingRunnable = r
                            mainHandler.postDelayed(r, 650)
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
                            safeResume(false)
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
                            safeResume(false)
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
                        safeResume(false)
                        return true
                    }
                }

                cont.invokeOnCancellation {
                    pendingRunnable?.let { mainHandler.removeCallbacks(it) }
                    mainHandler.post { runCatching { wv.stopLoading() } }
                }

                runCatching { wv.loadUrl(url) }.onFailure { safeResume(false) }
            }
        } ?: false
    }

    private suspend fun evaluateJson(script: String): JSONObject? {
        val raw = evaluateRaw(script) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private suspend fun evaluateRaw(script: String): String? = withContext(Dispatchers.Main) {
        val wv = ensureWebView() ?: return@withContext null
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
                                if (title.isNotBlank() && detailUrl.isNotBlank()) {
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

            ScrapedCatalogPayload(isChallengePending = false, rows = rows, genres = genres)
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
                    if (url.isNotBlank()) {
                        add(
                            StreamServer(
                                name = s.optString("name", "Server ${i + 1}"),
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

        val cardRegex = Regex("""<(?:article|figure)\b[^>]*>[\s\S]*?</(?:article|figure)>""", RegexOption.IGNORE_CASE)
        val hrefRegex = Regex("""<a\b[^>]*\bhref=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val imgRegex = Regex("""<img\b[^>]*?\b(?:data-src|data-lazy-src|data-original|src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val altRegex = Regex("""\b(?:alt|title)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val headingRegex = Regex("""<(?:h[1-4]|figcaption)\b[^>]*>([\s\S]*?)</(?:h[1-4]|figcaption)>""", RegexOption.IGNORE_CASE)
        val qualityRegex = Regex("""class=["'][^"']*(?:quality|qlty|label|badge)[^"']*["'][^>]*>([^<]+)<""", RegexOption.IGNORE_CASE)
        val ratingRegex = Regex("""class=["'][^"']*(?:rating|imdb|score)[^"']*["'][^>]*>([^<]+)<""", RegexOption.IGNORE_CASE)
        val yearRegex = Regex("""\b(19|20)\d{2}\b""")

        val seen = linkedSetOf<String>()
        val items = mutableListOf<MovieItem>()
        cardRegex.findAll(html).forEach { match ->
            if (items.size >= 36) return@forEach
            val block = match.value
            val href = resolve(hrefRegex.find(block)?.groupValues?.getOrNull(1).orEmpty())
            val poster = resolve(imgRegex.find(block)?.groupValues?.getOrNull(1).orEmpty())
            if (href.isBlank() || poster.isBlank() || !seen.add(href)) return@forEach
            if (Regex("""/(genre|country|year|tag|author|page|wp-content|category|director|actor)/""", RegexOption.IGNORE_CASE).containsMatchIn(href)) {
                return@forEach
            }
            val rawHeading = headingRegex.find(block)?.groupValues?.getOrNull(1)
                ?.replace(Regex("<[^>]+>"), " ")
                ?.let(::decodeHtmlEntities)
                ?.trim()
                .orEmpty()
            val title = rawHeading.ifBlank {
                decodeHtmlEntities(altRegex.find(block)?.groupValues?.getOrNull(1).orEmpty()).trim()
            }.replace(Regex("\\s+"), " ")
            if (title.length < 2) return@forEach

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

        val rows = if (items.size >= 2) {
            listOf(MovieCategoryRow(title = "Film Pilihan", movies = items))
        } else {
            emptyList()
        }
        return ScrapedCatalogPayload(isChallengePending = false, rows = rows, genres = emptyList())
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
        fun addServer(name: String, rawUrl: String) {
            val resolved = resolve(rawUrl)
            if (resolved.isBlank() || Lk21AdBlocker.isAdRequest(resolved)) return
            if (Regex("""\.(jpg|jpeg|png|gif|webp|svg|ico|css|js)(\?|$|#)""", RegexOption.IGNORE_CASE).containsMatchIn(resolved)) return
            if (Regex("""challenges\.cloudflare|facebook|twitter|instagram|whatsapp|t\.me""", RegexOption.IGNORE_CASE).containsMatchIn(resolved)) return
            if (serverSeen.add(resolved)) {
                val cleanName = decodeHtmlEntities(name).replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                servers.add(
                    StreamServer(
                        name = cleanName.takeIf { it.isNotBlank() && it.length <= 32 } ?: "Server ${servers.size + 1}",
                        url = resolved,
                        quality = movie.quality.ifBlank { "HD" }
                    )
                )
            }
        }

        val iframeRegex = Regex("""<iframe\b[^>]*?\b(?:src|data-src|data-lazy-src|data-embed)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        iframeRegex.findAll(html).forEach { m ->
            addServer("Server Utama ${servers.size + 1}", m.groupValues[1])
        }

        val attrServerRegex = Regex(
            """<(?:a|button|li|option)\b[^>]*?\b(?:data-url|data-src|data-iframe|data-player|data-video|data-server|value)=["']([^"']+)["'][^>]*>([\s\S]*?)</(?:a|button|li|option)>""",
            RegexOption.IGNORE_CASE
        )
        attrServerRegex.findAll(html).forEach { m ->
            val u = m.groupValues[1]
            if (u.startsWith("http") || u.startsWith("//") || u.startsWith("/embed") || u.startsWith("/player") || u.startsWith("/iframe")) {
                addServer(m.groupValues[2], u)
            }
        }

        val inlineEmbedRegex = Regex(
            """https?://[^\s"'<>\\]*(?:playeriframe|turbovip|turkvip|filemoon|vidhide|streamwish|hydrax|dood|rpmshare|upns)[^\s"'<>\\]*""",
            RegexOption.IGNORE_CASE
        )
        inlineEmbedRegex.findAll(html).take(10).forEach { m ->
            addServer("Server LK21 ${servers.size + 1}", m.value)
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

    private fun decodeHtmlEntities(input: String): String {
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
