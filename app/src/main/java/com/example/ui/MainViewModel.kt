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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val scraper = Lk21WebScraperEngine(application)

    val baseUrl: StateFlow<String> = prefsRepo.baseUrlFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferencesRepository.DEFAULT_BASE_URL)

    val favorites: StateFlow<List<MovieItem>> = prefsRepo.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<MovieItem>> = prefsRepo.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adBlockEnabled: StateFlow<Boolean> = prefsRepo.adBlockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val cursorSpeed: StateFlow<Float> = prefsRepo.cursorSpeedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 18f)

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

    private val _portalUrl = MutableStateFlow(UserPreferencesRepository.DEFAULT_BASE_URL)
    val portalUrl: StateFlow<String> = _portalUrl.asStateFlow()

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
            _portalUrl.value = savedBase
            loadHomeCatalog(savedBase)
        }
    }

    fun attachScraperWebView(webView: WebView) {
        scraper.attachWindowWebView(webView)
    }

    fun selectTab(tab: RemoteDestination) {
        if (tab == RemoteDestination.PORTAL) {
            _portalUrl.value = baseUrl.value
        }
        _backStack.value = listOf(AppScreen.MainTab(tab))
        if (tab == RemoteDestination.CATEGORIES && _categoryMovies.value.isEmpty() && !_categoryLoading.value) {
            val initialGenre = buildGenresList().firstOrNull()
            if (initialGenre != null) {
                loadCategory(initialGenre)
            }
        }
    }

    fun openPortalAt(url: String) {
        _portalUrl.value = url
        _backStack.value = listOf(AppScreen.MainTab(RemoteDestination.PORTAL))
    }

    fun openMovieDetail(movie: MovieItem) {
        _backStack.value = _backStack.value + AppScreen.Detail(movie)
        loadMovieDetail(movie)
    }

    fun openPlayer(
        title: String,
        streamUrl: String,
        servers: List<StreamServer>,
        selectedIndex: Int,
        detailPageUrl: String,
        movieForHistory: MovieItem? = null
    ) {
        if (movieForHistory != null) {
            viewModelScope.launch { prefsRepo.addToHistory(movieForHistory) }
        }
        _backStack.value = _backStack.value + AppScreen.Player(
            title = title,
            streamUrl = streamUrl,
            servers = servers,
            selectedServerIndex = selectedIndex,
            detailPageUrl = detailPageUrl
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
        val merged = (current.servers + discovered).distinctBy { it.url }
        if (merged.size != current.servers.size) {
            _backStack.value = _backStack.value.dropLast(1) + current.copy(servers = merged)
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

    fun loadHomeCatalog(targetUrl: String = baseUrl.value) {
        viewModelScope.launch {
            _catalogState.value = CatalogState.Loading
            val result = scraper.loadAndScrapeCatalog(targetUrl)
            when {
                result.rows.isNotEmpty() -> {
                    val featured = result.rows.firstOrNull()?.movies?.firstOrNull()
                    _catalogState.value = CatalogState.Success(
                        featured = featured,
                        rows = result.rows,
                        genres = result.genres,
                        sourceUrl = targetUrl
                    )
                }
                else -> {
                    _catalogState.value = CatalogState.ChannelHub(
                        targetUrl = targetUrl,
                        genres = buildGenresList()
                    )
                }
            }
        }
    }

    fun syncCatalogFromPortalJson(rawJson: String, sourceUrl: String) {
        val parsed = scraper.parseCatalogJson(rawJson)
        if (parsed.rows.isNotEmpty()) {
            val featured = parsed.rows.firstOrNull()?.movies?.firstOrNull()
            _catalogState.value = CatalogState.Success(
                featured = featured,
                rows = parsed.rows,
                genres = parsed.genres,
                sourceUrl = sourceUrl
            )
        }
    }

    fun loadMovieDetail(movie: MovieItem) {
        viewModelScope.launch {
            _detailState.value = DetailState.Loading(movie)
            val result = scraper.loadAndScrapeMovieDetail(movie)
            val resolved = if (result.detail != null) {
                result.detail
            } else {
                com.example.model.MovieDetail(
                    movie = movie,
                    synopsis = "Siap diputar langsung dari ${movie.detailUrl}",
                    servers = listOf(
                        StreamServer(
                            name = "Server Utama",
                            url = movie.detailUrl,
                            quality = movie.quality.ifBlank { "HD" }
                        )
                    )
                )
            }
            _detailState.value = DetailState.Success(resolved)

            // If user already tapped Play while details were still loading, upgrade Player with LK21's servers
            if (resolved.servers.isNotEmpty()) {
                val updatedStack = _backStack.value.map { screen ->
                    if (screen is AppScreen.Player && screen.detailPageUrl == movie.detailUrl) {
                        val wasPlaceholder = screen.servers.size <= 1 && screen.streamUrl == movie.detailUrl
                        val merged = (resolved.servers + screen.servers)
                            .filterNot { it.url == movie.detailUrl && resolved.servers.any { r -> r.url != movie.detailUrl } }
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
            val root = baseUrl.value.trimEnd('/')
            val searchUrl = "$root/?s=${Uri.encode(trimmed)}"
            val result = scraper.loadAndScrapeCatalog(searchUrl)
            _searchLoading.value = false
            if (result.rows.isNotEmpty()) {
                _searchResults.value = result.rows.flatMap { it.movies }.distinctBy { it.detailUrl }
            } else {
                _searchResults.value = emptyList()
                _searchStatusMessage.value = "Menampilkan hasil langsung di Mode Web TV atau coba kata kunci lain."
            }
        }
    }

    fun buildGenresList(): List<GenreLink> {
        val scraped = (catalogState.value as? CatalogState.Success)?.genres.orEmpty()
        if (scraped.isNotEmpty()) return scraped
        val base = baseUrl.value.trimEnd('/')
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
            val result = scraper.loadAndScrapeCatalog(genre.url)
            _categoryLoading.value = false
            if (result.rows.isNotEmpty()) {
                _categoryMovies.value = result.rows.flatMap { it.movies }.distinctBy { it.detailUrl }
            } else {
                _categoryMovies.value = emptyList()
                _categoryError.value = "Ketuk 'Tampilkan Halaman Kategori' di bawah untuk melihat daftar film ${genre.name}."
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
            prefsRepo.setBaseUrl(newUrl)
            val updated = prefsRepo.baseUrlFlow.first()
            _portalUrl.value = updated
            loadHomeCatalog(updated)
        }
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAdBlockEnabled(enabled) }
    }

    fun setCursorSpeed(speed: Float) {
        viewModelScope.launch { prefsRepo.setCursorSpeed(speed) }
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
