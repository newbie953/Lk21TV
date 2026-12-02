package com.example

import com.example.data.Lk21WebScraperEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Lk21CatalogParserTest {

    @Test
    fun parsesDivGridAndArticleMovieCardsRegardlessOfQualityBadgeLink() {
        val html = """
            <html>
              <body>
                <nav>
                  <a href="/genre/action/">Action</a>
                  <a href="/genre/horror/">Horror</a>
                </nav>
                <div class="gallery-grid">
                  <article class="mega-item">
                    <div class="quality"><a href="/quality/hd/">HD</a></div>
                    <a href="/nonton-avatar-2025/">
                      <img data-src="//cdn.example.com/posters/avatar.jpg" alt="Avatar (2025)" />
                    </a>
                    <h2>Avatar (2025)</h2>
                  </article>
                  <div class="mega-item">
                    <a href="https://tv13.lk21official.cc/nonton-inception-2010/">
                      <img src="/img/inception.jpg" alt="Inception (2010)" />
                    </a>
                    <h3>Inception (2010)</h3>
                  </div>
                  <div class="mega-item">
                    <a href="/complete-and-accurate-guitar-chord-and-lyric/">Complete and accurate guitar chord and lyric</a>
                  </div>
                </div>
              </body>
            </html>
        """.trimIndent()

        val parsed = Lk21WebScraperEngine.parseCatalogHtml(html, "https://tv13.lk21official.cc/")
        assertEquals(1, parsed.rows.size)
        val movies = parsed.rows.first().movies
        assertEquals(2, movies.size)
        assertEquals("https://tv13.lk21official.cc/nonton-avatar-2025/", movies[0].detailUrl)
        assertEquals("https://cdn.example.com/posters/avatar.jpg", movies[0].posterUrl)
        assertEquals("https://tv13.lk21official.cc/nonton-inception-2010/", movies[1].detailUrl)
        assertFalse(movies.any { it.title.contains("guitar chord", ignoreCase = true) })
        assertTrue(parsed.genres.any { it.name == "Action" })
        assertTrue(parsed.genres.any { it.name == "Horror" })
    }

    @Test
    fun parsesAnchorWithImageFallbackEvenWhenArticleTagsAreAbsent() {
        val html = """
            <html>
              <body>
                <section class="movies">
                  <a href="/film-alpha-2025/" title="Film Alpha (2025)">
                    <img src="https://cdn.example.com/alpha.jpg" alt="Film Alpha (2025)" />
                  </a>
                  <a href="/film-beta-2025/" title="Film Beta (2025)">
                    <img src="https://cdn.example.com/beta.jpg" alt="Film Beta (2025)" />
                  </a>
                </section>
              </body>
            </html>
        """.trimIndent()

        val parsed = Lk21WebScraperEngine.parseCatalogHtml(html, "https://tv13.lk21official.cc/")
        assertEquals(1, parsed.rows.size)
        assertEquals(2, parsed.rows.first().movies.size)
    }

    @Test
    fun parsesSingleResultSearchPageOnCustomSourceDomain() {
        val html = """
            <html>
              <body>
                <main>
                  <article class="mega-item">
                    <a href="/film-khusus-2026/">
                      <img src="/poster/khusus.jpg" alt="Film Khusus (2026)" />
                    </a>
                    <h2>Film Khusus (2026)</h2>
                  </article>
                </main>
              </body>
            </html>
        """.trimIndent()

        val parsed = Lk21WebScraperEngine.parseCatalogHtml(html, "https://sumberbaru.example.org/?s=khusus")
        assertEquals(1, parsed.rows.size)
        assertEquals(1, parsed.rows.first().movies.size)
        assertEquals("https://sumberbaru.example.org/film-khusus-2026/", parsed.rows.first().movies.first().detailUrl)
        assertEquals("https://sumberbaru.example.org/poster/khusus.jpg", parsed.rows.first().movies.first().posterUrl)
    }
}
