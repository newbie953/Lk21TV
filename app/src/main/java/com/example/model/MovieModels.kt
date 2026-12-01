package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class MovieItem(
    val id: String,
    val title: String,
    val detailUrl: String,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val quality: String = "",
    val rating: String = "",
    val year: String = "",
    val duration: String = "",
    val genre: String = "",
    val category: String = ""
)

@Immutable
data class MovieCategoryRow(
    val title: String,
    val categoryUrl: String = "",
    val movies: List<MovieItem>
)

@Immutable
data class GenreLink(
    val name: String,
    val url: String
)

@Immutable
data class StreamServer(
    val name: String,
    val url: String,
    val quality: String = "HD"
)

@Immutable
data class EpisodeItem(
    val title: String,
    val url: String
)

@Immutable
data class MovieDetail(
    val movie: MovieItem,
    val synopsis: String = "",
    val director: String = "",
    val actors: String = "",
    val country: String = "",
    val genres: List<String> = emptyList(),
    val servers: List<StreamServer> = emptyList(),
    val episodes: List<EpisodeItem> = emptyList(),
    val relatedMovies: List<MovieItem> = emptyList()
)

enum class RemoteDestination(val label: String) {
    HOME("Beranda"),
    SEARCH("Cari Film"),
    CATEGORIES("Kategori"),
    FAVORITES("Favorit"),
    PORTAL("Browser TV"),
    SETTINGS("Pengaturan")
}

sealed interface CatalogState {
    data object Loading : CatalogState
    data class ChannelHub(val targetUrl: String, val genres: List<GenreLink>) : CatalogState
    data class Success(
        val featured: MovieItem?,
        val rows: List<MovieCategoryRow>,
        val genres: List<GenreLink>,
        val sourceUrl: String
    ) : CatalogState
    data class Error(val message: String, val targetUrl: String) : CatalogState
}

sealed interface DetailState {
    data object Idle : DetailState
    data class Loading(val movie: MovieItem) : DetailState
    data class Success(val detail: MovieDetail) : DetailState
    data class Error(val movie: MovieItem, val message: String) : DetailState
}

sealed interface AppScreen {
    data class MainTab(val tab: RemoteDestination) : AppScreen
    data class Detail(val movie: MovieItem) : AppScreen
    data class Player(
        val title: String,
        val streamUrl: String,
        val servers: List<StreamServer>,
        val selectedServerIndex: Int = 0,
        val detailPageUrl: String
    ) : AppScreen
}
