package com.example

import android.graphics.Color
import android.os.Bundle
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppScreen
import com.example.model.DetailState
import com.example.model.RemoteDestination
import com.example.ui.MainViewModel
import com.example.ui.components.TvBottomNavigationBar
import com.example.ui.components.TvNavigationRail
import com.example.ui.components.TvTopStatusBar
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.example.ui.screens.CategoriesTvScreen
import com.example.ui.screens.FavoritesTvScreen
import com.example.ui.screens.HomeTvScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.screens.SearchTvScreen
import com.example.ui.screens.SettingsTvScreen
import com.example.ui.screens.TvPlayerScreen
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.LayarTvTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val currentScreen = backStack.lastOrNull() ?: AppScreen.MainTab(RemoteDestination.HOME)
    val isPlayerScreen = currentScreen is AppScreen.Player

    LaunchedEffect(view, isPlayerScreen) {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isPlayerScreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val configuredBaseUrl by viewModel.baseUrl.collectAsStateWithLifecycle()
    val baseUrl by viewModel.activeSourceUrl.collectAsStateWithLifecycle()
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
    val adBlockEnabled by viewModel.adBlockEnabled.collectAsStateWithLifecycle()
    val isCloudflareVerifying by viewModel.isCloudflareVerifying.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.pauseScraperWebView()
                Lifecycle.Event.ON_RESUME -> viewModel.resumeScraperWebViewIfVerifying()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaObsidian)
    ) {
        // Persistent window-attached WebView host: invisible & paused when idle until Turnstile needs visibility
        if (isCloudflareVerifying) {
            BackHandler { viewModel.cancelCloudflareVerification() }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(if (isCloudflareVerifying) 20f else -1f)
                .then(
                    if (isCloudflareVerifying) {
                        Modifier.background(CinemaObsidian.copy(alpha = 0.86f))
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .padding(20.dp)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = if (isCloudflareVerifying) CinemaSurfaceElevated else androidx.compose.ui.graphics.Color.Transparent,
                border = if (isCloudflareVerifying) BorderStroke(1.dp, CinemaCardBorder) else null
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isCloudflareVerifying) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                CircularProgressIndicator(
                                    color = CinemaCrimson,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Memverifikasi Cloudflare otomatis…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                            com.example.ui.components.TvActionButton(
                                label = "Batal",
                                onClick = { viewModel.cancelCloudflareVerification() },
                                testTag = "cf_cancel_button"
                            )
                        }
                        Text(
                            text = "Menunggu verifikasi keamanan otomatis. Sentuh kotak verifikasi jika diminta.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        factory = { ctx ->
                            runCatching {
                                WebView(ctx).also {
                                    it.visibility = if (isCloudflareVerifying) {
                                        android.view.View.VISIBLE
                                    } else {
                                        android.view.View.INVISIBLE
                                    }
                                    it.isFocusable = isCloudflareVerifying
                                    it.isFocusableInTouchMode = isCloudflareVerifying
                                    viewModel.attachScraperWebView(it)
                                }
                            }.getOrElse { android.view.View(ctx) }
                        },
                        update = { view ->
                            view.visibility = if (isCloudflareVerifying) {
                                android.view.View.VISIBLE
                            } else {
                                android.view.View.INVISIBLE
                            }
                            view.isFocusable = isCloudflareVerifying
                            view.isFocusableInTouchMode = isCloudflareVerifying
                        }
                    )
                }
            }
        }

        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screenTransition",
            modifier = Modifier
                .fillMaxSize()
                .background(CinemaObsidian)
        ) { screen ->
            when (screen) {
                is AppScreen.MainTab -> {
                    if (screen.tab != RemoteDestination.HOME) {
                        BackHandler { viewModel.navigateBack() }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useBottomBar = maxWidth < 600.dp
                            if (useBottomBar) {
                                Column(modifier = Modifier.fillMaxSize()) {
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
                                            configuredBaseUrl = configuredBaseUrl,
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
                                            adBlockEnabled = adBlockEnabled
                                        )
                                    }
                                    TvBottomNavigationBar(
                                        selectedTab = screen.tab,
                                        onSelectTab = { viewModel.selectTab(it) }
                                    )
                                }
                            } else {
                                // Wide screens (Landscape Phones, Tablets, Foldables, Android TV)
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
                                                configuredBaseUrl = configuredBaseUrl,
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
                                                adBlockEnabled = adBlockEnabled
                                            )
                                        }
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
                        sourceUrl = baseUrl,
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
    configuredBaseUrl: String,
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
    adBlockEnabled: Boolean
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
                onRetry = { viewModel.loadHomeCatalog(configuredBaseUrl) },
                onOpenCategoriesTab = { viewModel.openCategoryTab() },
                onSelectChannel = { viewModel.openCategoryTab(it) }
            )
        }

        RemoteDestination.SEARCH -> {
            SearchTvScreen(
                query = searchQuery,
                sourceUrl = baseUrl,
                results = searchResults,
                isLoading = searchLoading,
                statusMessage = searchStatus,
                onQueryChange = { viewModel.updateSearchQuery(it) },
                onSearch = { viewModel.performSearch(it) },
                onMovieClick = { viewModel.openMovieDetail(it) }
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
                onMovieClick = { viewModel.openMovieDetail(it) }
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
                currentBaseUrl = configuredBaseUrl,
                adBlockEnabled = adBlockEnabled,
                onSaveBaseUrl = { viewModel.updateBaseUrl(it) },
                onToggleAdBlock = { viewModel.setAdBlockEnabled(it) },
                onClearHistory = { viewModel.clearHistory() }
            )
        }
    }
}
