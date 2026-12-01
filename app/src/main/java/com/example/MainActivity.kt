package com.example

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppScreen
import com.example.model.DetailState
import com.example.model.RemoteDestination
import com.example.ui.MainViewModel
import com.example.ui.components.TvNavigationRail
import com.example.ui.components.TvTopStatusBar
import com.example.ui.screens.CategoriesTvScreen
import com.example.ui.screens.FavoritesTvScreen
import com.example.ui.screens.HomeTvScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.screens.SearchTvScreen
import com.example.ui.screens.SettingsTvScreen
import com.example.ui.screens.TvPlayerScreen
import com.example.ui.screens.TvPortalBrowserScreen
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.LayarTvTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            LayarTvTheme {
                LayarTvApp()
            }
        }
    }
}

@Composable
fun LayarTvApp(
    viewModel: MainViewModel = viewModel()
) {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { }
    }

    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val currentScreen = backStack.lastOrNull() ?: AppScreen.MainTab(RemoteDestination.HOME)

    val baseUrl by viewModel.baseUrl.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val searchLoading by viewModel.searchLoading.collectAsStateWithLifecycle()
    val searchStatus by viewModel.searchStatusMessage.collectAsStateWithLifecycle()
    val selectedGenre by viewModel.selectedGenre.collectAsStateWithLifecycle()
    val categoryMovies by viewModel.categoryMovies.collectAsStateWithLifecycle()
    val categoryLoading by viewModel.categoryLoading.collectAsStateWithLifecycle()
    val categoryError by viewModel.categoryError.collectAsStateWithLifecycle()
    val portalUrl by viewModel.portalUrl.collectAsStateWithLifecycle()
    val adBlockEnabled by viewModel.adBlockEnabled.collectAsStateWithLifecycle()
    val cursorSpeed by viewModel.cursorSpeed.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaObsidian)
    ) {
        // Window-attached 1dp headless scraper WebView (invisible via View.INVISIBLE without Compose graphicsLayer)
        AndroidView(
            modifier = Modifier.size(1.dp),
            factory = { ctx ->
                runCatching {
                    WebView(ctx).also { wv ->
                        viewModel.attachScraperWebView(wv)
                    }
                }.getOrElse {
                    android.view.View(ctx)
                }
            }
        )

        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screenTransition",
            modifier = Modifier.fillMaxSize()
        ) { screen ->
            when (screen) {
                is AppScreen.MainTab -> {
                    if (screen.tab != RemoteDestination.HOME && screen.tab != RemoteDestination.PORTAL) {
                        BackHandler { viewModel.navigateBack() }
                    }

                    if (screen.tab == RemoteDestination.PORTAL) {
                        TvPortalBrowserScreen(
                            initialUrl = portalUrl,
                            baseUrl = baseUrl,
                            adBlockEnabled = adBlockEnabled,
                            cursorSpeed = cursorSpeed,
                            onCatalogExtracted = { rawJson, src ->
                                viewModel.syncCatalogFromPortalJson(rawJson, src)
                            },
                            onPlayDirectStream = { streamUrl, pageTitle, pageUrl ->
                                val server = com.example.model.StreamServer(
                                    name = "Server Utama",
                                    url = streamUrl,
                                    quality = "HD"
                                )
                                viewModel.openPlayer(
                                    title = pageTitle,
                                    streamUrl = streamUrl,
                                    servers = listOf(server),
                                    selectedIndex = 0,
                                    detailPageUrl = pageUrl
                                )
                            },
                            onBackToHome = { viewModel.selectTab(RemoteDestination.HOME) }
                        )
                    } else {
                        // Full Android TV Layout: Persistent Left Navigation Rail + TV Top Bar + 10-Foot Content
                        Row(modifier = Modifier.fillMaxSize()) {
                            TvNavigationRail(
                                selectedTab = screen.tab,
                                onSelectTab = { viewModel.selectTab(it) }
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            ) {
                                TvTopStatusBar(
                                    currentTab = screen.tab,
                                    sourceUrl = baseUrl
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                ) {
                                    MainTabContent(
                                        tab = screen.tab,
                                        viewModel = viewModel,
                                        baseUrl = baseUrl,
                                        catalogState = catalogState,
                                        favorites = favorites,
                                        history = history,
                                        searchQuery = searchQuery,
                                        searchResults = searchResults,
                                        searchLoading = searchLoading,
                                        searchStatus = searchStatus,
                                        selectedGenre = selectedGenre,
                                        categoryMovies = categoryMovies,
                                        categoryLoading = categoryLoading,
                                        categoryError = categoryError,
                                        adBlockEnabled = adBlockEnabled,
                                        cursorSpeed = cursorSpeed
                                    )
                                }
                            }
                        }
                    }
                }

                is AppScreen.Detail -> {
                    val activeMovie = (detailState as? DetailState.Success)?.detail?.movie ?: screen.movie
                    val isFav = favorites.any { it.detailUrl == activeMovie.detailUrl || it.id == activeMovie.id }
                    MovieDetailScreen(
                        movie = screen.movie,
                        detailState = detailState,
                        isFavorite = isFav,
                        onBack = { viewModel.navigateBack() },
                        onPlay = { title, url, servers, idx ->
                            viewModel.openPlayer(
                                title = title,
                                streamUrl = url,
                                servers = servers,
                                selectedIndex = idx,
                                detailPageUrl = activeMovie.detailUrl,
                                movieForHistory = activeMovie
                            )
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onOpenMovie = { viewModel.openMovieDetail(it) },
                        onRetry = { viewModel.loadMovieDetail(screen.movie) }
                    )
                }

                is AppScreen.Player -> {
                    TvPlayerScreen(
                        title = screen.title,
                        streamUrl = screen.streamUrl,
                        servers = screen.servers,
                        selectedServerIndex = screen.selectedServerIndex,
                        detailPageUrl = screen.detailPageUrl,
                        baseUrl = baseUrl,
                        adBlockEnabled = adBlockEnabled,
                        cursorSpeed = cursorSpeed,
                        onSwitchServer = { idx -> viewModel.switchPlayerServer(idx) },
                        onServersDiscovered = { discovered -> viewModel.mergeDiscoveredPlayerServers(discovered) },
                        onBack = { viewModel.navigateBack() }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    tab: RemoteDestination,
    viewModel: MainViewModel,
    baseUrl: String,
    catalogState: com.example.model.CatalogState,
    favorites: List<com.example.model.MovieItem>,
    history: List<com.example.model.MovieItem>,
    searchQuery: String,
    searchResults: List<com.example.model.MovieItem>,
    searchLoading: Boolean,
    searchStatus: String?,
    selectedGenre: com.example.model.GenreLink?,
    categoryMovies: List<com.example.model.MovieItem>,
    categoryLoading: Boolean,
    categoryError: String?,
    adBlockEnabled: Boolean,
    cursorSpeed: Float
) {
    when (tab) {
        RemoteDestination.HOME -> {
            HomeTvScreen(
                catalogState = catalogState,
                baseUrl = baseUrl,
                favorites = favorites,
                history = history,
                onMovieClick = { viewModel.openMovieDetail(it) },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onRetry = { viewModel.loadHomeCatalog(baseUrl) },
                onOpenPortal = { viewModel.openPortalAt(it) }
            )
        }

        RemoteDestination.SEARCH -> {
            SearchTvScreen(
                query = searchQuery,
                results = searchResults,
                isLoading = searchLoading,
                statusMessage = searchStatus,
                baseUrl = baseUrl,
                onQueryChange = { viewModel.updateSearchQuery(it) },
                onSearch = { viewModel.performSearch(it) },
                onMovieClick = { viewModel.openMovieDetail(it) },
                onOpenPortal = { viewModel.openPortalAt(it) }
            )
        }

        RemoteDestination.CATEGORIES -> {
            CategoriesTvScreen(
                genres = viewModel.buildGenresList(),
                selectedGenre = selectedGenre,
                movies = categoryMovies,
                isLoading = categoryLoading,
                errorMessage = categoryError,
                onSelectGenre = { viewModel.loadCategory(it) },
                onMovieClick = { viewModel.openMovieDetail(it) },
                onOpenPortal = { viewModel.openPortalAt(it) }
            )
        }

        RemoteDestination.FAVORITES -> {
            FavoritesTvScreen(
                favorites = favorites,
                history = history,
                onMovieClick = { viewModel.openMovieDetail(it) },
                onClearHistory = { viewModel.clearHistory() },
                onClearFavorites = { viewModel.clearFavorites() }
            )
        }

        RemoteDestination.SETTINGS -> {
            SettingsTvScreen(
                currentBaseUrl = baseUrl,
                adBlockEnabled = adBlockEnabled,
                cursorSpeed = cursorSpeed,
                onSaveBaseUrl = { viewModel.updateBaseUrl(it) },
                onToggleAdBlock = { viewModel.setAdBlockEnabled(it) },
                onChangeCursorSpeed = { viewModel.setCursorSpeed(it) },
                onClearHistory = { viewModel.clearHistory() }
            )
        }

        RemoteDestination.PORTAL -> Unit
    }
}
