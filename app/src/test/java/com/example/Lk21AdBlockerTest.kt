package com.example

import com.example.data.Lk21AdBlocker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Lk21AdBlockerTest {

    @Test
    fun adBlockerBlocksPopupDomains() {
        assertTrue(Lk21AdBlocker.isAdRequest("https://popads.net/click"))
        assertTrue(Lk21AdBlocker.isAdRequest("https://promo-slot-gacor.example/"))
        assertTrue(Lk21AdBlocker.isAdRequest("https://whos.amung.us/swidget/abc"))
        assertTrue(Lk21AdBlocker.isAdRequest("https://www.googletagmanager.com/gtag/js"))
        assertFalse(Lk21AdBlocker.isAdRequest("https://tv13.lk21official.cc/movie-1/"))
        assertFalse(Lk21AdBlocker.isAdRequest("https://playeriframe.shop/iframe.php?url=abc"))
    }

    @Test
    fun blocksGuitarChordAndLyricSpam() {
        assertTrue(
            Lk21AdBlocker.isSpamOrAdContent(
                "Complete and accurate guitar chord and lyric",
                "https://chordtela.example.com/song"
            )
        )
        assertTrue(
            Lk21AdBlocker.isSpamOrAdContent(
                "Complete and accurate guitar chord and lyric",
                "https://tv13.lk21official.cc/promo/"
            )
        )
        assertFalse(
            Lk21AdBlocker.isSpamOrAdContent(
                "Avengers: Endgame",
                "https://tv13.lk21official.cc/avengers-endgame/"
            )
        )
    }

    @Test
    fun blocksExternalNonPlayerRedirectsInPlayer() {
        val base = "https://tv13.lk21official.cc/"
        val player = "https://playeriframe.shop/iframe.php?url=xyz"

        assertTrue(Lk21AdBlocker.isAllowedInPlayerNavigation("https://playeriframe.shop/iframe.php?url=abc", player, base))
        assertTrue(Lk21AdBlocker.isAllowedInPlayerNavigation("https://turbovip.xyz/embed/123", player, base))
        assertTrue(Lk21AdBlocker.isAllowedInPlayerNavigation("https://cdn.example.net/master.m3u8", player, base))
        assertTrue(Lk21AdBlocker.isAllowedInPlayerNavigation("https://kotakajaib.me/v/xyz123", player, base))
        assertTrue(Lk21AdBlocker.isAllowedInPlayerNavigation("https://tv13.lk21official.cc/film-1/", "http://tv13.lk21official.cc/film-1", base))
        assertFalse(Lk21AdBlocker.isAllowedInPlayerNavigation("https://random-ad-blog.com/guitar-chord", player, base))
        assertFalse(Lk21AdBlocker.isAllowedInPlayerNavigation("https://shopee.co.id/promo", player, base))
        assertFalse(Lk21AdBlocker.isAllowedInPlayerNavigation("https://tv13.lk21official.cc/genre/action/", "https://tv13.lk21official.cc/film-1/", base))
        assertFalse(Lk21AdBlocker.isAllowedInPlayerNavigation("intent://open#Intent;end", player, base))
        assertTrue(Lk21AdBlocker.isAllowedInPlayerNavigation("https://challenges.cloudflare.com/cdn-cgi/challenge-platform/h/b/turnstile/if/ov2/av0/rcv0", player, base))
    }

    @Test
    fun allowsCloudflareAndExcludesWebModeDestination() {
        val base = "https://tv13.lk21official.cc/"
        assertFalse(Lk21AdBlocker.isAdRequest("https://challenges.cloudflare.com/turnstile/v0/api.js"))
        assertTrue(Lk21AdBlocker.shouldAllowNavigation("https://challenges.cloudflare.com/turnstile/v0/api.js", base))
        assertFalse(com.example.model.RemoteDestination.entries.any { it.name.contains("PORTAL", ignoreCase = true) })
    }

    @Test
    fun followsCustomSourceSiteAddressForPlaybackServers() {
        val customBase = "https://sumberbaru.example.org/"
        val detailPage = "https://sumberbaru.example.org/nonton-film-baru/"
        assertTrue(Lk21AdBlocker.isAllowedInPlayerNavigation("https://sumberbaru.example.org/play/123", detailPage, customBase))
        assertTrue(Lk21AdBlocker.isAllowedInPlayerNavigation("https://sumberbaru.example.org/nonton-film-baru/?sv=turbovip", detailPage, customBase))
        assertFalse(Lk21AdBlocker.isAllowedInPlayerNavigation("https://sumberbaru.example.org/genre/action/", detailPage, customBase))
        assertFalse(com.example.data.Lk21StreamExtractor.shouldProbeContentType("https://sumberbaru.example.org/halaman-lain/", null, "sumberbaru.example.org"))
    }
}
