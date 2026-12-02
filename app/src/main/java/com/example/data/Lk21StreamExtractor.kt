package com.example.data

import android.webkit.CookieManager
import androidx.compose.runtime.Immutable
import androidx.media3.common.MimeTypes
import com.example.model.StreamServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.Locale

@Immutable
data class SubtitleTrack(
    val url: String,
    val label: String = "Indonesia",
    val mimeType: String = MimeTypes.TEXT_VTT
)

@Immutable
data class ResolvedVideoStream(
    val url: String,
    val mimeType: String?,
    val formatLabel: String,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList()
)

data class ExtractedJsStreams(
    val streams: List<String>,
    val subtitles: List<SubtitleTrack>,
    val iframes: List<String>,
    val servers: List<StreamServer> = emptyList(),
    val hasBlobVideo: Boolean = false
)

data class FastOkHttpExtractResult(
    val resolvedStream: ResolvedVideoStream? = null,
    val discoveredServers: List<StreamServer> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val nextEmbedUrl: String? = null,
    val finalRefererUrl: String? = null
)

object Lk21StreamExtractor {

    private val mediaPathRegex = Regex(
        """\.(m3u8|mpd|mp4|mkv|webm|ts|m2ts|flv|mov|avi|m4v|3gp|ogg|ogv|ism|isml)(\?|$|#|&|/)""",
        RegexOption.IGNORE_CASE
    )

    private val hlsSegmentRegex = Regex(
        """(seg[-_]?\d+|chunk[-_]?\d+|fragment[-_]?\d+|part[-_]?\d+|[-_]\d{3,}\.ts|\.ts\?.*(seg|seq|chunk|index)=)""",
        RegexOption.IGNORE_CASE
    )

    private val streamingEndpointRegex = Regex(
        """(googlevideo\.com/videoplayback|master\.txt|playlist\.m3u8|chunklist|manifest\.mpd|/hls/|/dash/|mime=video)""",
        RegexOption.IGNORE_CASE
    )

    private val probeCandidateRegex = Regex(
        """(videoplayback|/video/|/stream/|/hls/|/cdn/|/play/|/watch/|/file/|get_video|mime=video|/master\.txt|/playlist\.txt)""",
        RegexOption.IGNORE_CASE
    )

    private val subtitleExtRegex = Regex(
        """\.(vtt|srt|ass|ssa|ttml)(\?|$|#)""",
        RegexOption.IGNORE_CASE
    )

    private val nonMediaExtRegex = Regex(
        """\.(js|css|png|jpg|jpeg|gif|webp|svg|ico|woff|woff2|ttf|otf|json|xml|html|htm)(\?|$|#)""",
        RegexOption.IGNORE_CASE
    )

    fun isDirectMediaUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (trimmed.startsWith("blob:", ignoreCase = true) || trimmed.startsWith("data:", ignoreCase = true)) {
            return false
        }
        if (trimmed.startsWith("rtsp://", ignoreCase = true)) return true
        if (Lk21AdBlocker.isAdRequest(trimmed)) return false
        if (trimmed.contains("challenges.cloudflare.com", ignoreCase = true)) return false
        if (nonMediaExtRegex.containsMatchIn(trimmed) && !streamingEndpointRegex.containsMatchIn(trimmed)) {
            return false
        }
        // Avoid grabbing a single short HLS .ts segment instead of the .m3u8 playlist
        if (trimmed.contains(".ts", ignoreCase = true) &&
            !trimmed.contains(".m3u8", ignoreCase = true) &&
            hlsSegmentRegex.containsMatchIn(trimmed)
        ) {
            return false
        }
        return mediaPathRegex.containsMatchIn(trimmed) || streamingEndpointRegex.containsMatchIn(trimmed)
    }

    fun shouldProbeContentType(
        url: String?,
        pageHost: String? = null,
        baseSiteHost: String? = null
    ): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (!trimmed.startsWith("http", ignoreCase = true)) return false
        if (isDirectMediaUrl(trimmed)) return false
        if (Lk21AdBlocker.isAdRequest(trimmed)) return false
        if (nonMediaExtRegex.containsMatchIn(trimmed)) return false
        if (trimmed.contains("challenges.cloudflare.com", ignoreCase = true)) return false
        if (probeCandidateRegex.containsMatchIn(trimmed)) return true
        val reqHost = runCatching { URI(trimmed).host?.lowercase(Locale.US) }.getOrNull().orEmpty()
        val normalizedBaseHost = baseSiteHost?.lowercase(Locale.US)?.removePrefix("www.")
        val normalizedReqHost = reqHost.removePrefix("www.")
        val isSourceHost = !normalizedBaseHost.isNullOrBlank() &&
            (normalizedReqHost == normalizedBaseHost || normalizedReqHost.endsWith(".$normalizedBaseHost"))
        // Probe extensionless CDN / stream endpoints on external hosts
        return reqHost.isNotEmpty() &&
            !reqHost.contains("lk21") &&
            !isSourceHost &&
            reqHost != pageHost?.lowercase(Locale.US)
    }

    private val htmlMediaUrlRegex = Regex(
        """https?://[^\s"'<>\\)]+\.(?:m3u8|mpd|mp4|mkv|webm|flv|mov|ism|isml)(?:\?[^\s"'<>\\)]*)?""",
        RegexOption.IGNORE_CASE
    )
    private val htmlSubUrlRegex = Regex(
        """https?://[^\s"'<>\\)]+\.(?:vtt|srt|ass|ssa)(?:\?[^\s"'<>\\)]*)?""",
        RegexOption.IGNORE_CASE
    )
    private val htmlIframeRegex = Regex(
        """<iframe\b[^>]*?\b(?:src|data-src|data-lazy-src|data-embed)=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val htmlServerAttrRegex = Regex(
        """<(?:a|button|li|option|span|div)\b[^>]*?\b(?:data-url|data-src|data-href|data-link|data-iframe|data-player|data-video|data-server|data-embed|value)=["']([^"']+)["'][^>]*>([\s\S]*?)</(?:a|button|li|option|span|div)>""",
        RegexOption.IGNORE_CASE
    )
    private val htmlAnchorServerRegex = Regex(
        """<a\b([^>]*\bhref=["']([^"']+)["'][^>]*)>([\s\S]*?)</a>""",
        RegexOption.IGNORE_CASE
    )
    private val htmlOnclickServerRegex = Regex(
        """<(?:a|button|li|span|div)\b[^>]*\bonclick=["'][^"']*?(https?://[^"'\s)]+|/(?:embed|player|iframe|watch|stream)[^"'\s)]*)[^"']*["'][^>]*>([\s\S]*?)</(?:a|button|li|span|div)>""",
        RegexOption.IGNORE_CASE
    )
    private val htmlEmbedLinkRegex = Regex(
        """https?://[^\s"'<>\\]*(?:playeriframe|turbovip|turkvip|filemoon|vidhide|streamwish|hydrax|dood|rpmshare|upns|short\.ink|emturbo|smoothpre|cast|p2p)[^\s"'<>\\]*""",
        RegexOption.IGNORE_CASE
    )
    private val nonMovieEmbedRegex = Regex(
        """(challenges\.cloudflare|facebook|twitter|instagram|whatsapp|t\.me|googletagmanager|google-analytics|recaptcha|youtube\.com|youtu\.be|vimeo\.com|disqus\.com|gravatar\.com|wp-json|oembed|doubleclick|googlesyndication)""",
        RegexOption.IGNORE_CASE
    )

    fun inferServerName(url: String, fallbackIndex: Int): String {
        val lower = url.lowercase(Locale.US)
        val queryProvider = Regex("""(?:[?&](?:sv|server|provider|mirror|p)=)([a-z0-9_-]{2,24})""", RegexOption.IGNORE_CASE)
            .find(lower)?.groupValues?.getOrNull(1)
        if (!queryProvider.isNullOrBlank()) {
            return queryProvider.uppercase(Locale.US)
        }
        val known = listOf(
            "turbovip" to "TURBOVIP",
            "turkvip" to "TURKVIP",
            "hydrax" to "HYDRAX",
            "filemoon" to "FILEMOON",
            "vidhide" to "VIDHIDE",
            "streamwish" to "STREAMWISH",
            "emturbo" to "EMTURBO",
            "smoothpre" to "SMOOTHPRE",
            "rpmshare" to "RPMSHARE",
            "upns" to "UPNS",
            "dood" to "DOODSTREAM",
            "streamtape" to "STREAMTAPE",
            "mixdrop" to "MIXDROP",
            "voe.sx" to "VOE",
            "fembed" to "FEMBED",
            "p2p" to "P2P",
            "cast" to "CAST",
            "playeriframe" to "Player LK21"
        )
        known.firstOrNull { (key, _) -> lower.contains(key) }?.let { return it.second }
        val host = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
            .removePrefix("www.")
            .substringBefore('.')
            .trim()
        return if (host.length in 2..18) host.uppercase(Locale.US) else "Server $fallbackIndex"
    }

    internal fun extractFromHtml(html: String, pageUrl: String): ExtractedJsStreams {
        val cleanedHtml = html
            .replace("\\/", "/")
            .replace("&amp;", "&")
            .replace("&#038;", "&")

        val origin = runCatching {
            val uri = URI(pageUrl)
            "${uri.scheme}://${uri.authority}"
        }.getOrElse { "" }

        fun resolve(raw: String): String {
            val u = raw.trim()
            return when {
                u.isEmpty() || u == "about:blank" || u.startsWith("data:") || u.startsWith("javascript:") || u.startsWith("blob:") -> ""
                u.startsWith("//") -> "https:$u"
                u.startsWith("/") && origin.isNotEmpty() -> "$origin$u"
                u.startsWith("http") -> u
                else -> ""
            }
        }

        val streams = htmlMediaUrlRegex.findAll(cleanedHtml)
            .map { it.value }
            .filter { isDirectMediaUrl(it) && !Lk21AdBlocker.isSpamOrAdContent(null, it) }
            .distinct()
            .sortedBy { streamPriority(it) }
            .take(10)
            .toList()

        val subs = htmlSubUrlRegex.findAll(cleanedHtml)
            .map { it.value }
            .filter { isSubtitleUrl(it) }
            .distinct()
            .take(6)
            .map { SubtitleTrack(url = it, label = "Subtitle", mimeType = inferSubtitleMimeType(it)) }
            .toList()

        val iframes = htmlIframeRegex.findAll(cleanedHtml)
            .map { resolve(it.groupValues[1]) }
            .filter {
                it.startsWith("http") &&
                    !Lk21AdBlocker.isSpamOrAdContent(null, it) &&
                    !nonMovieEmbedRegex.containsMatchIn(it)
            }
            .distinct()
            .take(6)
            .toList()

        val servers = mutableListOf<StreamServer>()
        val serverSeen = linkedSetOf<String>()
        fun addSrv(name: String, raw: String) {
            val full = resolve(raw)
            if (full.isBlank() || Lk21AdBlocker.isSpamOrAdContent(name, full)) return
            if (nonMovieEmbedRegex.containsMatchIn(full)) return
            if (Regex("""\.(jpg|jpeg|png|gif|webp|svg|ico|css|js)(\?|$|#)""", RegexOption.IGNORE_CASE).containsMatchIn(full)) return
            if (serverSeen.add(full)) {
                val clean = name.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                val label = clean.takeIf { it.isNotBlank() && it.length <= 30 }
                    ?: inferServerName(full, servers.size + 1)
                servers.add(
                    StreamServer(
                        name = label,
                        url = full,
                        quality = "HD"
                    )
                )
            }
        }

        htmlServerAttrRegex.findAll(cleanedHtml).forEach { m ->
            val u = m.groupValues[1]
            if (u.startsWith("http") || u.startsWith("//") || u.startsWith("/embed") || u.startsWith("/player") || u.startsWith("/iframe")) {
                addSrv(m.groupValues[2], u)
            }
        }
        htmlAnchorServerRegex.findAll(cleanedHtml).forEach { m ->
            val attrs = m.groupValues[1]
            val href = m.groupValues[2]
            val label = m.groupValues[3]
            val isServerTarget = attrs.contains("target=\"iframe\"", ignoreCase = true) ||
                attrs.contains("target='iframe'", ignoreCase = true) ||
                attrs.contains("target=\"player\"", ignoreCase = true) ||
                attrs.contains("target='player'", ignoreCase = true)
            val isEmbedHref = htmlEmbedLinkRegex.containsMatchIn(href) ||
                Regex("""/(embed|player|iframe)\b|[?&](?:sv|server|mirror|provider)=""", RegexOption.IGNORE_CASE).containsMatchIn(href)
            if ((isServerTarget || isEmbedHref) && (href.startsWith("http") || href.startsWith("//") || href.startsWith("/"))) {
                addSrv(label, href)
            }
        }
        htmlOnclickServerRegex.findAll(cleanedHtml).forEach { m ->
            addSrv(m.groupValues[2], m.groupValues[1])
        }
        iframes.forEach { iframeUrl ->
            addSrv(inferServerName(iframeUrl, servers.size + 1), iframeUrl)
        }
        htmlEmbedLinkRegex.findAll(cleanedHtml).take(12).forEach { m ->
            addSrv(inferServerName(m.value, servers.size + 1), m.value)
        }

        return ExtractedJsStreams(
            streams = streams,
            subtitles = subs,
            iframes = iframes,
            servers = servers.take(12)
        )
    }

    suspend fun fastExtractViaOkHttp(
        client: OkHttpClient,
        startUrl: String,
        refererUrl: String,
        userAgent: String,
        blockedUrls: Set<String> = emptySet()
    ): FastOkHttpExtractResult = withContext(Dispatchers.IO) {
        val discoveredServers = mutableListOf<StreamServer>()
        val discoveredSubs = mutableListOf<SubtitleTrack>()
        var currentUrl = startUrl
        var currentRef = refererUrl

        for (hop in 0 until 2) {
            val headers = buildHeadersForStream(currentUrl, currentRef, userAgent)
            val reqBuilder = Request.Builder().url(currentUrl).get()
            headers.forEach { (k, v) -> if (v.isNotBlank()) reqBuilder.header(k, v) }

            val hopResult = runCatching {
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) return@use null
                    val finalUrl = resp.request.url.toString()
                    val ct = resp.header("Content-Type")?.lowercase(Locale.US).orEmpty()

                    // Direct video or playlist response on the URL itself
                    val directMime = when {
                        ct.contains("mpegurl") || ct.contains("x-mpegurl") -> MimeTypes.APPLICATION_M3U8 to "HLS"
                        ct.contains("dash+xml") -> MimeTypes.APPLICATION_MPD to "DASH"
                        ct.contains("video/mp4") -> MimeTypes.VIDEO_MP4 to "MP4"
                        ct.contains("video/webm") -> MimeTypes.VIDEO_WEBM to "WebM"
                        ct.contains("video/x-matroska") || ct.contains("matroska") -> MimeTypes.VIDEO_MATROSKA to "MKV"
                        ct.contains("video/mp2t") -> MimeTypes.VIDEO_MP2T to "MPEG-TS"
                        ct.startsWith("video/") -> ct.substringBefore(';') to "VIDEO"
                        else -> null
                    }
                    if (directMime != null && !blockedUrls.contains(finalUrl)) {
                        return@withContext FastOkHttpExtractResult(
                            resolvedStream = buildResolvedStream(
                                streamUrl = finalUrl,
                                refererUrl = currentRef,
                                userAgent = userAgent,
                                subtitles = discoveredSubs.distinctBy { it.url },
                                forcedMimeAndLabel = directMime
                            ),
                            discoveredServers = discoveredServers.distinctBy { it.url },
                            subtitles = discoveredSubs.distinctBy { it.url }
                        )
                    }

                    val body = resp.body?.string().orEmpty()
                    if (body.trimStart().startsWith("#EXTM3U") && !blockedUrls.contains(finalUrl)) {
                        return@withContext FastOkHttpExtractResult(
                            resolvedStream = buildResolvedStream(
                                streamUrl = finalUrl,
                                refererUrl = currentRef,
                                userAgent = userAgent,
                                subtitles = discoveredSubs.distinctBy { it.url },
                                forcedMimeAndLabel = MimeTypes.APPLICATION_M3U8 to "HLS"
                            ),
                            discoveredServers = discoveredServers.distinctBy { it.url },
                            subtitles = discoveredSubs.distinctBy { it.url }
                        )
                    }

                    finalUrl to extractFromHtml(body, finalUrl)
                }
            }.getOrNull() ?: break

            val (resolvedPageUrl, parsed) = hopResult
            discoveredServers.addAll(parsed.servers)
            discoveredSubs.addAll(parsed.subtitles)

            val directStream = parsed.streams.firstOrNull { !blockedUrls.contains(it) }
            if (directStream != null) {
                return@withContext FastOkHttpExtractResult(
                    resolvedStream = buildResolvedStream(
                        streamUrl = directStream,
                        refererUrl = resolvedPageUrl,
                        userAgent = userAgent,
                        subtitles = discoveredSubs.distinctBy { it.url }
                    ),
                    discoveredServers = discoveredServers.distinctBy { it.url },
                    subtitles = discoveredSubs.distinctBy { it.url }
                )
            }

            val nextTarget = parsed.iframes.firstOrNull { it != resolvedPageUrl }
                ?: parsed.servers.map { it.url }.firstOrNull { it != resolvedPageUrl && it != startUrl }
            if (nextTarget == null) {
                return@withContext FastOkHttpExtractResult(
                    discoveredServers = discoveredServers.distinctBy { it.url },
                    subtitles = discoveredSubs.distinctBy { it.url },
                    nextEmbedUrl = resolvedPageUrl.takeIf { it != startUrl },
                    finalRefererUrl = currentRef
                )
            }
            currentRef = resolvedPageUrl
            currentUrl = nextTarget
        }

        FastOkHttpExtractResult(
            discoveredServers = discoveredServers.distinctBy { it.url },
            subtitles = discoveredSubs.distinctBy { it.url },
            nextEmbedUrl = currentUrl.takeIf { it != startUrl },
            finalRefererUrl = currentRef
        )
    }

    suspend fun probeMediaContentType(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String>
    ): Pair<String?, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-511")
                .get()
            headers.forEach { (k, v) ->
                if (v.isNotBlank()) reqBuilder.header(k, v)
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@use null
                val contentType = resp.header("Content-Type")?.lowercase(Locale.US).orEmpty()
                val bodyPreview = runCatching { resp.body?.string()?.take(256).orEmpty() }.getOrDefault("")
                when {
                    contentType.contains("mpegurl") || contentType.contains("x-mpegurl") || bodyPreview.trimStart().startsWith("#EXTM3U") ->
                        MimeTypes.APPLICATION_M3U8 to "HLS"
                    contentType.contains("dash+xml") || bodyPreview.contains("<MPD") ->
                        MimeTypes.APPLICATION_MPD to "DASH"
                    contentType.contains("video/mp4") -> MimeTypes.VIDEO_MP4 to "MP4"
                    contentType.contains("video/webm") -> MimeTypes.VIDEO_WEBM to "WebM"
                    contentType.contains("video/x-matroska") || contentType.contains("matroska") ->
                        MimeTypes.VIDEO_MATROSKA to "MKV"
                    contentType.contains("video/mp2t") -> MimeTypes.VIDEO_MP2T to "MPEG-TS"
                    contentType.contains("video/x-flv") -> MimeTypes.VIDEO_FLV to "FLV"
                    contentType.startsWith("video/") -> contentType.substringBefore(';') to "VIDEO"
                    else -> null
                }
            }
        }.getOrNull()
    }

    fun isSubtitleUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (trimmed.startsWith("blob:", ignoreCase = true) || trimmed.startsWith("data:", ignoreCase = true)) {
            return false
        }
        return subtitleExtRegex.containsMatchIn(trimmed)
    }

    fun inferMimeTypeAndLabel(url: String): Pair<String?, String> {
        val lower = url.lowercase(Locale.US)
        return when {
            lower.startsWith("rtsp://") -> MimeTypes.APPLICATION_RTSP to "RTSP"
            lower.contains(".m3u8") || lower.contains("master.txt") || lower.contains("chunklist") || lower.contains("/hls/") ->
                MimeTypes.APPLICATION_M3U8 to "HLS"
            lower.contains(".mpd") || lower.contains("manifest.mpd") || lower.contains("/dash/") ->
                MimeTypes.APPLICATION_MPD to "DASH"
            lower.contains(".ism") || lower.contains(".isml") ->
                MimeTypes.APPLICATION_SS to "SmoothStreaming"
            lower.contains(".mkv") -> MimeTypes.VIDEO_MATROSKA to "MKV"
            lower.contains(".webm") -> MimeTypes.VIDEO_WEBM to "WebM"
            lower.contains(".mp4") || lower.contains(".m4v") -> MimeTypes.VIDEO_MP4 to "MP4"
            lower.contains(".mov") -> MimeTypes.VIDEO_MP4 to "MOV"
            lower.contains(".ts") || lower.contains(".m2ts") -> MimeTypes.VIDEO_MP2T to "MPEG-TS"
            lower.contains(".flv") -> MimeTypes.VIDEO_FLV to "FLV"
            lower.contains(".avi") -> MimeTypes.VIDEO_AVI to "AVI"
            lower.contains(".3gp") -> MimeTypes.VIDEO_H263 to "3GP"
            lower.contains(".ogv") || lower.contains(".ogg") -> MimeTypes.VIDEO_OGG to "OGG"
            lower.contains("videoplayback") -> null to "STREAM"
            else -> null to "AUTO"
        }
    }

    fun streamPriority(url: String): Int {
        val lower = url.lowercase(Locale.US)
        return when {
            lower.contains("master.m3u8") || lower.contains("master.txt") -> 0
            lower.contains(".m3u8") -> 1
            lower.contains(".mpd") -> 2
            lower.contains(".mp4") || lower.contains(".mkv") || lower.contains(".webm") -> 3
            else -> 4
        }
    }

    fun inferSubtitleMimeType(url: String): String {
        val lower = url.lowercase(Locale.US)
        return when {
            lower.contains(".srt") -> MimeTypes.APPLICATION_SUBRIP
            lower.contains(".ass") || lower.contains(".ssa") -> MimeTypes.TEXT_SSA
            lower.contains(".ttml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.TEXT_VTT
        }
    }

    fun buildHeadersForStream(
        streamUrl: String,
        refererUrl: String,
        userAgent: String
    ): Map<String, String> {
        val headers = linkedMapOf<String, String>()
        if (userAgent.isNotBlank()) {
            headers["User-Agent"] = userAgent
        }
        val effectiveReferer = refererUrl.takeIf { it.startsWith("http") }
        if (effectiveReferer != null) {
            headers["Referer"] = effectiveReferer
            runCatching {
                val parsed = URI(effectiveReferer)
                if (!parsed.scheme.isNullOrBlank() && !parsed.authority.isNullOrBlank()) {
                    headers["Origin"] = "${parsed.scheme}://${parsed.authority}"
                }
            }
        }
        val cookie = runCatching {
            val cm = CookieManager.getInstance()
            val c1 = cm.getCookie(streamUrl)
            val c2 = effectiveReferer?.let { cm.getCookie(it) }
            when {
                !c1.isNullOrBlank() -> c1
                !c2.isNullOrBlank() -> c2
                else -> null
            }
        }.getOrNull()
        if (!cookie.isNullOrBlank()) {
            headers["Cookie"] = cookie
        }
        return headers
    }

    fun buildResolvedStream(
        streamUrl: String,
        refererUrl: String,
        userAgent: String,
        subtitles: List<SubtitleTrack> = emptyList(),
        forcedMimeAndLabel: Pair<String?, String>? = null
    ): ResolvedVideoStream {
        val (mimeType, formatLabel) = forcedMimeAndLabel ?: inferMimeTypeAndLabel(streamUrl)
        return ResolvedVideoStream(
            url = streamUrl,
            mimeType = mimeType,
            formatLabel = formatLabel,
            headers = buildHeadersForStream(streamUrl, refererUrl, userAgent),
            subtitles = subtitles.distinctBy { it.url }
        )
    }

    fun parseExtractedJson(raw: String?): ExtractedJsStreams {
        if (raw.isNullOrBlank() || raw == "null") {
            return ExtractedJsStreams(emptyList(), emptyList(), emptyList(), emptyList())
        }
        val firstParsed = runCatching { MiniJsonReader(raw.trim()).readValue() }.getOrNull()
        val rootObj = when (firstParsed) {
            is String -> runCatching { MiniJsonReader(firstParsed.trim()).readValue() as? Map<*, *> }.getOrNull()
            is Map<*, *> -> firstParsed
            else -> null
        } ?: return ExtractedJsStreams(emptyList(), emptyList(), emptyList(), emptyList())

        return runCatching {
            val streamsList = (rootObj["streams"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?.filter { isDirectMediaUrl(it) }
                ?.distinct()
                ?.sortedBy { streamPriority(it) }
                .orEmpty()

            val subsList = (rootObj["subs"] as? List<*>)
                ?.mapNotNull { entry ->
                    val subMap = entry as? Map<*, *> ?: return@mapNotNull null
                    val u = subMap["url"] as? String ?: return@mapNotNull null
                    if (!isSubtitleUrl(u)) return@mapNotNull null
                    val label = (subMap["label"] as? String)?.takeIf { it.isNotBlank() } ?: "Subtitle"
                    SubtitleTrack(
                        url = u,
                        label = label,
                        mimeType = inferSubtitleMimeType(u)
                    )
                }
                ?.distinctBy { it.url }
                .orEmpty()

            val iframesList = (rootObj["iframes"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?.filter { it.startsWith("http") && !Lk21AdBlocker.isAdRequest(it) }
                ?.distinct()
                .orEmpty()

            val serversList = (rootObj["servers"] as? List<*>)
                ?.mapIndexedNotNull { idx, entry ->
                    val srvMap = entry as? Map<*, *> ?: return@mapIndexedNotNull null
                    val url = srvMap["url"] as? String ?: return@mapIndexedNotNull null
                    if (!url.startsWith("http") || Lk21AdBlocker.isAdRequest(url)) return@mapIndexedNotNull null
                    val name = (srvMap["name"] as? String)?.takeIf { it.isNotBlank() } ?: "Server ${idx + 1}"
                    StreamServer(name = name, url = url, quality = "HD")
                }
                ?.distinctBy { it.url }
                .orEmpty()

            ExtractedJsStreams(
                streams = streamsList,
                subtitles = subsList,
                iframes = iframesList,
                servers = serversList,
                hasBlobVideo = rootObj["hasBlobVideo"] as? Boolean ?: false
            )
        }.getOrElse {
            ExtractedJsStreams(emptyList(), emptyList(), emptyList(), emptyList(), false)
        }
    }

    fun parseAutoPlayState(raw: String?): Pair<Boolean, Boolean> {
        if (raw.isNullOrBlank() || raw == "null") return false to false
        val firstParsed = runCatching { MiniJsonReader(raw.trim()).readValue() }.getOrNull()
        val rootObj = when (firstParsed) {
            is String -> runCatching { MiniJsonReader(firstParsed.trim()).readValue() as? Map<*, *> }.getOrNull()
            is Map<*, *> -> firstParsed
            else -> null
        } ?: return false to false
        val playing = rootObj["playing"] as? Boolean ?: false
        val hasVideo = rootObj["hasVideo"] as? Boolean ?: false
        return playing to hasVideo
    }

    private class MiniJsonReader(private val input: String) {
        private var pos = 0

        fun readValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) return null
            return when (val ch = input[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", null)
                '-', in '0'..'9' -> readNumber()
                else -> error("Unexpected token '$ch' at $pos")
            }
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == '}') {
                pos++
                return map
            }
            while (pos < input.length) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                if (pos < input.length && input[pos] == ':') pos++
                val value = readValue()
                map[key] = value
                skipWhitespace()
                if (pos < input.length && input[pos] == ',') {
                    pos++
                } else {
                    if (pos < input.length && input[pos] == '}') pos++
                    break
                }
            }
            return map
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == ']') {
                pos++
                return list
            }
            while (pos < input.length) {
                list.add(readValue())
                skipWhitespace()
                if (pos < input.length && input[pos] == ',') {
                    pos++
                } else {
                    if (pos < input.length && input[pos] == ']') pos++
                    break
                }
            }
            return list
        }

        private fun readString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) break
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 <= input.length) {
                                    val hex = input.substring(pos, pos + 4)
                                    pos += 4
                                    hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun readLiteral(expected: String, result: Any?): Any? {
            if (input.startsWith(expected, pos)) {
                pos += expected.length
                return result
            }
            error("Invalid literal at $pos")
        }

        private fun readNumber(): Double {
            val start = pos
            if (input[pos] == '-') pos++
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.' || input[pos] == 'e' || input[pos] == 'E' || input[pos] == '+' || input[pos] == '-')) {
                pos++
            }
            return input.substring(start, pos).toDoubleOrNull() ?: 0.0
        }
    }
}
