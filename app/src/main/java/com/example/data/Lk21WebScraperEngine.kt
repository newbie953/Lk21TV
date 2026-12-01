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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream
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
    private val webViewAttachedSignal = CompletableDeferred<Unit>()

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
        if (!webViewAttachedSignal.isCompleted) {
            webViewAttachedSignal.complete(Unit)
        }
    }

    private suspend fun ensureWebView(): WebView? {
        attachedWebView?.let { return it }
        withTimeoutOrNull(1_500L) { webViewAttachedSignal.await() }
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

    suspend fun loadAndScrapeCatalog(url: String): ScrapedCatalogPayload {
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
                        if (Lk21AdBlocker.isAdRequest(reqUrl)) {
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
                        mainFrameFailed = true
                        safeResume(false)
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
