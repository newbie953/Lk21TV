package com.example.data

object Lk21Scripts {

    val checkCloudflareJs: String = """
        (function() {
            var title = (document.title || '').toLowerCase();
            var html = (document.body ? document.body.innerText : '').toLowerCase();
            var hasCfForm = !!document.querySelector('#challenge-form, #cf-turnstile, .cf-browser-verification, iframe[src*="challenges.cloudflare.com"]');
            var isWaiting = title.indexOf('just a moment') !== -1 ||
                            title.indexOf('tunggu sebentar') !== -1 ||
                            title.indexOf('attention required') !== -1 ||
                            html.indexOf('checking your browser') !== -1 ||
                            html.indexOf('verify you are human') !== -1 ||
                            hasCfForm;
            return JSON.stringify({
                isCloudflare: isWaiting,
                title: document.title || '',
                bodyLen: html.length
            });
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
                var img = el.querySelector('img');
                if (!img) return '';
                var candidates = [
                    img.getAttribute('data-src'),
                    img.getAttribute('data-lazy-src'),
                    img.getAttribute('data-original'),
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
                return '';
            }
            function cleanText(el) {
                return el ? (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim() : '';
            }
            function parseCard(card, sectionName) {
                var link = card.matches('a[href]') ? card : card.querySelector('a[href]');
                if (!link) return null;
                var href = absUrl(link.getAttribute('href'));
                if (!href || href === window.location.origin + '/' || href.indexOf('#') === 0) return null;
                if (/\/(genre|country|year|tag|author|page|wp-content|category|director|actor)\//i.test(href) && !card.querySelector('img')) return null;

                var titleEl = card.querySelector('h1, h2, h3, h4, .grid-title, .title, .entry-title, figcaption, .movie-title, .poster-title');
                var title = cleanText(titleEl);
                if (!title) {
                    var img = card.querySelector('img');
                    title = (img && (img.getAttribute('alt') || img.getAttribute('title'))) || link.getAttribute('title') || cleanText(link);
                }
                title = (title || '').replace(/\s+/g, ' ').trim();
                if (!title || title.length < 2) return null;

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

            var containers = document.querySelectorAll('section, .widget, .slider-wrapper, .grid-archive, .movies-list, .row, main > div');
            containers.forEach(function(container) {
                var h = container.querySelector('h1, h2, h3, .widget-title, .header-title, .section-title');
                var secTitle = cleanText(h).replace(/Lihat Semua|View All|Selengkapnya/gi, '').trim();
                if (!secTitle || secTitle.length > 48) return;

                var cards = container.querySelectorAll('article, .mega-item, .item, .movie-item, .grid-item, .slide, figure');
                var items = [];
                var localSeen = new Set();
                cards.forEach(function(c) {
                    var parsed = parseCard(c, secTitle);
                    if (parsed && parsed.posterUrl && !localSeen.has(parsed.detailUrl)) {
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
                var allCards = document.querySelectorAll('article, .mega-item, .item, .movie-item, .grid-item, figure, .col-lg-2, .col-md-3, .col-sm-4');
                allCards.forEach(function(c) {
                    var parsed = parseCard(c, 'Katalog Film');
                    if (parsed && parsed.posterUrl && !seenGlobal.has(parsed.detailUrl)) {
                        seenGlobal.add(parsed.detailUrl);
                        fallbackItems.push(parsed);
                    }
                });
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
                if (/\/(genre|country|series|populer|terbaru|year|asian|korea|west)\//i.test(full) && !genreSeen.has(full)) {
                    genreSeen.add(full);
                    genres.push({ name: name, url: full });
                }
            });

            return JSON.stringify({
                title: document.title || '',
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
            function addServer(label, rawUrl) {
                if (!rawUrl || rawUrl === 'about:blank' || rawUrl.startsWith('#') || rawUrl.startsWith('javascript:')) return;
                if (/\.(jpg|jpeg|png|gif|webp|svg|ico|css|js|woff|woff2)(\?|$|#)/i.test(rawUrl)) return;
                if (/challenges\.cloudflare|facebook|twitter|doubleclick|googlesyndication|adservice|whatsapp|t\.me|instagram/i.test(rawUrl)) return;
                var full = absUrl(rawUrl);
                if (full && !serverSeen.has(full)) {
                    serverSeen.add(full);
                    var cleanLabel = (label || '').replace(/\s+/g, ' ').trim();
                    if (!cleanLabel || cleanLabel.length > 32) {
                        cleanLabel = 'Server ' + (servers.length + 1);
                    }
                    servers.push({ name: cleanLabel, url: full, quality: 'HD' });
                }
            }

            document.querySelectorAll('#load-player iframe, #player-container iframe, .player-embed iframe, .video-container iframe, .movie-play iframe, main iframe, iframe').forEach(function(ifr) {
                var src = ifr.getAttribute('src') || ifr.getAttribute('data-src') || ifr.getAttribute('data-lazy-src') || ifr.getAttribute('data-litespeed-src') || ifr.getAttribute('data-embed');
                addServer('Server Utama ' + (servers.length + 1), src);
            });

            var serverSelectors = [
                '#loadProviders a', '#loadProviders button', '#loadProviders li',
                '#player-list a', '.player-list a', '.player-options a', '.player-options button',
                '#server-list a', 'ul.server-list a', '.server-item a', '.servers a', '.servers button',
                '.mirror a', '.mirror-list a', '.ganti-server a', 'ul.nav-tabs a', 'ul.nav-pills a',
                'a[target="iframe"]', 'a[target="player"]', 'a[href*="playeriframe"]', 'a[href*="/embed"]',
                'a[data-url]', 'a[data-src]', 'a[data-href]', 'a[data-iframe]', 'a[data-player]', 'a[data-video]', 'a[data-server]',
                'button[data-url]', 'button[data-src]', 'button[data-iframe]', 'button[data-player]', 'li[data-url]'
            ].join(', ');

            document.querySelectorAll(serverSelectors).forEach(function(el) {
                var url = el.getAttribute('data-url') ||
                          el.getAttribute('data-src') ||
                          el.getAttribute('data-href') ||
                          el.getAttribute('data-iframe') ||
                          el.getAttribute('data-player') ||
                          el.getAttribute('data-video') ||
                          el.getAttribute('data-server') ||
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

            if (servers.length === 0) {
                document.querySelectorAll('script:not([src])').forEach(function(sc) {
                    var txt = sc.textContent || '';
                    var matches = txt.match(/https?:\/\/[^\s"'<>\\]*(playeriframe|embed|turkvip|turbovip|filemoon|vidhide|streamwish|hydrax|p2p|dood)[^\s"'<>\\]*/gi);
                    if (matches) {
                        matches.slice(0, 8).forEach(function(u) {
                            addServer('Server LK21 ' + (servers.length + 1), u);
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
                if (!document.getElementById('layartv-fs-style')) {
                    var st = document.createElement('style');
                    st.id = 'layartv-fs-style';
                    st.textContent = 'html, body { background: #000 !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; width: 100vw !important; height: 100vh !important; } header, nav, footer, aside, .sidebar, .ads, [class*="banner"], [id*="ads"] { display: none !important; }';
                    (document.head || document.documentElement).appendChild(st);
                }
                var v = document.querySelector('video');
                if (v) {
                    v.style.position = 'fixed';
                    v.style.inset = '0';
                    v.style.top = '0';
                    v.style.left = '0';
                    v.style.width = '100vw';
                    v.style.height = '100vh';
                    v.style.zIndex = '2147483647';
                    v.style.background = '#000';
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
                if (ifr && !/challenges\.cloudflare|facebook|twitter|doubleclick/i.test(ifr.src || '')) {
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
                    ifr.style.zIndex = '2147483647';
                    ifr.style.background = '#000';
                    return 'iframe-fullscreen';
                }
            } catch (e) {}
            return 'none';
        })();
    """.trimIndent()

    val streamHookJs: String = """
        (function() {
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
                if (/challenges\.cloudflare|facebook|twitter|doubleclick|googlesyndication|adservice|whatsapp|t\.me/i.test(u)) return;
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
                '#loadProviders a', '#loadProviders button', '#player-list a', '.player-list a',
                '.player-options a', '.player-options button', '#server-list a', 'ul.server-list a',
                '.server-item a', '.servers a', '.mirror a', 'ul.nav-tabs a', 'ul.nav-pills a',
                'a[target="iframe"]', 'a[target="player"]', 'a[href*="playeriframe"]', 'a[href*="/embed"]',
                'a[data-url]', 'a[data-src]', 'a[data-iframe]', 'a[data-player]', 'button[data-url]', 'button[data-src]'
            ].join(', ');
            document.querySelectorAll(serverSel).forEach(function(el) {
                var u = el.getAttribute('data-url') || el.getAttribute('data-src') || el.getAttribute('data-iframe') || el.getAttribute('data-player') || el.getAttribute('href');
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
                if (src && !/challenges\.cloudflare|facebook|twitter|doubleclick|googlesyndication|adservice|recaptcha|whatsapp/i.test(src)) {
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
