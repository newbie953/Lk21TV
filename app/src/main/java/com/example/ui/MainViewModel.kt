package com.example.ui

import android.app.Application
import android.net.Uri
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Lk21WebScraperEngine
import com.example.data.UserPreferencesRepository
import com.example.model.AppScreen
import com.example.model.CatalogState
import com.example.model.DetailState
import com.example.model.GenreLink
import com.example.model.MovieItem
import com.example.model.RemoteDestination
import com.example.model.StreamServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val scraper = Lk21WebScraperEngine(application)

    val baseUrl: StateFlow<String> = prefsRepo.baseUrlFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferencesRepository.DEFAULT_BASE_URL)

    private val _resolvedBaseUrl = MutableStateFlow<String?>(null)
    val activeSourceUrl: StateFlow<String> = combine(baseUrl, _resolvedBaseUrl) { base, resolved ->
        resolved ?: base
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferencesRepository.DEFAULT_BASE_URL)

    val isCloudflareVerifying: StateFlow<Boolean> = scraper.isCloudflareVerifying

    val favorites: StateFlow<List<MovieItem>> = prefsRepo.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<MovieItem>> = prefsRepo.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adBlockEnabled: StateFlow<Boolean> = prefsRepo.adBlockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val _backStack = MutableStateFlow<List<AppScreen>>(
        listOf(AppScreen.MainTab(RemoteDestination.HOME))
    )
    val backStack: StateFlow<List<AppScreen>> = _backStack.asStateFlow()

    private val _catalogState = MutableStateFlow<CatalogState>(CatalogState.Loading)
    val catalogState: StateFlow<CatalogState> = _catalogState.asStateFlow()

    private val _detailState = MutableStateFlow<DetailState>(DetailState.Idle)
    val detailState: StateFlow<DetailState> = _detailState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<MovieItem>>(emptyList())
    val searchResults: StateFlow<List<MovieItem>> = _searchResults.asStateFlow()

    private val _searchLoading = MutableStateFlow(false)
    val searchLoading: StateFlow<Boolean> = _searchLoading.asStateFlow()

    private val _searchStatusMessage = MutableStateFlow<String?>(null)
    val searchStatusMessage: StateFlow<String?> = _searchStatusMessage.asStateFlow()

    private val _selectedGenre = MutableStateFlow<GenreLink?>(null)
    val selectedGenre: StateFlow<GenreLink?> = _selectedGenre.asStateFlow()

    private val _categoryMovies = MutableStateFlow<List<MovieItem>>(emptyList())
    val categoryMovies: StateFlow<List<MovieItem>> = _categoryMovies.asStateFlow()

    private val _categoryLoading = MutableStateFlow(false)
    val categoryLoading: StateFlow<Boolean> = _categoryLoading.asStateFlow()

    private val _categoryError = MutableStateFlow<String?>(null)
    val categoryError: StateFlow<String?> = _categoryError.asStateFlow()

    val curatedGenres: List<GenreLink> = listOf(
        GenreLink("Terbaru", "https://tv13.lk21official.cc/latest/"),
        GenreLink("Populer", "https://tv13.lk21official.cc/populer/"),
        GenreLink("Action", "https://tv13.lk21official.cc/genre/action/"),
        GenreLink("Adventure", "https://tv13.lk21official.cc/genre/adventure/"),
        GenreLink("Horror", "https://tv13.lk21official.cc/genre/horror/"),
        GenreLink("Comedy", "https://tv13.lk21official.cc/genre/comedy/"),
        GenreLink("Drama", "https://tv13.lk21official.cc/genre/drama/"),
        GenreLink("Sci-Fi", "https://tv13.lk21official.cc/genre/sci-fi/"),
        GenreLink("Thriller", "https://tv13.lk21official.cc/genre/thriller/"),
        GenreLink("Animation", "https://tv13.lk21official.cc/genre/animation/"),
        GenreLink("Korea", "https://tv13.lk21official.cc/country/south-korea/"),
        GenreLink("Indonesia", "https://tv13.lk21official.cc/country/indonesia/")
    )

    init {
        viewModelScope.launch {
            val savedBase = prefsRepo.baseUrlFlow.first()
            loadHomeCatalog(savedBase)
        }
    }

    fun attachScraperWebView(webView: WebView) {
        scraper.attachWindowWebView(webView)
    }

    fun cancelCloudflareVerification() {
        scraper.cancelCloudflareVerification()
    }

    fun pauseScraperWebView() {
        scraper.pauseAttachedWebView()
    }

    fun resumeScraperWebViewIfVerifying() {
        scraper.resumeAttachedWebViewIfVerifying()
    }

    fun selectTab(tab: RemoteDestination) {
        _backStack.value = listOf(AppScreen.MainTab(tab))
        if (tab == RemoteDestination.CATEGORIES && _categoryMovies.value.isEmpty() && !_categoryLoading.value) {
            val initialGenre = buildGenresList().firstOrNull()
            if (initialGenre != null) {
                loadCategory(initialGenre)
            }
        }
    }

    fun openCategoryTab(genre: GenreLink? = null) {
        _backStack.value = listOf(AppScreen.MainTab(RemoteDestination.CATEGORIES))
        val target = genre ?: buildGenresList().firstOrNull()
        if (target != null) {
            loadCategory(target)
        }
    }

    fun openMovieDetail(movie: MovieItem) {
        val alignedMovie = remapMovieToActiveSource(movie)
        _backStack.value = _backStack.value + AppScreen.Detail(alignedMovie)
        loadMovieDetail(alignedMovie)
    }

    fun openPlayer(
        title: String,
        streamUrl: String,
        servers: List<StreamServer>,
        selectedIndex: Int,
        detailPageUrl: String,
        movieForHistory: MovieItem? = null
    ) {
        val alignedDetailUrl = remapUrlToActiveSource(detailPageUrl)
        val alignedServers = servers.map { srv ->
            srv.copy(url = remapUrlToActiveSource(srv.url))
        }
        val alignedStreamUrl = remapUrlToActiveSource(streamUrl)
        if (movieForHistory != null) {
            viewModelScope.launch { prefsRepo.addToHistory(remapMovieToActiveSource(movieForHistory)) }
        }
        _backStack.value = _backStack.value + AppScreen.Player(
            title = title,
            streamUrl = alignedStreamUrl,
            servers = alignedServers,
            selectedServerIndex = selectedIndex,
            detailPageUrl = alignedDetailUrl
        )
    }

    fun switchPlayerServer(index: Int) {
        val current = _backStack.value.lastOrNull() as? AppScreen.Player ?: return
        val target = current.servers.getOrNull(index) ?: return
        val updated = current.copy(
            streamUrl = target.url,
            selectedServerIndex = index
        )
        _backStack.value = _backStack.value.dropLast(1) + updated
    }

    fun mergeDiscoveredPlayerServers(discovered: List<StreamServer>) {
        if (discovered.isEmpty()) return
        val current = _backStack.value.lastOrNull() as? AppScreen.Player ?: return
        val nonArticleDiscovered = discovered.filter { it.url != current.detailPageUrl }
        val baseList = if (nonArticleDiscovered.isNotEmpty()) {
            (current.servers + discovered).filterNot { it.url == current.detailPageUrl }
        } else {
            current.servers + discovered
        }
        val merged = baseList
            .groupBy { it.url }
            .values
            .map { group ->
                group.firstOrNull { srv ->
                    !srv.name.equals("Server Utama", ignoreCase = true) &&
                        !srv.name.startsWith("Server ", ignoreCase = true)
                } ?: group.first()
            }
            .ifEmpty { current.servers }

        val updatedStreamUrl = if (current.streamUrl == current.detailPageUrl && merged.first().url != current.detailPageUrl) {
            merged.first().url
        } else {
            current.streamUrl
        }
        val updatedIdx = merged.indexOfFirst { it.url == updatedStreamUrl }.takeIf { it >= 0 }
            ?: current.selectedServerIndex.coerceIn(0, (merged.size - 1).coerceAtLeast(0))

        if (merged != current.servers || updatedStreamUrl != current.streamUrl || updatedIdx != current.selectedServerIndex) {
            _backStack.value = _backStack.value.dropLast(1) + current.copy(
                streamUrl = updatedStreamUrl,
                servers = merged,
                selectedServerIndex = updatedIdx
            )
        }
    }

    fun navigateBack(): Boolean {
        val stack = _backStack.value
        return if (stack.size > 1) {
            _backStack.value = stack.dropLast(1)
            true
        } else {
            val currentTab = (stack.firstOrNull() as? AppScreen.MainTab)?.tab
            if (currentTab != null && currentTab != RemoteDestination.HOME) {
                _backStack.value = listOf(AppScreen.MainTab(RemoteDestination.HOME))
                true
            } else {
                false
            }
        }
    }

    private fun originOf(url: String): String {
        return runCatching {
            val u = Uri.parse(url)
            if (!u.scheme.isNullOrBlank() && !u.authority.isNullOrBlank()) {
                "${u.scheme}://${u.authority}"
            } else {
                url.trimEnd('/')
            }
        }.getOrElse { url.trimEnd('/') }
    }

    private fun activeBaseRoot(): String {
        return (_resolvedBaseUrl.value ?: baseUrl.value).trimEnd('/')
    }

    private fun isKnownMirrorFamilyHost(host: String): Boolean {
        val h = host.lowercase()
        return h.contains("lk21official") ||
            h.contains("layarkaca") ||
            h.contains("nontondrama") ||
            h.contains("dunia21")
    }

    private fun remapUrlToActiveSource(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return trimmed
        val targetOrigin = originOf(activeBaseRoot())
        if (trimmed.startsWith("/")) return "$targetOrigin$trimmed"
        if (trimmed.startsWith("//")) return "https:$trimmed"
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return trimmed
        return runCatching {
            val parsed = Uri.parse(trimmed)
            val rawHost = parsed.host?.lowercase().orEmpty()
            val targetParsed = Uri.parse(targetOrigin)
            val targetHost = targetParsed.host?.lowercase().orEmpty()
            if (rawHost.isNotBlank() &&
                targetHost.isNotBlank() &&
                rawHost != targetHost &&
                isKnownMirrorFamilyHost(rawHost) &&
                isKnownMirrorFamilyHost(targetHost)
            ) {
                parsed.buildUpon()
                    .scheme(targetParsed.scheme ?: "https")
                    .encodedAuthority(targetParsed.encodedAuthority)
                    .build()
                    .toString()
            } else {
                trimmed
            }
        }.getOrDefault(trimmed)
    }

    private fun remapMovieToActiveSource(movie: MovieItem): MovieItem {
        val remappedDetail = remapUrlToActiveSource(movie.detailUrl)
        return if (remappedDetail != movie.detailUrl) {
            movie.copy(id = remappedDetail, detailUrl = remappedDetail)
        } else {
            movie
        }
    }

    fun loadHomeCatalog(targetUrl: String = baseUrl.value) {
        viewModelScope.launch {
            _catalogState.value = CatalogState.Loading

            val normalizedTarget = targetUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
            var workingRoot = originOf(normalizedTarget)
            var result = scraper.loadAndScrapeCatalog(normalizedTarget)

            // Follow site-provided mirror redirect if homepage was a clean notice page
            if (result.rows.isEmpty() && !result.isChallengePending && result.redirectCandidate.isNotBlank()) {
                val redir = result.redirectCandidate
                result = scraper.loadAndScrapeCatalog(redir)
                if (result.rows.isNotEmpty()) {
                    workingRoot = originOf(result.finalUrl.ifBlank { redir })
                }
            }

            // If homepage loaded cleanly without Cloudflare/network failure but had no movie rows, check '/latest/' once
            if (result.rows.isEmpty() && !result.isChallengePending && result.errorMessage == null) {
                val effectiveOrigin = originOf(result.finalUrl.ifBlank { normalizedTarget })
                val latestRes = scraper.loadAndScrapeCatalog("$effectiveOrigin/latest/")
                if (latestRes.rows.isNotEmpty()) {
                    workingRoot = originOf(latestRes.finalUrl.ifBlank { effectiveOrigin })
                    result = latestRes
                }
            }

            // Only if the primary domain itself failed to connect (not a stalled Cloudflare screen), probe mirrors quietly via OkHttp first
            if (result.rows.isEmpty() && !result.isChallengePending && result.errorMessage != null &&
                normalizedTarget.contains("lk21", ignoreCase = true)
            ) {
                val mirrorCandidates = listOf(
                    "https://tv14.lk21official.cc/",
                    "https://tv15.lk21official.cc/",
                    "https://tv12.lk21official.cc/",
                    "https://lk21official.cc/",
                    "https://lk21official.cfd/"
                ).filter { originOf(it) != originOf(normalizedTarget) }

                for (mirror in mirrorCandidates) {
                    val reachableUrl = scraper.probeMirrorReachable(mirror) ?: continue
                    val mRes = scraper.loadAndScrapeCatalog(reachableUrl)
                    if (mRes.rows.isNotEmpty()) {
                        result = mRes
                        workingRoot = originOf(mRes.finalUrl.ifBlank { reachableUrl })
                        break
                    }
                }
            }

            if (result.rows.isNotEmpty()) {
                if (result.finalUrl.isNotBlank()) {
                    workingRoot = originOf(result.finalUrl)
                }
                _resolvedBaseUrl.value = "$workingRoot/"
                val featured = result.rows.firstOrNull()?.movies?.firstOrNull()
                _catalogState.value = CatalogState.Success(
                    featured = featured,
                    rows = result.rows,
                    genres = result.genres,
                    sourceUrl = "$workingRoot/"
                )
            } else {
                _catalogState.value = CatalogState.Error(
                    message = result.errorMessage
                        ?: "Gagal memuat daftar film dari $targetUrl. Pastikan koneksi internet aktif lalu tekan Coba Lagi.",
                    targetUrl = targetUrl
                )
            }
        }
    }

    fun loadMovieDetail(movie: MovieItem) {
        viewModelScope.launch {
            val targetMovie = remapMovieToActiveSource(movie)
            val sourceRoot = activeBaseRoot()
            _detailState.value = DetailState.Loading(targetMovie)
            var result = scraper.loadAndScrapeMovieDetail(targetMovie, sourceBaseUrl = "$sourceRoot/")
            if (result.detail == null && targetMovie.detailUrl != movie.detailUrl) {
                result = scraper.loadAndScrapeMovieDetail(movie, sourceBaseUrl = "$sourceRoot/")
            }
            val effectiveMovie = result.detail?.movie ?: targetMovie
            val resolved = if (result.detail != null) {
                result.detail
            } else {
                com.example.model.MovieDetail(
                    movie = effectiveMovie,
                    synopsis = "Siap diputar langsung dari ${effectiveMovie.detailUrl}",
                    servers = listOf(
                        StreamServer(
                            name = "Server Utama",
                            url = effectiveMovie.detailUrl,
                            quality = effectiveMovie.quality.ifBlank { "HD" }
                        )
                    )
                )
            }
            _detailState.value = DetailState.Success(resolved)

            // If user already tapped Play while details were still loading, upgrade Player with detected servers
            if (resolved.servers.isNotEmpty()) {
                val updatedStack = _backStack.value.map { screen ->
                    if (screen is AppScreen.Player &&
                        (screen.detailPageUrl == effectiveMovie.detailUrl || screen.detailPageUrl == movie.detailUrl)
                    ) {
                        val wasPlaceholder = screen.servers.size <= 1 &&
                            (screen.streamUrl == effectiveMovie.detailUrl || screen.streamUrl == movie.detailUrl)
                        val merged = (resolved.servers + screen.servers)
                            .filterNot {
                                (it.url == effectiveMovie.detailUrl || it.url == movie.detailUrl) &&
                                    resolved.servers.any { r -> r.url != effectiveMovie.detailUrl && r.url != movie.detailUrl }
                            }
                            .distinctBy { it.url }
                            .ifEmpty { resolved.servers }
                        if (wasPlaceholder) {
                            screen.copy(
                                streamUrl = merged.first().url,
                                servers = merged,
                                selectedServerIndex = 0
                            )
                        } else {
                            screen.copy(servers = merged)
                        }
                    } else {
                        screen
                    }
                }
                _backStack.value = updatedStack
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun performSearch(query: String = _searchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        _searchQuery.value = trimmed
        viewModelScope.launch {
            _searchLoading.value = true
            _searchStatusMessage.value = null
            val root = activeBaseRoot()
            val siteOrigin = originOf(root)
            val encoded = Uri.encode(trimmed)
            val candidates = linkedSetOf<String>().apply {
                add("$root/?s=$encoded")
                if (siteOrigin != root) {
                    add("$siteOrigin/?s=$encoded")
                }
                add("$siteOrigin/search/$encoded/")
                add("$siteOrigin/search?q=$encoded")
            }

            var finalResult: com.example.data.ScrapedCatalogPayload? = null
            for (searchUrl in candidates) {
                val attempt = scraper.loadAndScrapeCatalog(searchUrl, refererUrl = "$root/")
                finalResult = attempt
                if (attempt.rows.isNotEmpty() || attempt.isChallengePending || attempt.errorMessage != null) {
                    break
                }
            }

            // If configured source is an unreachable LK21 domain and no resolved mirror exists yet, try reachable mirror
            if ((finalResult == null || finalResult.rows.isEmpty()) &&
                finalResult?.isChallengePending != true &&
                finalResult?.errorMessage != null &&
                _resolvedBaseUrl.value == null &&
                siteOrigin.contains("lk21", ignoreCase = true)
            ) {
                val mirrors = listOf(
                    "https://tv14.lk21official.cc",
                    "https://tv15.lk21official.cc",
                    "https://tv12.lk21official.cc",
                    "https://lk21official.cc"
                ).filter { it != siteOrigin }
                for (mirror in mirrors) {
                    val reachable = scraper.probeMirrorReachable("$mirror/") ?: continue
                    val mOrigin = originOf(reachable)
                    val mRes = scraper.loadAndScrapeCatalog("$mOrigin/?s=$encoded", refererUrl = "$mOrigin/")
                    if (mRes.rows.isNotEmpty()) {
                        _resolvedBaseUrl.value = "$mOrigin/"
                        finalResult = mRes
                        break
                    }
                }
            }

            _searchLoading.value = false
            val foundMovies = finalResult?.rows?.flatMap { it.movies }?.distinctBy { it.detailUrl }.orEmpty()
            if (foundMovies.isNotEmpty()) {
                _searchResults.value = foundMovies
            } else {
                _searchResults.value = emptyList()
                _searchStatusMessage.value = finalResult?.errorMessage
                    ?: "Tidak ditemukan hasil untuk \"$trimmed\" di $siteOrigin."
            }
        }
    }

    fun buildGenresList(): List<GenreLink> {
        val scraped = (catalogState.value as? CatalogState.Success)?.genres.orEmpty()
        if (scraped.isNotEmpty()) return scraped
        val base = activeBaseRoot()
        return curatedGenres.map { g ->
            val path = g.url.removePrefix("https://tv13.lk21official.cc")
            g.copy(url = "$base$path")
        }
    }

    fun loadCategory(genre: GenreLink) {
        _selectedGenre.value = genre
        viewModelScope.launch {
            _categoryLoading.value = true
            _categoryError.value = null
            val root = activeBaseRoot()
            val targetUrl = remapUrlToActiveSource(genre.url)
            val result = scraper.loadAndScrapeCatalog(targetUrl, refererUrl = "$root/")
            _categoryLoading.value = false
            if (result.rows.isNotEmpty()) {
                _categoryMovies.value = result.rows.flatMap { it.movies }.distinctBy { it.detailUrl }
            } else {
                _categoryMovies.value = emptyList()
                _categoryError.value = result.errorMessage
                    ?: "Gagal memuat kategori ${genre.name}. Coba muat ulang."
            }
        }
    }

    fun toggleFavorite(movie: MovieItem) {
        viewModelScope.launch { prefsRepo.toggleFavorite(movie) }
    }

    fun isFavorite(movie: MovieItem): Boolean {
        return favorites.value.any { it.detailUrl == movie.detailUrl || it.id == movie.id }
    }

    fun updateBaseUrl(newUrl: String) {
        viewModelScope.launch {
            _resolvedBaseUrl.value = null
            _searchResults.value = emptyList()
            _searchStatusMessage.value = null
            _categoryMovies.value = emptyList()
            _categoryError.value = null
            _selectedGenre.value = null
            _detailState.value = DetailState.Idle
            prefsRepo.setBaseUrl(newUrl)
            val updated = prefsRepo.baseUrlFlow.first()
            loadHomeCatalog(updated)
        }
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAdBlockEnabled(enabled) }
    }

    fun clearHistory() {
        viewModelScope.launch { prefsRepo.clearHistory() }
    }

    fun clearFavorites() {
        viewModelScope.launch { prefsRepo.clearFavorites() }
    }

    override fun onCleared() {
        super.onCleared()
        scraper.destroy()
    }
}
