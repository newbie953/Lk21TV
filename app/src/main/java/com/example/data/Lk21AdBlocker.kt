package com.example.data

import android.net.Uri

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
        "notifpush"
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

    fun shouldAllowNavigation(targetUrl: String?, baseSiteUrl: String): Boolean {
        if (targetUrl.isNullOrBlank()) return false
        val lower = targetUrl.lowercase()
        if (lower.startsWith("about:blank") || lower.startsWith("blob:") || lower.startsWith("data:")) {
            return true
        }
        if (isAdRequest(lower)) return false

        val baseHost = runCatching { Uri.parse(baseSiteUrl).host?.lowercase().orEmpty() }.getOrDefault("")
        val targetHost = runCatching { Uri.parse(lower).host?.lowercase().orEmpty() }.getOrDefault("")
        if (targetHost.isEmpty()) return true
        if (baseHost.isNotEmpty() && (targetHost == baseHost || targetHost.endsWith(".$baseHost"))) {
            return true
        }
        return allowedHostKeywords.any { targetHost.contains(it) }
    }
}
