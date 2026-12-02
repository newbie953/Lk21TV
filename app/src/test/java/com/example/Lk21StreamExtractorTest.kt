package com.example

import androidx.media3.common.MimeTypes
import com.example.data.Lk21StreamExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Lk21StreamExtractorTest {

    @Test
    fun detectsAllSupportedVideoFormats() {
        val mediaUrls = listOf(
            "https://cdn.example.com/hls/movie/master.m3u8?token=abc",
            "https://cdn.example.com/dash/manifest.mpd",
            "https://cdn.example.com/files/film_2025.mp4",
            "https://cdn.example.com/files/film_2025.mkv",
            "https://cdn.example.com/files/film_2025.webm",
            "https://cdn.example.com/files/live_channel.ts",
            "https://cdn.example.com/files/legacy.flv",
            "https://cdn.example.com/files/clip.mov",
            "https://cdn.example.com/files/archive.avi",
            "https://cdn.example.com/smooth/video.ism/Manifest",
            "rtsp://stream.example.com:554/live/channel1"
        )

        mediaUrls.forEach { url ->
            assertTrue("Expected direct media URL to be accepted: $url", Lk21StreamExtractor.isDirectMediaUrl(url))
        }
    }

    @Test
    fun rejectsHtmlAdsImagesBlobAndHlsSegments() {
        val nonMedia = listOf(
            "blob:https://tv13.lk21official.cc/12345678",
            "data:video/mp4;base64,AAAA",
            "https://tv13.lk21official.cc/film-terbaru.html",
            "https://cdn.example.com/assets/poster.jpg",
            "https://cdn.example.com/assets/player.js",
            "https://doubleclick.net/pixel.mp4",
            "https://cdn.example.com/hls/seg-1.ts",
            "https://cdn.example.com/hls/chunk_004.ts",
            "https://cdn.example.com/hls/movie_0012.ts"
        )

        nonMedia.forEach { url ->
            assertFalse("Expected non-media, segment, or ad URL to be rejected: $url", Lk21StreamExtractor.isDirectMediaUrl(url))
        }
    }

    @Test
    fun infersCorrectMimeTypesAndLabels() {
        assertEquals(
            MimeTypes.APPLICATION_M3U8 to "HLS",
            Lk21StreamExtractor.inferMimeTypeAndLabel("https://cdn.site/video/master.m3u8")
        )
        assertEquals(
            MimeTypes.APPLICATION_MPD to "DASH",
            Lk21StreamExtractor.inferMimeTypeAndLabel("https://cdn.site/video/stream.mpd")
        )
        assertEquals(
            MimeTypes.VIDEO_MATROSKA to "MKV",
            Lk21StreamExtractor.inferMimeTypeAndLabel("https://cdn.site/video/movie.mkv")
        )
        assertEquals(
            MimeTypes.VIDEO_WEBM to "WebM",
            Lk21StreamExtractor.inferMimeTypeAndLabel("https://cdn.site/video/movie.webm")
        )
        assertEquals(
            MimeTypes.VIDEO_MP4 to "MP4",
            Lk21StreamExtractor.inferMimeTypeAndLabel("https://cdn.site/video/movie.mp4?hd=1")
        )
        assertEquals(
            MimeTypes.VIDEO_FLV to "FLV",
            Lk21StreamExtractor.inferMimeTypeAndLabel("https://cdn.site/video/movie.flv")
        )
        assertEquals(
            MimeTypes.APPLICATION_RTSP to "RTSP",
            Lk21StreamExtractor.inferMimeTypeAndLabel("rtsp://example.com/live")
        )
    }

    @Test
    fun detectsAndInfersSubtitles() {
        assertTrue(Lk21StreamExtractor.isSubtitleUrl("https://cdn.site/sub/id.vtt"))
        assertTrue(Lk21StreamExtractor.isSubtitleUrl("https://cdn.site/sub/id.srt?v=2"))
        assertTrue(Lk21StreamExtractor.isSubtitleUrl("https://cdn.site/sub/id.ass"))
        assertEquals(MimeTypes.TEXT_VTT, Lk21StreamExtractor.inferSubtitleMimeType("https://cdn.site/sub/id.vtt"))
        assertEquals(MimeTypes.APPLICATION_SUBRIP, Lk21StreamExtractor.inferSubtitleMimeType("https://cdn.site/sub/id.srt"))
        assertEquals(MimeTypes.TEXT_SSA, Lk21StreamExtractor.inferSubtitleMimeType("https://cdn.site/sub/id.ass"))
    }

    @Test
    fun parsesJsStreamsAndLk21Servers() {
        val raw = """
            {
              "streams": [
                "https://cdn.site/video.mp4",
                "https://cdn.site/hls/master.m3u8"
              ],
              "subs": [
                {"url": "https://cdn.site/id.vtt", "label": "Indonesia"}
              ],
              "iframes": ["https://playeriframe.shop/iframe.php?url=abc"],
              "servers": [
                {"name": "TURBOVIP", "url": "https://playeriframe.shop/iframe.php?url=abc&sv=turbovip"},
                {"name": "P2P", "url": "https://playeriframe.shop/iframe.php?url=abc&sv=p2p"}
              ]
            }
        """.trimIndent()
        val parsed = Lk21StreamExtractor.parseExtractedJson(raw)
        assertEquals("https://cdn.site/hls/master.m3u8", parsed.streams.first())
        assertEquals(1, parsed.subtitles.size)
        assertEquals(1, parsed.iframes.size)
        assertEquals(2, parsed.servers.size)
        assertEquals("TURBOVIP", parsed.servers[0].name)
        assertEquals("P2P", parsed.servers[1].name)
    }

    @Test
    fun extractsStreamsIframesAndServersFromHtml() {
        val html = """
            <html>
              <body>
                <div id="loadProviders">
                  <a data-url="https://playeriframe.shop/iframe.php?url=xyz&sv=turbovip">TURBOVIP</a>
                </div>
                <iframe src="https://playeriframe.shop/iframe.php?url=xyz"></iframe>
                <script>
                  var file = "https:\/\/cdn.site\/hls\/master.m3u8?token=fast";
                  var sub = "https://cdn.site/subs/indo.vtt";
                </script>
              </body>
            </html>
        """.trimIndent()
        val parsed = Lk21StreamExtractor.extractFromHtml(html, "https://tv13.lk21official.cc/film-1/")
        assertEquals("https://cdn.site/hls/master.m3u8?token=fast", parsed.streams.first())
        assertEquals("https://cdn.site/subs/indo.vtt", parsed.subtitles.first().url)
        assertEquals("https://playeriframe.shop/iframe.php?url=xyz", parsed.iframes.first())
        assertEquals("TURBOVIP", parsed.servers.first().name)
    }

    @Test
    fun parsesAutoPlayStateFromWebViewJson() {
        val escapedWebViewJson = "\"{\\\"playing\\\":true,\\\"hasVideo\\\":true,\\\"currentTime\\\":1.25}\""
        assertEquals(true to true, Lk21StreamExtractor.parseAutoPlayState(escapedWebViewJson))

        val unstartedJson = """{"playing":false,"hasVideo":true,"currentTime":0}"""
        assertEquals(false to true, Lk21StreamExtractor.parseAutoPlayState(unstartedJson))

        assertEquals(false to false, Lk21StreamExtractor.parseAutoPlayState("null"))
    }

    @Test
    fun autoDetectsAllMirrorServersAndFiltersTrailers() {
        val html = """
            <html>
              <body>
                <iframe src="https://www.youtube.com/embed/trailer123"></iframe>
                <iframe src="https://www.googletagmanager.com/ns.html?id=GTM-123"></iframe>
                <div id="loadProviders">
                  <a href="https://playeriframe.shop/iframe.php?url=abc&sv=turbovip" target="iframe">TURBOVIP</a>
                  <a href="https://playeriframe.shop/iframe.php?url=abc&sv=p2p" target="iframe">P2P</a>
                  <button onclick="loadPlayer('https://hydrax.net/watch/xyz99')">HYDRAX</button>
                  <a data-link="https://filemoon.sx/e/demo456"></a>
                </div>
              </body>
            </html>
        """.trimIndent()

        val extracted = Lk21StreamExtractor.extractFromHtml(html, "https://tv13.lk21official.cc/sample-film/")
        val names = extracted.servers.map { it.name }
        val urls = extracted.servers.map { it.url }

        assertTrue(names.contains("TURBOVIP"))
        assertTrue(names.contains("P2P"))
        assertTrue(names.contains("HYDRAX"))
        assertTrue(names.contains("FILEMOON"))
        assertFalse(urls.any { it.contains("youtube.com") || it.contains("googletagmanager") })
        assertEquals("TURBOVIP", Lk21StreamExtractor.inferServerName("https://playeriframe.shop/iframe.php?url=abc&sv=turbovip", 1))
    }
}
