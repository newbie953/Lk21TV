package com.example.data

import java.net.URI

object Lk21AdBlocker {

    private val blockedSubstrings = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google",
        "popads.net",
        "popcash.net",
        "propellerads",
        "adsterra",
        "exoclick",
        "juicyads",
        "trafficjunky",
        "clickadu",
        "hilltopads",
        "monetag",
        "onclickalgo",
        "acscdn",
        "bet365",
        "sbobet",
        "slot-gacor",
        "slotgacor",
        "slot88",
        "gacor",
        "casino",
        "judionline",
        "togel",
        "histats.com",
        "whos.amung.us",
        "amung.us",
        "google-analytics.com",
        "googletagmanager.com",
        "cloudflareinsights.com",
        "disqus.com",
        "disquscdn.com",
        "dtscout.com",
        "rtmark.net",
        "admaven",
        "clksite",
        "realsrv",
        "tsyndicate",
        "trafficstars",
        "popmyads",
        "bidgear",
        "onclickperformance",
        "yandex.ru/metrika",
        "mc.yandex",
        "outbrain.com",
        "taboola.com",
        "mgid.com",
        "adnxs.com",
        "rubiconproject",
        "pubmatic",
        "criteo",
        "pushance",
        "notifpush",
        "chordtela",
        "chordindonesia",
        "kordindonesia",
        "kordgitar",
        "guitar-chord",
        "guitarchord",
        "chord-and-lyric",
        "chordlyric",
        "ultimate-guitar",
        "azlyrics",
        "liriklagu"
    )

    private val spamTitleKeywords = listOf(
        "complete and accurate guitar chord and lyric",
        "guitar chord and lyric",
        "guitar chord",
        "chord and lyric",
        "kord gitar",
        "lirik lagu",
        "slot gacor",
        "judi online",
        "sbobet",
        "togel"
    )

    private val allowedHostKeywords = listOf(
        "lk21",
        "layarkaca",
        "nontondrama",
        "dunia21",
        "cloudflare",
        "playeriframe",
        "hydrax",
        "fembed",
        "dood",
        "streamtape",
        "filemoon",
        "mixdrop",
        "turbovid",
        "turbovip",
        "turkvip",
        "vidhide",
        "abyss",
        "hglink",
        "p2p",
        "jwplayer",
        "plyr",
        "hls",
        "mp4upload",
        "uqload",
        "voe.sx",
        "streamwish",
        "emturbo",
        "smoothpre",
        "earnvids",
        "lulu",
        "vidguard",
        "rpmshare",
        "upns",
        "short.ink",
        "googleapis",
        "gstatic",
        "jsdelivr",
        "cdnjs",
        "tmdb.org",
        "imdb.com"
    )

    fun isAdRequest(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        if (lower.startsWith("intent:") || lower.startsWith("market:") || lower.startsWith("tel:")) {
            return true
        }
        return blockedSubstrings.any { lower.contains(it) }
    }

    fun isSpamOrAdContent(title: String?, url: String?): Boolean {
        if (isAdRequest(url)) return true
        val lowerTitle = title?.lowercase()?.replace(Regex("\\s+"), " ").orEmpty()
        val lowerUrl = url?.lowercase().orEmpty()
        if (lowerTitle.isNotEmpty() && spamTitleKeywords.any { lowerTitle.contains(it) }) {
            return true
        }
        if (lowerUrl.isNotEmpty() && spamTitleKeywords.any { lowerUrl.contains(it.replace(" ", "")) || lowerUrl.contains(it.replace(" ", "-")) }) {
            return true
        }
        return false
    }

    private val playerEmbedHostKeywords = listOf(
        "playeriframe",
        "hydrax",
        "fembed",
        "dood",
        "streamtape",
        "filemoon",
        "mixdrop",
        "turbovid",
        "turbovip",
        "turkvip",
        "vidhide",
        "abyss",
        "hglink",
        "p2p",
        "jwplayer",
        "plyr",
        "hls",
        "mp4upload",
        "uqload",
        "voe.sx",
        "streamwish",
        "emturbo",
        "smoothpre",
        "earnvids",
        "lulu",
        "vidguard",
        "rpmshare",
        "upns",
        "short.ink",
        "cloudflare"
    )

    private val blockedNonVideoHosts = listOf(
        "shopee.",
        "s.shopee.",
        "shp.ee",
        "tokopedia.",
        "lazada.",
        "bukalapak.",
        "blibli.",
        "tiktok.com",
        "instagram.com",
        "facebook.com",
        "wa.me",
        "whatsapp.com",
        "t.me",
        "telegram.me",
        "play.google.com",
        "apps.apple.com",
        "youtube.com",
        "youtu.be",
        "vimeo.com",
        "ouo.io",
        "bit.ly",
        "tinyurl.com"
    )

    private fun extractHost(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return runCatching { URI(url.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
    }

    fun isAllowedInPlayerNavigation(
        targetUrl: String?,
        currentPlayerUrl: String,
        baseSiteUrl: String
    ): Boolean {
        if (targetUrl.isNullOrBlank()) return false
        val lower = targetUrl.trim().lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (isSpamOrAdContent(null, lower)) return false

        val targetHost = extractHost(lower)
        if (targetHost.isEmpty()) return false
        if (blockedNonVideoHosts.any { targetHost == it.trimEnd('.') || targetHost.contains(it) }) {
            return false
        }

        val currentHost = extractHost(currentPlayerUrl)
        val baseHost = extractHost(baseSiteUrl)

        // Allow direct streaming / embed endpoints
        if (Regex("""\.(m3u8|mpd|mp4|mkv|webm|ts|flv|mov)(\?|$|#)|/(embed|player|iframe|hls|stream|watch|v|e|f|t)/""", RegexOption.IGNORE_CASE).containsMatchIn(lower)) {
            return true
        }

        if (currentHost.isNotEmpty() && (targetHost == currentHost || targetHost.endsWith(".$currentHost"))) {
            // If currently on the configured source site, allow canonical self-navigation, embed/player paths, or server query params
            if (baseHost.isNotEmpty() && (targetHost == baseHost || targetHost.endsWith(".$baseHost"))) {
                val curPath = runCatching { URI(currentPlayerUrl).path?.trimEnd('/').orEmpty() }.getOrDefault("")
                val targetPath = runCatching { URI(lower).path?.trimEnd('/').orEmpty() }.getOrDefault("")
                return (curPath.isNotEmpty() && curPath == targetPath) ||
                    Regex("""/(embed|player|iframe|watch|stream|play|video|v)\b|[?&](?:sv|server|mirror|player|p|url)=""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(lower)
            }
            return true
        }

        if (playerEmbedHostKeywords.any { targetHost.contains(it) }) {
            return true
        }

        // Allow redirects/sub-navigation to external mirror/CDN domains unless flagged above as ad/spam/store/social
        return baseHost.isEmpty() || (targetHost != baseHost && !targetHost.endsWith(".$baseHost"))
    }

    fun shouldAllowNavigation(targetUrl: String?, baseSiteUrl: String): Boolean {
        if (targetUrl.isNullOrBlank()) return false
        val lower = targetUrl.lowercase()
        if (lower.startsWith("about:blank") || lower.startsWith("blob:") || lower.startsWith("data:")) {
            return true
        }
        if (isSpamOrAdContent(null, lower)) return false

        val baseHost = extractHost(baseSiteUrl)
        val targetHost = extractHost(lower)
        if (targetHost.isEmpty()) return true
        if (baseHost.isNotEmpty() && (targetHost == baseHost || targetHost.endsWith(".$baseHost"))) {
            return true
        }
        return allowedHostKeywords.any { targetHost.contains(it) }
    }
}
