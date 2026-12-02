package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.DetailState
import com.example.model.MovieDetail
import com.example.model.MovieItem
import com.example.model.StreamServer
import com.example.ui.components.MoviePosterCard
import com.example.ui.components.TvActionButton
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MovieDetailScreen(
    movie: MovieItem,
    detailState: DetailState,
    sourceUrl: String = "",
    isFavorite: Boolean,
    onBack: () -> Unit,
    onPlay: (title: String, streamUrl: String, servers: List<StreamServer>, serverIdx: Int) -> Unit,
    onToggleFavorite: (MovieItem) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val playFocusRequester = remember { FocusRequester() }
    LaunchedEffect(detailState) {
        if (detailState is DetailState.Success || detailState is DetailState.Error) {
            runCatching { playFocusRequester.requestFocus() }
        }
    }

    val resolvedDetail = (detailState as? DetailState.Success)?.detail
    val displayMovie = resolvedDetail?.movie ?: movie

    @OptIn(ExperimentalLayoutApi::class)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaObsidian)
    ) {
        val isCompact = maxWidth < 600.dp
        val isShortHeight = maxHeight < 480.dp
        val isWide = maxWidth >= 700.dp
        val pad = if (isCompact) 16.dp else 32.dp

        // Fullscreen Backdrop
        Image(
            painter = painterResource(R.drawable.img_cinema_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.35f,
            modifier = Modifier.fillMaxSize()
        )
        if (displayMovie.posterUrl.isNotBlank()) {
            AsyncImage(
                model = displayMovie.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.25f,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            CinemaObsidian.copy(alpha = 0.65f),
                            CinemaObsidian.copy(alpha = 0.94f),
                            CinemaObsidian
                        )
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding(),
            contentPadding = PaddingValues(horizontal = pad, vertical = if (isCompact) 14.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 16.dp else 20.dp)
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvActionButton(
                        label = stringResource(R.string.action_back),
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onBack,
                        testTag = "detail_back_button"
                    )
                }
            }

            item {
                DetailHeaderSection(
                    movie = displayMovie,
                    detail = resolvedDetail,
                    isCompact = isCompact,
                    isShortHeight = isShortHeight,
                    isWide = isWide,
                    isFavorite = isFavorite,
                    isLoading = detailState is DetailState.Loading,
                    playFocusRequester = playFocusRequester,
                    onPlayMain = {
                        val servers = resolvedDetail?.servers.orEmpty().ifEmpty {
                            listOf(StreamServer("Server Utama", displayMovie.detailUrl, displayMovie.quality.ifBlank { "HD" }))
                        }
                        onPlay(displayMovie.title, servers.first().url, servers, 0)
                    },
                    onToggleFavorite = { onToggleFavorite(displayMovie) }
                )
            }

            if (detailState is DetailState.Loading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CinemaCrimson,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        val sourceHost = remember(sourceUrl, displayMovie.detailUrl) {
                            val candidate = sourceUrl.ifBlank { displayMovie.detailUrl }
                            runCatching { android.net.Uri.parse(candidate).host?.takeIf { it.isNotBlank() } }
                                .getOrNull()
                                ?: candidate.removePrefix("https://").removePrefix("http://").trimEnd('/').ifBlank { "situs sumber" }
                        }
                        Text(
                            text = "Mendeteksi server pemutar film dari $sourceHost…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            if (detailState is DetailState.Error) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CinemaSurfaceElevated,
                        border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = detailState.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TvActionButton(
                                    label = "Putar Langsung",
                                    icon = Icons.Filled.PlayArrow,
                                    isPrimary = true,
                                    onClick = {
                                        val fallback = listOf(
                                            StreamServer(
                                                "Server Utama",
                                                displayMovie.detailUrl,
                                                displayMovie.quality.ifBlank { "HD" }
                                            )
                                        )
                                        onPlay(displayMovie.title, displayMovie.detailUrl, fallback, 0)
                                    },
                                    testTag = "detail_error_play"
                                )
                                TvActionButton(
                                    label = "Muat Ulang Server",
                                    icon = Icons.Filled.Refresh,
                                    onClick = onRetry,
                                    testTag = "detail_error_retry"
                                )
                            }
                        }
                    }
                }
            }

            if (resolvedDetail != null && resolvedDetail.servers.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Server Pemutar Tersedia (${resolvedDetail.servers.size})",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(resolvedDetail.servers) { idx, server ->
                                TvActionButton(
                                    label = server.name,
                                    icon = Icons.Filled.PlayArrow,
                                    isPrimary = idx == 0,
                                    onClick = {
                                        onPlay(displayMovie.title, server.url, resolvedDetail.servers, idx)
                                    },
                                    testTag = "server_btn_$idx"
                                )
                            }
                        }
                    }
                }
            }

            if (resolvedDetail != null && resolvedDetail.episodes.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Daftar Episode",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(
                                items = resolvedDetail.episodes,
                                key = { idx, ep -> "${idx}_${ep.url}" }
                            ) { _, ep ->
                                TvActionButton(
                                    label = ep.title,
                                    onClick = {
                                        onOpenMovie(
                                            displayMovie.copy(
                                                id = ep.url,
                                                title = "${displayMovie.title} - ${ep.title}",
                                                detailUrl = ep.url
                                            )
                                        )
                                    },
                                    testTag = "episode_${ep.title.hashCode()}"
                                )
                            }
                        }
                    }
                }
            }

            if (resolvedDetail != null && resolvedDetail.relatedMovies.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Film Terkait",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            itemsIndexed(resolvedDetail.relatedMovies, key = { idx, rel -> "${idx}_${rel.detailUrl}" }) { _, rel ->
                                MoviePosterCard(
                                    movie = rel,
                                    cardWidthDp = if (isWide) 152 else 124,
                                    onClick = { onOpenMovie(rel) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeaderSection(
    movie: MovieItem,
    detail: MovieDetail?,
    isCompact: Boolean,
    isShortHeight: Boolean,
    isWide: Boolean,
    isFavorite: Boolean,
    isLoading: Boolean,
    playFocusRequester: FocusRequester,
    onPlayMain: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val posterWidth = when {
        isCompact -> 108.dp
        isShortHeight -> 144.dp
        else -> 204.dp
    }
    val posterHeight = when {
        isCompact -> 162.dp
        isShortHeight -> 216.dp
        else -> 304.dp
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 1120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 14.dp else 24.dp),
            verticalAlignment = Alignment.Top
        ) {
            AsyncImage(
                model = movie.posterUrl,
                contentDescription = movie.title,
                placeholder = painterResource(R.drawable.img_cinema_backdrop),
                error = painterResource(R.drawable.img_cinema_backdrop),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(posterWidth)
                    .height(posterHeight)
                    .clip(RoundedCornerShape(if (isCompact) 14.dp else 18.dp))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = movie.title,
                    style = if (isWide && !isShortHeight) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (movie.quality.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(6.dp), color = CinemaCrimson) {
                            Text(
                                text = movie.quality,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (movie.rating.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = movie.rating,
                                style = MaterialTheme.typography.labelLarge,
                                color = CinemaGold
                            )
                        }
                    }
                    if (movie.year.isNotBlank()) {
                        Text(
                            text = movie.year,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }
                    if (detail?.country?.isNotBlank() == true) {
                        Text(
                            text = detail.country,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }
                }

                if (detail != null && detail.genres.isNotEmpty()) {
                    Text(
                        text = detail.genres.joinToString(" • "),
                        style = MaterialTheme.typography.labelLarge,
                        color = CinemaGold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isCompact) {
                    DetailExtraMetaAndActions(
                        detail = detail,
                        isFavorite = isFavorite,
                        isLoading = isLoading,
                        playFocusRequester = playFocusRequester,
                        onPlayMain = onPlayMain,
                        onToggleFavorite = onToggleFavorite
                    )
                }
            }
        }

        if (isCompact) {
            DetailExtraMetaAndActions(
                detail = detail,
                isFavorite = isFavorite,
                isLoading = isLoading,
                playFocusRequester = playFocusRequester,
                onPlayMain = onPlayMain,
                onToggleFavorite = onToggleFavorite
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailExtraMetaAndActions(
    detail: MovieDetail?,
    isFavorite: Boolean,
    isLoading: Boolean,
    playFocusRequester: FocusRequester,
    onPlayMain: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (detail?.synopsis?.isNotBlank() == true) {
            Text(
                text = detail.synopsis,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (detail?.director?.isNotBlank() == true) {
            Text(
                text = "Sutradara: ${detail.director}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        if (detail?.actors?.isNotBlank() == true) {
            Text(
                text = "Pemeran: ${detail.actors}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TvActionButton(
                label = "Putar Film",
                icon = Icons.Filled.PlayArrow,
                isPrimary = true,
                onClick = onPlayMain,
                modifier = Modifier.focusRequester(playFocusRequester),
                testTag = "detail_play_button"
            )
            TvActionButton(
                label = if (isFavorite) "Tersimpan" else "Favorit",
                icon = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                onClick = onToggleFavorite,
                testTag = "detail_favorite_button"
            )
        }
    }
}
