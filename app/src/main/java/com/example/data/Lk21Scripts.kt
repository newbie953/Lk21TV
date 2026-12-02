package com.example.data

object Lk21Scripts {

    val checkCloudflareJs: String = """
        (function() {
            try {
                var title = (document.title || '').toLowerCase();
                var text = (document.body ? (document.body.innerText || document.body.textContent || '') : '').toLowerCase();
                var ready = document.readyState || '';
                var hasMovies = document.querySelectorAll('article a[href], .mega-item a[href], .grid-item a[href], .movie-item a[href], .gallery-grid a[href]').length >= 3;
                var cfWidget = document.querySelector('#cf-turnstile, .cf-turnstile, [id^="turnstile-wrapper"], #challenge-stage, #challenge-form, .cf-browser-verification, iframe[src*="challenges.cloudflare.com"]');
                var titleWaiting = title.indexOf('just a moment') !== -1 ||
                                   title.indexOf('tunggu sebentar') !== -1 ||
                                   title.indexOf('attention required') !== -1 ||
                                   title.indexOf('checking your browser') !== -1;
                var textWaiting = text.indexOf('checking your browser') !== -1 ||
                                  text.indexOf('checking if the site connection is secure') !== -1 ||
                                  text.indexOf('verify you are human') !== -1 ||
                                  text.indexOf('verifying you are human') !== -1 ||
                                  text.indexOf('enable javascript and cookies') !== -1 ||
                                  text.indexOf('ddos protection by cloudflare') !== -1 ||
                                  (text.indexOf('ray id') !== -1 && !!cfWidget);
                var isWaiting = !hasMovies && (titleWaiting || textWaiting || (!!cfWidget && text.trim().length < 1500));

                var tapXRatio = -1;
                var tapYRatio = -1;
                var hasWidget = false;
                var vw = window.innerWidth || document.documentElement.clientWidth || 1;
                var vh = window.innerHeight || document.documentElement.clientHeight || 1;

                var targetEl = document.querySelector('iframe[src*="challenges.cloudflare.com"]') ||
                               document.querySelector('#cf-turnstile, .cf-turnstile, #challenge-stage input[type="checkbox"], label.cb-lb, #challenge-stage');
                if (targetEl && targetEl.getBoundingClientRect) {
                    var rect = targetEl.getBoundingClientRect();
                    if (rect.width >= 16 && rect.height >= 16) {
                        hasWidget = true;
                        var clickX = rect.left + Math.min(34, Math.max(18, rect.width * 0.14));
                        var clickY = rect.top + (rect.height * 0.5);
                        if (clickX >= 0 && clickX <= vw && clickY >= 0 && clickY <= vh) {
                            tapXRatio = clickX / vw;
                            tapYRatio = clickY / vh;
                        }
                    }
                }

                var tokenEl = document.querySelector('input[name="cf-turnstile-response"]');
                var hasToken = !!(tokenEl && tokenEl.value && tokenEl.value.length > 10);

                return JSON.stringify({
                    isCloudflare: isWaiting,
                    hasWidget: hasWidget,
                    hasToken: hasToken,
                    tapXRatio: tapXRatio,
                    tapYRatio: tapYRatio,
                    title: document.title || '',
                    readyState: ready,
                    bodyLen: text.trim().length
                });
            } catch (e) {
                return JSON.stringify({ isCloudflare: false, hasWidget: false, hasToken: false, tapXRatio: -1, tapYRatio: -1, readyState: '', bodyLen: 0 });
            }
        })();
    """.trimIndent()

    val verifyCloudflareJs: String = """
        (function() {
            var acted = false;
            try {
                var cb = document.querySelector('#challenge-stage input[type="checkbox"], label.cb-lb input[type="checkbox"], label.cb-lb, .cf-turnstile input[type="checkbox"], input[id*="cf-chl"]');
                if (cb && !window.__layarTvCfClicked) {
                    window.__layarTvCfClicked = true;
                    try { cb.click(); acted = true; } catch (e) {}
                }
                var tokenEl = document.querySelector('input[name="cf-turnstile-response"]');
                var hasToken = !!(tokenEl && tokenEl.value && tokenEl.value.length > 10);
                if (hasToken) {
                    var btn = document.querySelector('#challenge-form button[type="submit"], #challenge-form input[type="submit"], form button[type="submit"]');
                    if (btn) {
                        try { btn.click(); acted = true; } catch (e) {}
                    } else if (tokenEl.form && !window.__layarTvCfSubmitted) {
                        window.__layarTvCfSubmitted = true;
                        try { tokenEl.form.submit(); acted = true; } catch (e) {}
                    }
                }
            } catch (e) {}
            return acted ? 'acted' : 'waiting';
        })();
    """.trimIndent()

    val removeSpamAdsDomJs: String = """
        (function() {
            try {
                document.querySelectorAll('a, div, section, aside, figure, article, iframe, span, p').forEach(function(el) {
                    if (el.querySelector && el.querySelector('video')) return;
                    var txt = (el.children && el.children.length > 4) ? '' : (el.innerText || el.textContent || '');
                    var attr = (el.getAttribute && (el.getAttribute('href') || el.getAttribute('src') || el.getAttribute('title') || el.getAttribute('alt'))) || '';
                    var sig = (txt + ' ' + attr).toLowerCase();
                    if (/complete\s+and\s+accurate|guitar\s*chord|chord\s*(and|&)\s*lyric|chordtela|kord\s*gitar/i.test(sig)) {
                        el.style.setProperty('display', 'none', 'important');
                    }
                });
            } catch (e) {}
        })();
    """.trimIndent()

    val extractCatalogJs: String = """
        (function() {
            function absUrl(u) {
                if (!u) return '';
                u = u.trim();
                if (u.startsWith('data:')) return '';
                if (u.startsWith('//')) return window.location.protocol + u;
                if (u.startsWith('/')) return window.location.origin + u;
                if (!u.startsWith('http')) return window.location.origin + '/' + u;
                return u;
            }
            function pickImg(el) {
                if (!el) return '';
                var img = el.tagName === 'IMG' ? el : el.querySelector('img');
                if (img) {
                    var candidates = [
                        img.getAttribute('data-src'),
                        img.getAttribute('data-lazy-src'),
                        img.getAttribute('data-original'),
                        img.getAttribute('data-litespeed-src'),
                        img.getAttribute('src')
                    ];
                    for (var i = 0; i < candidates.length; i++) {
                        var c = candidates[i];
                        if (c && c.trim().length > 0 && !c.startsWith('data:image/svg') && !c.startsWith('data:image/gif')) {
                            return absUrl(c);
                        }
                    }
                    var srcset = img.getAttribute('srcset') || img.getAttribute('data-srcset');
                    if (srcset) {
                        var first = srcset.split(',')[0].trim().split(' ')[0];
                        if (first) return absUrl(first);
                    }
                }
                var picSrc = el.querySelector('picture source[srcset], picture source[data-srcset]');
                if (picSrc) {
                    var ps = (picSrc.getAttribute('srcset') || picSrc.getAttribute('data-srcset') || '').split(',')[0].trim().split(' ')[0];
                    if (ps) return absUrl(ps);
                }
                var bgEl = el.querySelector('[data-bg], [data-background], [style*="background-image"]') || el;
                if (bgEl) {
                    var dbg = bgEl.getAttribute && (bgEl.getAttribute('data-bg') || bgEl.getAttribute('data-background'));
                    if (dbg) return absUrl(dbg);
                    var st = bgEl.getAttribute && bgEl.getAttribute('style');
                    if (st) {
                        var bm = st.match(/url\(['"]?([^'")]+)['"]?\)/i);
                        if (bm && bm[1]) return absUrl(bm[1]);
                    }
                }
                return '';
            }
            function cleanText(el) {
                return el ? (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim() : '';
            }
            var taxonomyPattern = /\/(genre|country|year|tag|author|page|wp-content|wp-json|category|director|actor|quality|negara|tahun|star|cast|user|login|register|dmca|privacy|contact|about|tos)\b/i;
            function pickMovieLink(card) {
                if (card.matches && card.matches('a[href]')) return card;
                var links = card.querySelectorAll('a[href]');
                var best = null;
                for (var i = 0; i < links.length; i++) {
                    var a = links[i];
                    var h = absUrl(a.getAttribute('href'));
                    if (!h || h === window.location.origin + '/' || h.indexOf('#') === 0) continue;
                    if (taxonomyPattern.test(h)) continue;
                    if (a.querySelector('img, h1, h2, h3, h4, figcaption')) return a;
                    if (!best) best = a;
                }
                return best;
            }
            function parseCard(card, sectionName) {
                var link = pickMovieLink(card);
                if (!link) return null;
                var href = absUrl(link.getAttribute('href'));
                if (!href || href === window.location.origin + '/' || href.indexOf('#') === 0) return null;
                if (taxonomyPattern.test(href)) return null;

                var titleEl = card.querySelector('h1, h2, h3, h4, .grid-title, .title, .entry-title, figcaption, .movie-title, .poster-title');
                var title = cleanText(titleEl);
                if (!title) {
                    var img = card.querySelector('img');
                    title = (img && (img.getAttribute('alt') || img.getAttribute('title'))) || link.getAttribute('title') || cleanText(link);
                }
                title = (title || '').replace(/\s+/g, ' ').trim();
                if (!title || title.length < 2) return null;
                if (/guitar\s*chord|chord\s*(and|&)\s*lyric|complete\s+and\s+accurate|chordtela|kord\s*gitar|lirik\s*lagu|slot\s*gacor|judi\s*online|lihat\s*semua|view\s*all/i.test(title + ' ' + href)) return null;

                var poster = pickImg(card);
                var qEl = card.querySelector('.quality, .label, .badge, .qlty, span[class*="quality"]');
                var rEl = card.querySelector('.rating, .imdb, .score, span[class*="rating"]');
                var dEl = card.querySelector('.duration, .runtime, .time');
                var yEl = card.querySelector('.year, time');

                var quality = cleanText(qEl).slice(0, 14);
                var rating = cleanText(rEl).replace(/[^0-9.]/g, '').slice(0, 5);
                var duration = cleanText(dEl).slice(0, 14);
                var year = cleanText(yEl).match(/\b(19|20)\d{2}\b/);
                var yearStr = year ? year[0] : '';
                if (!yearStr) {
                    var titleYear = title.match(/\((19|20)\d{2}\)/);
                    if (titleYear) yearStr = titleYear[0].replace(/[()]/g, '');
                }

                return {
                    id: href,
                    title: title,
                    detailUrl: href,
                    posterUrl: poster,
                    quality: quality || 'HD',
                    rating: rating,
                    year: yearStr,
                    duration: duration,
                    category: sectionName || 'Pilihan'
                };
            }

            var sections = [];
            var seenGlobal = new Set();

            var containers = document.querySelectorAll('section, .widget, .slider-wrapper, .grid-archive, .movies-list, .gallery-grid, .row, main > div, #main > div, .content > div');
            containers.forEach(function(container) {
                var h = container.querySelector('h1, h2, h3, .widget-title, .header-title, .section-title');
                var secTitle = cleanText(h).replace(/Lihat Semua|View All|Selengkapnya/gi, '').trim();
                if (!secTitle || secTitle.length > 48) return;

                var cards = container.querySelectorAll('article, .mega-item, .item, .movie-item, .grid-item, .gallery-grid > div, .movies-list > div, .slide, figure, .card');
                var items = [];
                var localSeen = new Set();
                cards.forEach(function(c) {
                    var parsed = parseCard(c, secTitle);
                    if (parsed && !localSeen.has(parsed.detailUrl)) {
                        localSeen.add(parsed.detailUrl);
                        seenGlobal.add(parsed.detailUrl);
                        items.push(parsed);
                    }
                });
                if (items.length >= 2) {
                    sections.push({
                        title: secTitle,
                        movies: items.slice(0, 24)
                    });
                }
            });

            if (sections.length === 0) {
                var fallbackItems = [];
                var allCards = document.querySelectorAll('article, .mega-item, .item, .movie-item, .grid-item, .gallery-grid > div, .movies-list > div, figure, .card, .col-lg-2, .col-md-3, .col-sm-4');
                allCards.forEach(function(c) {
                    var parsed = parseCard(c, 'Film Terbaru');
                    if (parsed && !seenGlobal.has(parsed.detailUrl)) {
                        seenGlobal.add(parsed.detailUrl);
                        fallbackItems.push(parsed);
                    }
                });
                if (fallbackItems.length === 0) {
                    document.querySelectorAll('main a[href], #main a[href], .content a[href], body a[href]').forEach(function(a) {
                        if (!a.querySelector('img')) return;
                        var parsed = parseCard(a, 'Film Terbaru');
                        if (parsed && !seenGlobal.has(parsed.detailUrl)) {
                            seenGlobal.add(parsed.detailUrl);
                            fallbackItems.push(parsed);
                        }
                    });
                }
                if (fallbackItems.length > 0) {
                    sections.push({
                        title: 'Film Terbaru',
                        movies: fallbackItems.slice(0, 40)
                    });
                }
            }

            var genres = [];
            var genreSeen = new Set();
            document.querySelectorAll('nav a[href], .menu a[href], .genre a[href], select option[value]').forEach(function(el) {
                var href = el.tagName === 'OPTION' ? el.getAttribute('value') : el.getAttribute('href');
                var name = cleanText(el);
                if (!href || !name || name.length < 2 || name.length > 28) return;
                var full = absUrl(href);
                if (/\/(genre|country|series|populer|terbaru|latest|year|asian|korea|west)\//i.test(full) && !genreSeen.has(full)) {
                    genreSeen.add(full);
                    genres.push({ name: name, url: full });
                }
            });

            var redirectUrl = '';
            if (sections.length === 0) {
                var redirCandidates = document.querySelectorAll('a[href*="lk21"], a[href*="layarkaca"], a[href*="nontondrama"], a[href*="dunia21"]');
                for (var rIdx = 0; rIdx < redirCandidates.length; rIdx++) {
                    var rHref = absUrl(redirCandidates[rIdx].getAttribute('href'));
                    if (rHref && rHref !== window.location.href && !taxonomyPattern.test(rHref)) {
                        redirectUrl = rHref;
                        break;
                    }
                }
            }

            return JSON.stringify({
                title: document.title || '',
                currentUrl: window.location.href || '',
                redirectUrl: redirectUrl,
                sections: sections,
                genres: genres.slice(0, 24)
            });
        })();
    """.trimIndent()

    val extractDetailJs: String = """
        (function() {
            function absUrl(u) {
                if (!u) return '';
                u = u.trim();
                if (u.startsWith('data:')) return '';
                if (u.startsWith('//')) return window.location.protocol + u;
                if (u.startsWith('/')) return window.location.origin + u;
                if (!u.startsWith('http')) return window.location.origin + '/' + u;
                return u;
            }
            function cleanText(el) {
                return el ? (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim() : '';
            }

            var synopsis = '';
            var synCandidates = document.querySelectorAll('blockquote, .synopsis, .entry-content p, .movie-synopsis, .desc p, div[itemprop="description"]');
            for (var i = 0; i < synCandidates.length; i++) {
                var t = cleanText(synCandidates[i]);
                if (t.length > 40 && t.indexOf('Nonton ') !== 0) {
                    synopsis = t;
                    break;
                }
            }

            var genres = [];
            document.querySelectorAll('a[href*="/genre/"], .genre a, span[itemprop="genre"]').forEach(function(el) {
                var g = cleanText(el);
                if (g && genres.indexOf(g) === -1) genres.push(g);
            });

            var director = '';
            var actors = '';
            var country = '';
            document.querySelectorAll('.content p, .detail p, .info p, .row-info div, li').forEach(function(el) {
                var txt = cleanText(el);
                if (/sutradara|director/i.test(txt) && !director) director = txt.replace(/.*(sutradara|director)\s*:?\s*/i, '');
                if (/bintang film|aktor|cast|stars/i.test(txt) && !actors) actors = txt.replace(/.*(bintang film|aktor|cast|stars)\s*:?\s*/i, '');
                if (/negara|country/i.test(txt) && !country) country = txt.replace(/.*(negara|country)\s*:?\s*/i, '');
            });

            var servers = [];
            var serverSeen = new Set();
            function inferProviderName(u, idx) {
                var low = (u || '').toLowerCase();
                var qm = low.match(/[?&](?:sv|server|provider|mirror|p)=([a-z0-9_-]{2,24})/);
                if (qm) return qm[1].toUpperCase();
                var map = [
                    ['turbovip', 'TURBOVIP'], ['turkvip', 'TURKVIP'], ['hydrax', 'HYDRAX'],
                    ['filemoon', 'FILEMOON'], ['vidhide', 'VIDHIDE'], ['streamwish', 'STREAMWISH'],
                    ['emturbo', 'EMTURBO'], ['smoothpre', 'SMOOTHPRE'], ['rpmshare', 'RPMSHARE'],
                    ['upns', 'UPNS'], ['dood', 'DOODSTREAM'], ['streamtape', 'STREAMTAPE'],
                    ['mixdrop', 'MIXDROP'], ['fembed', 'FEMBED'], ['p2p', 'P2P'], ['cast', 'CAST'],
                    ['playeriframe', 'Player LK21']
                ];
                for (var k = 0; k < map.length; k++) {
                    if (low.indexOf(map[k][0]) !== -1) return map[k][1];
                }
                return 'Server ' + idx;
            }
            function addServer(label, rawUrl) {
                if (!rawUrl || rawUrl === 'about:blank' || rawUrl.startsWith('#') || rawUrl.startsWith('javascript:')) return;
                if (/\.(jpg|jpeg|png|gif|webp|svg|ico|css|js|woff|woff2)(\?|$|#)/i.test(rawUrl)) return;
                if (/challenges\.cloudflare|facebook|twitter|doubleclick|googlesyndication|adservice|whatsapp|t\.me|instagram|googletagmanager|google-analytics|recaptcha|youtube\.com|youtu\.be|vimeo\.com|disqus\.com|guitar\s*chord|chordtela/i.test(rawUrl)) return;
                var full = absUrl(rawUrl);
                if (full && !serverSeen.has(full)) {
                    serverSeen.add(full);
                    var cleanLabel = (label || '').replace(/\s+/g, ' ').trim();
                    if (!cleanLabel || cleanLabel.length > 32) {
                        cleanLabel = inferProviderName(full, servers.length + 1);
                    }
                    servers.push({ name: cleanLabel, url: full, quality: 'HD' });
                }
            }

            var serverSelectors = [
                '#loadProviders a', '#loadProviders button', '#loadProviders li',
                '#player-list a', '.player-list a', '.player-options a', '.player-options button',
                '#server-list a', 'ul.server-list a', '.server-item a', '.servers a', '.servers button',
                '.mirror a', '.mirror-list a', '.ganti-server a', 'ul.nav-tabs a', 'ul.nav-pills a',
                'a[target="iframe"]', 'a[target="player"]', 'a[href*="playeriframe"]', 'a[href*="/embed"]',
                'a[href*="sv="]', 'a[href*="server="]', 'a[href*="hydrax"]', 'a[href*="filemoon"]',
                'a[href*="vidhide"]', 'a[href*="streamwish"]', 'a[href*="turbovip"]', 'a[href*="dood"]',
                'a[data-url]', 'a[data-src]', 'a[data-href]', 'a[data-link]', 'a[data-iframe]', 'a[data-player]', 'a[data-video]', 'a[data-server]', 'a[data-embed]',
                'button[data-url]', 'button[data-src]', 'button[data-iframe]', 'button[data-player]', 'li[data-url]'
            ].join(', ');

            document.querySelectorAll(serverSelectors).forEach(function(el) {
                var url = el.getAttribute('data-url') ||
                          el.getAttribute('data-src') ||
                          el.getAttribute('data-href') ||
                          el.getAttribute('data-link') ||
                          el.getAttribute('data-iframe') ||
                          el.getAttribute('data-player') ||
                          el.getAttribute('data-video') ||
                          el.getAttribute('data-server') ||
                          el.getAttribute('data-embed') ||
                          el.getAttribute('href');
                if (!url && el.getAttribute('onclick')) {
                    var m = el.getAttribute('onclick').match(/https?:\/\/[^\s'"()]+|\/[^\s'"()]*(player|embed|iframe)[^\s'"()]*/i);
                    if (m) url = m[0];
                }
                addServer(cleanText(el), url);
            });

            document.querySelectorAll('select#mirror option, select.server option, #loadProviders select option, select[name*="server"] option').forEach(function(opt) {
                var v = opt.getAttribute('value') || opt.getAttribute('data-url');
                if (v && (v.startsWith('http') || v.startsWith('//') || v.startsWith('/'))) {
                    addServer(cleanText(opt), v);
                }
            });

            // Dynamic scan of any data-* / href / onclick inside LK21 player/server/mirror containers
            document.querySelectorAll('[id*="player"], [class*="player"], [id*="server"], [class*="server"], [id*="provider"], [class*="provider"], [id*="mirror"], [class*="mirror"]').forEach(function(box) {
                box.querySelectorAll('a, button, li, option, span[data-url], div[data-url]').forEach(function(el) {
                    if (el.attributes) {
                        for (var i = 0; i < el.attributes.length; i++) {
                            var attr = el.attributes[i];
                            var attrName = (attr.name || '').toLowerCase();
                            if (/thumb|poster|image|img|avatar|icon|logo|cover|backdrop/i.test(attrName)) continue;
                            var val = (attr.value || '').trim();
                            if (attrName === 'onclick') {
                                var om = val.match(/https?:\/\/[^\s'"()]+|\/[^\s'"()]*(player|embed|iframe)[^\s'"()]*/i);
                                if (om) addServer(cleanText(el), om[0]);
                                continue;
                            }
                            if (/^(https?:)?\/\/[^\s]+/.test(val) || /^\/(embed|player|iframe|watch|stream)/i.test(val)) {
                                if (!/\/(genre|country|year|tag|author|page|wp-content|category|director|actor)\//i.test(val)) {
                                    addServer(cleanText(el), val);
                                }
                            }
                        }
                    }
                });
            });

            document.querySelectorAll('#load-player iframe, #player-container iframe, .player-embed iframe, .video-container iframe, .movie-play iframe, main iframe, iframe').forEach(function(ifr) {
                var src = ifr.getAttribute('src') || ifr.getAttribute('data-src') || ifr.getAttribute('data-lazy-src') || ifr.getAttribute('data-litespeed-src') || ifr.getAttribute('data-embed');
                var fullSrc = absUrl(src);
                if (fullSrc) addServer(inferProviderName(fullSrc, servers.length + 1), fullSrc);
            });

            if (servers.length === 0) {
                document.querySelectorAll('script:not([src])').forEach(function(sc) {
                    var txt = sc.textContent || '';
                    var matches = txt.match(/https?:\/\/[^\s"'<>\\]*(playeriframe|embed|turkvip|turbovip|filemoon|vidhide|streamwish|hydrax|p2p|dood|emturbo|smoothpre)[^\s"'<>\\]*/gi);
                    if (matches) {
                        matches.slice(0, 10).forEach(function(u) {
                            addServer(inferProviderName(u, servers.length + 1), u);
                        });
                    }
                });
            }

            var episodes = [];
            var epSeen = new Set();
            document.querySelectorAll('.episode-list a, .daftar-episode a, .list-episode a, a[href*="episode-"]').forEach(function(a) {
                var href = absUrl(a.getAttribute('href'));
                var label = cleanText(a);
                if (href && label && !epSeen.has(href)) {
                    epSeen.add(href);
                    episodes.push({ title: label, url: href });
                }
            });

            var poster = '';
            var pImg = document.querySelector('.content-poster img, .poster img, picture img, meta[property="og:image"]');
            if (pImg) {
                poster = absUrl(pImg.getAttribute('content') || pImg.getAttribute('data-src') || pImg.getAttribute('src'));
            }

            var related = [];
            var relSeen = new Set();
            document.querySelectorAll('.related article, .related .item, .similar .item, .widget .mega-item').forEach(function(c) {
                var link = c.querySelector('a[href]');
                var img = c.querySelector('img');
                if (!link || !img) return;
                var href = absUrl(link.getAttribute('href'));
                var p = absUrl(img.getAttribute('data-src') || img.getAttribute('src'));
                var t = cleanText(c.querySelector('h2, h3, .grid-title, .title')) || img.getAttribute('alt') || '';
                if (href && p && t && !relSeen.has(href)) {
                    relSeen.add(href);
                    related.push({ id: href, title: t, detailUrl: href, posterUrl: p, quality: 'HD' });
                }
            });

            return JSON.stringify({
                synopsis: synopsis,
                director: director.slice(0, 120),
                actors: actors.slice(0, 160),
                country: country.slice(0, 60),
                genres: genres.slice(0, 8),
                posterUrl: poster,
                servers: servers.slice(0, 12),
                episodes: episodes.slice(0, 60),
                related: related.slice(0, 12)
            });
        })();
    """.trimIndent()

    val togglePlayPauseVideoJs: String = """
        (function() {
            var v = document.querySelector('video');
            if (v) {
                if (v.paused) { v.play(); return 'playing'; }
                else { v.pause(); return 'paused'; }
            }
            var btn = document.querySelector('.jw-icon-playback, .plyr__control[data-plyr="play"], .vjs-play-control, button[aria-label*="Play"], button[aria-label*="Pause"]');
            if (btn) { btn.click(); return 'clicked'; }
            return 'none';
        })();
    """.trimIndent()

    fun seekRelativeJs(seconds: Int): String = """
        (function() {
            var v = document.querySelector('video');
            if (v && !isNaN(v.currentTime)) {
                v.currentTime = Math.max(0, v.currentTime + ($seconds));
                return Math.floor(v.currentTime);
            }
            return -1;
        })();
    """.trimIndent()

    val inspectVideoAdStateJs: String = """
        (function() {
            try {
                var skipSelectors = '.jw-skip, .vjs-skip-button, .vjs-skip-ad, .plyr__control[data-plyr="skip"], [class*="skip-ad"], [class*="skipAd"], [id*="skip-ad"], [id*="skipAd"]';
                var hasSkipBtn = !!document.querySelector(skipSelectors);
                if (!hasSkipBtn) {
                    var btns = document.querySelectorAll('button, a, div[role="button"], span[role="button"]');
                    for (var i = 0; i < btns.length; i++) {
                        var t = (btns[i].innerText || btns[i].textContent || '').trim().toLowerCase();
                        if (/^(skip|skip ad|skip ads|lewati|lewati iklan|tutup iklan)$/.test(t)) {
                            hasSkipBtn = true;
                            break;
                        }
                    }
                }
                var adContainer = !!document.querySelector('.jw-flag-ads, .vjs-ad-playing, .ad-showing, [class*="ad-overlay"], [id*="ad-overlay"], [class*="vast-ad"]');
                var v = document.querySelector('video');
                var dur = (v && !isNaN(v.duration) && isFinite(v.duration)) ? v.duration : -1;
                var cur = (v && !isNaN(v.currentTime)) ? v.currentTime : 0;
                var shortPreRoll = dur > 2 && dur <= 90;
                return JSON.stringify({
                    hasAd: hasSkipBtn || adContainer || shortPreRoll,
                    hasSkipButton: hasSkipBtn,
                    duration: dur,
                    currentTime: cur
                });
            } catch (e) {
                return JSON.stringify({ hasAd: false, hasSkipButton: false, duration: -1, currentTime: 0 });
            }
        })();
    """.trimIndent()

    val skipVideoAdJs: String = """
        (function() {
            var acted = false;
            try {
                var skipSelectors = '.jw-skip, .vjs-skip-button, .vjs-skip-ad, .plyr__control[data-plyr="skip"], [class*="skip-ad"], [class*="skipAd"], [id*="skip-ad"], [id*="skipAd"], .close-ad, [class*="close-ad"], [id*="close-ad"]';
                document.querySelectorAll(skipSelectors).forEach(function(el) {
                    try { el.click(); acted = true; } catch (e) {}
                });
                document.querySelectorAll('button, a, div[role="button"], span[role="button"]').forEach(function(el) {
                    var t = (el.innerText || el.textContent || '').trim().toLowerCase();
                    if (/^(skip|skip ad|skip ads|lewati|lewati iklan|tutup iklan|close ad)$/.test(t)) {
                        try { el.click(); acted = true; } catch (e) {}
                    }
                });
                document.querySelectorAll('[class*="ad-overlay"], [id*="ad-overlay"], [class*="vast-blocker"], [class*="ad-banner"], [id*="ad-container"]').forEach(function(el) {
                    if (!el.querySelector('video')) {
                        el.style.display = 'none';
                        acted = true;
                    }
                });
                var v = document.querySelector('video');
                if (v) {
                    var dur = (!isNaN(v.duration) && isFinite(v.duration)) ? v.duration : 0;
                    if (dur > 2 && dur <= 90) {
                        v.currentTime = Math.max(0, dur - 0.15);
                        acted = true;
                    } else if (!isNaN(v.currentTime)) {
                        v.currentTime = v.currentTime + 20;
                        acted = true;
                    }
                    if (v.paused) {
                        var p = v.play();
                        if (p && p.catch) p.catch(function(){});
                    }
                }
            } catch (e) {}
            return acted ? 'skipped' : 'none';
        })();
    """.trimIndent()

    val enterFullscreenPlayerJs: String = """
        (function() {
            try {
                var v = document.querySelector('video');
                if (v && v.videoWidth > 0 && v.readyState >= 2) {
                    v.style.position = 'fixed';
                    v.style.inset = '0';
                    v.style.top = '0';
                    v.style.left = '0';
                    v.style.width = '100vw';
                    v.style.height = '100vh';
                    v.style.zIndex = '999999';
                    v.style.background = 'transparent';
                    v.style.objectFit = 'contain';
                    if (v.paused) {
                        var p = v.play();
                        if (p && p.catch) p.catch(function(){});
                    }
                    var fsBtn = document.querySelector('.jw-icon-fullscreen, .plyr__control[data-plyr="fullscreen"], .vjs-fullscreen-control, button[aria-label*="Fullscreen"], button[title*="Fullscreen"]');
                    if (fsBtn) { fsBtn.click(); }
                    return 'video-fullscreen';
                }
                var ifr = document.querySelector('#load-player iframe, #player-container iframe, .player-embed iframe, .video-container iframe, main iframe, iframe[allowfullscreen], iframe');
                var ifrSrc = ifr ? (ifr.getAttribute('src') || ifr.src || '') : '';
                if (ifr && /^https?:\/\//i.test(ifrSrc) && !/challenges\.cloudflare|facebook|twitter|doubleclick/i.test(ifrSrc)) {
                    var rect = ifr.getBoundingClientRect ? ifr.getBoundingClientRect() : { width: 0, height: 0 };
                    if (rect.width >= 100 && rect.height >= 80) {
                        ifr.setAttribute('allowfullscreen', 'true');
                        ifr.setAttribute('allow', 'autoplay; fullscreen; encrypted-media; picture-in-picture');
                        ifr.style.position = 'fixed';
                        ifr.style.inset = '0';
                        ifr.style.top = '0';
                        ifr.style.left = '0';
                        ifr.style.width = '100vw';
                        ifr.style.height = '100vh';
                        ifr.style.border = '0';
                        ifr.style.margin = '0';
                        ifr.style.padding = '0';
                        ifr.style.zIndex = '999999';
                        ifr.style.background = 'transparent';
                        return 'iframe-fullscreen';
                    }
                }
            } catch (e) {}
            return 'none';
        })();
    """.trimIndent()

    val autoPlaySourceVideoJs: String = """
        (function() {
            var playing = false;
            var hasVideo = false;
            var hasIframe = false;
            var curTime = 0;
            try {
                try { window.open = function() { return null; }; } catch (e) {}

                document.querySelectorAll('a, div, section, aside, figure, article, iframe, span, p').forEach(function(el) {
                    if (el.querySelector && el.querySelector('video, iframe')) return;
                    var sig = ((el.innerText || '') + ' ' + (el.getAttribute && (el.getAttribute('href') || el.getAttribute('src') || el.getAttribute('title') || el.getAttribute('alt')) || '')).toLowerCase();
                    if (/complete\s+and\s+accurate|guitar\s*chord|chord\s*(and|&)\s*lyric|chordtela|kord\s*gitar|slot\s*gacor|judi\s*online/i.test(sig)) {
                        el.style.setProperty('display', 'none', 'important');
                    }
                });

                document.querySelectorAll('a[target="_blank"]').forEach(function(el) {
                    if (el.querySelector && el.querySelector('video, iframe')) return;
                    var href = (el.getAttribute && el.getAttribute('href')) || '';
                    if (/doubleclick|popads|popcash|adsterra|propeller|shopee|tokopedia|lazada|chordtela|guitar-chord|slot|casino|togel/i.test(href)) {
                        el.style.setProperty('pointer-events', 'none', 'important');
                        el.style.setProperty('display', 'none', 'important');
                    }
                });

                function handleVideoElement(v) {
                    if (!v) return;
                    hasVideo = true;
                    v.setAttribute('playsinline', 'true');
                    v.setAttribute('webkit-playsinline', 'true');
                    v.setAttribute('autoplay', 'true');

                    var hasFrame = (v.videoWidth && v.videoWidth > 0 && v.readyState >= 2);
                    if (!v.paused && !v.ended && v.readyState >= 2) {
                        playing = true;
                        curTime = v.currentTime || 0;
                        if (hasFrame) {
                            v.style.position = 'fixed';
                            v.style.inset = '0';
                            v.style.top = '0';
                            v.style.left = '0';
                            v.style.width = '100vw';
                            v.style.height = '100vh';
                            v.style.zIndex = '999999';
                            v.style.background = 'transparent';
                            v.style.objectFit = 'contain';
                        }
                        return;
                    }
                    try {
                        var p = v.play();
                        if (p && p.then) {
                            p.then(function() {
                                playing = true;
                            }).catch(function() {
                                try {
                                    v.muted = true;
                                    var p2 = v.play();
                                    if (p2 && p2.catch) p2.catch(function(){});
                                } catch (e2) {}
                            });
                        }
                    } catch (e) {}
                    if (!v.paused && v.readyState >= 1) playing = true;
                    curTime = v.currentTime || 0;
                }

                var allVideos = document.querySelectorAll('video');
                var v = null;
                var bestArea = -1;
                for (var vi = 0; vi < allVideos.length; vi++) {
                    var cand = allVideos[vi];
                    var r = cand.getBoundingClientRect ? cand.getBoundingClientRect() : { width: 0, height: 0 };
                    var area = (r.width || 0) * (r.height || 0);
                    if (area > bestArea) {
                        bestArea = area;
                        v = cand;
                    }
                }
                for (var vj = 0; vj < allVideos.length; vj++) {
                    if (allVideos[vj] !== v) {
                        try {
                            allVideos[vj].pause();
                            allVideos[vj].muted = true;
                        } catch (ev) {}
                    }
                }
                if (v) handleVideoElement(v);

                if (!playing) {
                    var playBtn = document.querySelector('.jw-display-icon-container, .jw-icon-playback[aria-label*="Play"], .plyr__control--overlaid, .vjs-big-play-button, button[aria-label*="Play"], .play-button, #play, [class*="play-btn"], .btn-play');
                    if (playBtn && !window.__layarTvAutoClickedPlay) {
                        window.__layarTvAutoClickedPlay = true;
                        try { playBtn.click(); } catch (e) {}
                    }
                }

                var ifrCandidates = document.querySelectorAll('#load-player iframe, #player-container iframe, .player-embed iframe, .video-container iframe, .movie-play iframe, iframe[src*="playeriframe"], iframe[allowfullscreen], main iframe, iframe');
                for (var idx = 0; idx < ifrCandidates.length; idx++) {
                    var ifr = ifrCandidates[idx];
                    var ifrSrc = (ifr.getAttribute('src') || ifr.src || '').trim();
                    if (!/^https?:\/\//i.test(ifrSrc)) continue;
                    if (/challenges\.cloudflare|facebook|twitter|doubleclick|googlesyndication|googletagmanager|recaptcha|youtube\.com|youtu\.be|disqus/i.test(ifrSrc)) continue;

                    var rect = ifr.getBoundingClientRect ? ifr.getBoundingClientRect() : { width: 0, height: 0 };
                    hasIframe = true;
                    ifr.setAttribute('allowfullscreen', 'true');
                    ifr.setAttribute('allow', 'autoplay; fullscreen; encrypted-media; picture-in-picture');

                    // Only dock standalone embed iframes once they occupy real player layout area, and never force opaque black
                    var isPlayerPage = !document.querySelector('#loadProviders, .grid-archive, .movies-list');
                    if (!hasVideo && isPlayerPage && rect.width >= 100 && rect.height >= 80) {
                        if (!document.getElementById('layartv-fs-style')) {
                            var st = document.createElement('style');
                            st.id = 'layartv-fs-style';
                            st.textContent = 'html, body { margin: 0 !important; padding: 0 !important; overflow: hidden !important; width: 100vw !important; height: 100vh !important; }';
                            (document.head || document.documentElement).appendChild(st);
                        }
                        ifr.style.position = 'fixed';
                        ifr.style.inset = '0';
                        ifr.style.top = '0';
                        ifr.style.left = '0';
                        ifr.style.width = '100vw';
                        ifr.style.height = '100vh';
                        ifr.style.border = '0';
                        ifr.style.margin = '0';
                        ifr.style.padding = '0';
                        ifr.style.zIndex = '999999';
                        ifr.style.background = 'transparent';
                    }

                    try {
                        var idoc = ifr.contentDocument || (ifr.contentWindow && ifr.contentWindow.document);
                        if (idoc) {
                            var iv = idoc.querySelector('video');
                            if (iv) handleVideoElement(iv);
                            if (!playing) {
                                var ibtn = idoc.querySelector('.jw-display-icon-container, .plyr__control--overlaid, .vjs-big-play-button, button[aria-label*="Play"], .play-button, #play, [class*="play-btn"]');
                                if (ibtn && !window.__layarTvInnerClickedPlay) {
                                    window.__layarTvInnerClickedPlay = true;
                                    ibtn.click();
                                }
                            }
                        }
                    } catch (e) {}
                    break;
                }
            } catch (e) {}
            return JSON.stringify({ playing: playing, hasVideo: hasVideo, hasIframe: hasIframe, currentTime: curTime });
        })();
    """.trimIndent()

    val streamHookJs: String = """
        (function() {
            try { window.open = function() { return null; }; } catch (e) {}
            if (window.__layarTvHooked) return;
            window.__layarTvHooked = true;
            window.__layarTvMedia = [];
            window.__layarTvSubs = [];
            function recordUrl(u) {
                if (!u || typeof u !== 'string') return;
                u = u.trim();
                if (u.startsWith('blob:') || u.startsWith('data:')) return;
                if (/\.(m3u8|mpd|mp4|mkv|webm|ts|flv|mov|avi|m4v|ism|isml)(\?|$|#)/i.test(u) || /videoplayback|master\.txt|playlist\.m3u8|chunklist/i.test(u)) {
                    if (window.__layarTvMedia.indexOf(u) === -1) window.__layarTvMedia.push(u);
                } else if (/\.(vtt|srt|ass|ssa)(\?|$|#)/i.test(u)) {
                    if (window.__layarTvSubs.indexOf(u) === -1) window.__layarTvSubs.push(u);
                }
            }
            if (window.fetch) {
                var origFetch = window.fetch;
                window.fetch = function(input) {
                    try {
                        var url = typeof input === 'string' ? input : (input && input.url);
                        recordUrl(url);
                    } catch (e) {}
                    return origFetch.apply(this, arguments);
                };
            }
            if (window.XMLHttpRequest) {
                var origOpen = XMLHttpRequest.prototype.open;
                XMLHttpRequest.prototype.open = function(method, url) {
                    try { recordUrl(url); } catch (e) {}
                    return origOpen.apply(this, arguments);
                };
            }
        })();
    """.trimIndent()

    val extractDirectStreamJs: String = """
        (function() {
            var streams = [];
            var subs = [];
            var iframes = [];
            var servers = [];
            var serverSeen = new Set();
            function absUrl(u) {
                if (!u || typeof u !== 'string') return '';
                u = u.trim();
                if (!u || u === 'about:blank' || u.startsWith('blob:') || u.startsWith('data:') || u.startsWith('javascript:')) return '';
                if (u.startsWith('//')) return window.location.protocol + u;
                if (u.startsWith('/')) return window.location.origin + u;
                if (!u.startsWith('http') && !u.startsWith('rtsp')) return window.location.origin + '/' + u;
                return u;
            }
            function cleanText(el) {
                return el ? (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim() : '';
            }
            function addStream(u) {
                var full = absUrl(u);
                if (full && streams.indexOf(full) === -1) streams.push(full);
            }
            function addSub(u, label) {
                var full = absUrl(u);
                if (full && !subs.some(function(s) { return s.url === full; })) {
                    subs.push({ url: full, label: label || 'Subtitle' });
                }
            }
            function addServer(label, u) {
                if (!u || u === 'about:blank' || u.startsWith('#') || u.startsWith('javascript:')) return;
                if (/\.(jpg|jpeg|png|gif|webp|svg|ico|css|js|woff|woff2)(\?|$|#)/i.test(u)) return;
                if (/challenges\.cloudflare|facebook|twitter|doubleclick|googlesyndication|adservice|whatsapp|t\.me|googletagmanager|recaptcha|youtube\.com|youtu\.be/i.test(u)) return;
                var full = absUrl(u);
                if (full && !serverSeen.has(full)) {
                    serverSeen.add(full);
                    var nm = (label || '').replace(/\s+/g, ' ').trim();
                    if (!nm || nm.length > 30) nm = 'Server ' + (servers.length + 1);
                    servers.push({ name: nm, url: full });
                }
            }

            if (Array.isArray(window.__layarTvMedia)) {
                window.__layarTvMedia.forEach(addStream);
            }
            if (Array.isArray(window.__layarTvSubs)) {
                window.__layarTvSubs.forEach(function(u) { addSub(u, 'Subtitle'); });
            }

            try {
                if (window.performance && performance.getEntriesByType) {
                    performance.getEntriesByType('resource').forEach(function(entry) {
                        var n = entry && entry.name;
                        if (!n) return;
                        if (/\.(m3u8|mpd|mp4|mkv|webm|flv|mov|avi|m4v|ism|isml)(\?|$|#)/i.test(n) || /master\.txt|playlist\.m3u8|manifest\.mpd|videoplayback/i.test(n)) {
                            addStream(n);
                        } else if (/\.(vtt|srt|ass|ssa)(\?|$|#)/i.test(n)) {
                            addSub(n, 'Subtitle');
                        }
                    });
                }
            } catch (e) {}

            document.querySelectorAll('video, audio').forEach(function(v) {
                if (v.currentSrc) addStream(v.currentSrc);
                if (v.src) addStream(v.src);
                v.querySelectorAll('source').forEach(function(s) {
                    if (s.src) addStream(s.src);
                });
                v.querySelectorAll('track').forEach(function(t) {
                    if (t.src) addSub(t.src, t.label || t.srclang || 'Subtitle');
                });
            });
            try {
                if (typeof jwplayer === 'function') {
                    var pl = jwplayer().getPlaylist && jwplayer().getPlaylist();
                    if (Array.isArray(pl)) {
                        pl.forEach(function(item) {
                            (item.sources || []).forEach(function(s) { if (s && s.file) addStream(s.file); });
                            if (item.file) addStream(item.file);
                            (item.tracks || []).forEach(function(t) { if (t && t.file) addSub(t.file, t.label); });
                        });
                    }
                }
            } catch (e) {}
            try {
                if (window.videojs && window.videojs.getPlayers) {
                    var players = window.videojs.getPlayers();
                    Object.keys(players).forEach(function(k) {
                        var p = players[k];
                        if (p && p.currentSrc) addStream(p.currentSrc());
                    });
                }
            } catch (e) {}
            document.querySelectorAll('script:not([src])').forEach(function(sc) {
                var txt = sc.textContent || '';
                var matches = txt.match(/https?:\/\/[^\s"'<>\\]+\.(m3u8|mpd|mp4|mkv|webm|flv|mov)(\?[^\s"'<>\\]*)?/gi);
                if (matches) {
                    matches.slice(0, 10).forEach(addStream);
                }
                var subMatches = txt.match(/https?:\/\/[^\s"'<>\\]+\.(vtt|srt|ass)(\?[^\s"'<>\\]*)?/gi);
                if (subMatches) {
                    subMatches.slice(0, 6).forEach(function(u) { addSub(u, 'Subtitle'); });
                }
            });

            var serverSel = [
                '#loadProviders a', '#loadProviders button', '#loadProviders li', '#player-list a', '.player-list a',
                '.player-options a', '.player-options button', '#server-list a', 'ul.server-list a',
                '.server-item a', '.servers a', '.servers button', '.mirror a', '.mirror-list a', 'ul.nav-tabs a', 'ul.nav-pills a',
                'a[target="iframe"]', 'a[target="player"]', 'a[href*="playeriframe"]', 'a[href*="/embed"]',
                'a[href*="sv="]', 'a[href*="server="]', 'a[href*="hydrax"]', 'a[href*="filemoon"]', 'a[href*="vidhide"]', 'a[href*="turbovip"]',
                'a[data-url]', 'a[data-src]', 'a[data-href]', 'a[data-link]', 'a[data-iframe]', 'a[data-player]', 'a[data-embed]',
                'button[data-url]', 'button[data-src]', 'button[data-iframe]', 'button[data-player]'
            ].join(', ');
            document.querySelectorAll(serverSel).forEach(function(el) {
                var u = el.getAttribute('data-url') || el.getAttribute('data-src') || el.getAttribute('data-href') || el.getAttribute('data-link') || el.getAttribute('data-iframe') || el.getAttribute('data-player') || el.getAttribute('data-embed') || el.getAttribute('href');
                addServer(cleanText(el), u);
            });
            document.querySelectorAll('select option').forEach(function(opt) {
                var v = opt.getAttribute('value') || opt.getAttribute('data-url');
                if (v && (v.startsWith('http') || v.startsWith('//') || v.startsWith('/'))) {
                    addServer(cleanText(opt), v);
                }
            });

            document.querySelectorAll('[id*="player"], [class*="player"], [id*="server"], [class*="server"], [id*="provider"], [class*="provider"], [id*="mirror"], [class*="mirror"]').forEach(function(box) {
                box.querySelectorAll('a, button, li, option').forEach(function(el) {
                    if (el.attributes) {
                        for (var i = 0; i < el.attributes.length; i++) {
                            var attrName = (el.attributes[i].name || '').toLowerCase();
                            if (/thumb|poster|image|img|avatar|icon|logo|cover|backdrop/i.test(attrName)) continue;
                            var val = (el.attributes[i].value || '').trim();
                            if (attrName === 'onclick') {
                                var om = val.match(/https?:\/\/[^\s'"()]+|\/[^\s'"()]*(player|embed|iframe)[^\s'"()]*/i);
                                if (om) addServer(cleanText(el), om[0]);
                                continue;
                            }
                            if (/^(https?:)?\/\/[^\s]+/.test(val) || /^\/(embed|player|iframe|watch|stream)/i.test(val)) {
                                if (!/\/(genre|country|year|tag|author|page|wp-content|category|director|actor)\//i.test(val)) {
                                    addServer(cleanText(el), val);
                                }
                            }
                        }
                    }
                });
            });

            document.querySelectorAll('#load-player iframe, #player-container iframe, .player-embed iframe, .video-container iframe, main iframe, iframe').forEach(function(ifr) {
                var src = absUrl(ifr.getAttribute('src') || ifr.getAttribute('data-src') || ifr.getAttribute('data-lazy-src') || ifr.getAttribute('data-litespeed-src') || ifr.getAttribute('data-embed'));
                if (src && !/challenges\.cloudflare|facebook|twitter|doubleclick|googlesyndication|adservice|recaptcha|whatsapp|googletagmanager|youtube\.com|youtu\.be/i.test(src)) {
                    if (iframes.indexOf(src) === -1) iframes.push(src);
                }
            });

            var hasBlobVideo = false;
            try {
                var playTrigger = document.querySelector('.jw-display-icon-container, .plyr__control--overlaid, .vjs-big-play-button, button[aria-label*="Play"], .play-button, #play, [class*="play-btn"]');
                if (playTrigger && !window.__layarTvClickedPlay) {
                    window.__layarTvClickedPlay = true;
                    playTrigger.click();
                }
                var vEl = document.querySelector('video');
                if (vEl) {
                    var vSrc = vEl.currentSrc || vEl.src || '';
                    if (vSrc.indexOf('blob:') === 0 || vEl.readyState >= 2) {
                        hasBlobVideo = true;
                    }
                    if (vEl.paused) {
                        var p = vEl.play();
                        if (p && p.catch) p.catch(function(){});
                    }
                }
            } catch (e) {}

            return JSON.stringify({
                streams: streams.slice(0, 12),
                subs: subs.slice(0, 6),
                iframes: iframes.slice(0, 8),
                servers: servers.slice(0, 12),
                hasBlobVideo: hasBlobVideo
            });
        })();
    """.trimIndent()
}
