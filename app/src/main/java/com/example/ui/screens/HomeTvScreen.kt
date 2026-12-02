package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CatalogState
import com.example.model.GenreLink
import com.example.model.MovieCategoryRow
import com.example.model.MovieItem
import com.example.ui.components.MoviePosterCard
import com.example.ui.components.RemoteHintFooter
import com.example.ui.components.TvActionButton
import com.example.ui.components.isRemoteConfirmKey
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaEmerald
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun HomeTvScreen(
    catalogState: CatalogState,
    baseUrl: String,
    favorites: List<MovieItem>,
    history: List<MovieItem>,
    onMovieClick: (MovieItem) -> Unit,
    onToggleFavorite: (MovieItem) -> Unit,
    onRetry: () -> Unit,
    onOpenCategoriesTab: () -> Unit,
    onSelectChannel: (GenreLink) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(catalogState) {
        if (catalogState is CatalogState.Success ||
            catalogState is CatalogState.ChannelHub ||
            catalogState is CatalogState.Error
        ) {
            runCatching { primaryFocusRequester.requestFocus() }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompact = maxWidth < 600.dp
        val isShortHeight = maxHeight < 480.dp
        val horizontalPad = when {
            isCompact -> 16.dp
            maxWidth >= 900.dp -> 32.dp
            else -> 24.dp
        }
        val cardWidth = when {
            maxWidth >= 1000.dp -> 172
            maxWidth >= 600.dp -> 148
            else -> 124
        }
        val channelCardWidth = when {
            isCompact -> 186.dp
            maxWidth >= 900.dp -> 244.dp
            else -> 212.dp
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 16.dp else 22.dp)
        ) {
            when (catalogState) {
                is CatalogState.Loading -> {
                    item {
                        HeroLoadingBanner(
                            baseUrl = baseUrl,
                            horizontalPad = horizontalPad,
                            isCompact = isCompact
                        )
                    }
                }

                is CatalogState.ChannelHub -> {
                    item {
                        TvChannelHubHero(
                            targetUrl = catalogState.targetUrl,
                            horizontalPad = horizontalPad,
                            isCompact = isCompact,
                            isShortHeight = isShortHeight,
                            primaryFocusRequester = primaryFocusRequester,
                            onBrowseCategories = onOpenCategoriesTab,
                            onRefreshCatalog = onRetry
                        )
                    }

                    item {
                        TvChannelsCarousel(
                            title = "Saluran Film & Genre LK21",
                            channels = catalogState.genres,
                            horizontalPad = horizontalPad,
                            channelCardWidth = channelCardWidth,
                            onChannelClick = onSelectChannel
                        )
                    }
                }

                is CatalogState.Error -> {
                    item {
                        ErrorBannerCard(
                            message = catalogState.message,
                            horizontalPad = horizontalPad,
                            primaryFocusRequester = primaryFocusRequester,
                            onRetry = onRetry
                        )
                    }
                }

                is CatalogState.Success -> {
                    val featured = catalogState.featured
                    if (featured != null) {
                        val isFav = favorites.any { it.detailUrl == featured.detailUrl }
                        item {
                            HeroMovieBanner(
                                movie = featured,
                                sourceUrl = catalogState.sourceUrl,
                                isFavorite = isFav,
                                horizontalPad = horizontalPad,
                                isCompact = isCompact,
                                isShortHeight = isShortHeight,
                                primaryFocusRequester = primaryFocusRequester,
                                onWatchClick = { onMovieClick(featured) },
                                onFavoriteClick = { onToggleFavorite(featured) },
                                onRefresh = onRetry
                            )
                        }
                    }

                    if (history.isNotEmpty()) {
                        item {
                            MovieRowSection(
                                row = MovieCategoryRow(
                                    title = "Lanjutkan Menonton",
                                    movies = history
                                ),
                                horizontalPad = horizontalPad,
                                cardWidth = cardWidth,
                                onMovieClick = onMovieClick
                            )
                        }
                    }

                    itemsIndexed(
                        items = catalogState.rows,
                        key = { idx, row -> "${idx}_${row.title}" }
                    ) { _, row ->
                        MovieRowSection(
                            row = row,
                            horizontalPad = horizontalPad,
                            cardWidth = cardWidth,
                            onMovieClick = onMovieClick
                        )
                    }
                }
            }

            if (catalogState !is CatalogState.Success && history.isNotEmpty()) {
                item {
                    MovieRowSection(
                        row = MovieCategoryRow(title = "Riwayat Terakhir", movies = history),
                        horizontalPad = horizontalPad,
                        cardWidth = cardWidth,
                        onMovieClick = onMovieClick
                    )
                }
            }

            if (catalogState !is CatalogState.Success && favorites.isNotEmpty()) {
                item {
                    MovieRowSection(
                        row = MovieCategoryRow(title = "Favorit Tersimpan", movies = favorites),
                        horizontalPad = horizontalPad,
                        cardWidth = cardWidth,
                        onMovieClick = onMovieClick
                    )
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    RemoteHintFooter()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvChannelHubHero(
    targetUrl: String,
    horizontalPad: Dp,
    isCompact: Boolean,
    isShortHeight: Boolean,
    primaryFocusRequester: FocusRequester,
    onBrowseCategories: () -> Unit,
    onRefreshCatalog: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad)
            .heightIn(min = if (isShortHeight) 200.dp else if (isCompact) 220.dp else 270.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, CinemaCardBorder, RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(R.drawable.img_cinema_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            CinemaObsidian.copy(alpha = 0.96f),
                            CinemaObsidian.copy(alpha = 0.80f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isCompact) 18.dp else 28.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CinemaCrimson.copy(alpha = 0.9f)
            ) {
                Text(
                    text = "LAYARTV • BIOSKOP MULTI-LAYAR",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Nonton Film LK21 di Layar TV & Perangkat Anda",
                style = if (isCompact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pilih saluran kategori di bawah atau muat ulang katalog dari ${targetUrl.removePrefix("https://").trimEnd('/')}.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TvActionButton(
                    label = "Muat Ulang Katalog",
                    icon = Icons.Filled.Refresh,
                    isPrimary = true,
                    onClick = onRefreshCatalog,
                    modifier = Modifier.focusRequester(primaryFocusRequester),
                    testTag = "hub_refresh_button"
                )
                TvActionButton(
                    label = "Jelajahi Kategori",
                    icon = Icons.Filled.PlayArrow,
                    onClick = onBrowseCategories,
                    testTag = "hub_categories_button"
                )
            }
        }
    }
}

@Composable
private fun TvChannelsCarousel(
    title: String,
    channels: List<GenreLink>,
    horizontalPad: Dp,
    channelCardWidth: Dp,
    onChannelClick: (GenreLink) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = horizontalPad)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPad),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            itemsIndexed(
                items = channels,
                key = { idx, g -> "${idx}_${g.url}" }
            ) { idx, genre ->
                TvChannelWideCard(
                    genre = genre,
                    accentIndex = idx,
                    cardWidth = channelCardWidth,
                    onClick = { onChannelClick(genre) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvChannelWideCard(
    genre: GenreLink,
    accentIndex: Int,
    cardWidth: Dp,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.07f else 1f,
        animationSpec = spring(stiffness = 460f),
        label = "channelScale"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 3.dp else 1.dp,
        label = "channelBorder"
    )
    val accentColor by animateColorAsState(
        targetValue = when (accentIndex % 3) {
            0 -> CinemaCrimson
            1 -> CinemaGold
            else -> CinemaEmerald
        },
        label = "channelAccent"
    )
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .width(cardWidth)
            .aspectRatio(16f / 9f)
            .scale(scale)
            .bringIntoViewRequester(bringIntoViewRequester)
            .shadow(
                elevation = if (isFocused) 18.dp else 4.dp,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .background(CinemaSurfaceElevated)
            .border(
                width = borderWidth,
                color = if (isFocused) FocusRingWhite else CinemaCardBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) scope.launch { bringIntoViewRequester.bringIntoView() }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyUp && isRemoteConfirmKey(ev.key)) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = FocusRingWhite),
                onClick = onClick
            )
            .testTag("channel_card_${genre.name}")
    ) {
        Image(
            painter = painterResource(R.drawable.img_cinema_backdrop),
            contentDescription = genre.name,
            contentScale = ContentScale.Crop,
            alpha = 0.5f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.42f),
                            CinemaObsidian.copy(alpha = 0.9f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LiveTv,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "SALURAN TV",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
            Text(
                text = genre.name,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isFocused) FocusRingWhite else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroMovieBanner(
    movie: MovieItem,
    sourceUrl: String,
    isFavorite: Boolean,
    horizontalPad: Dp,
    isCompact: Boolean,
    isShortHeight: Boolean,
    primaryFocusRequester: FocusRequester,
    onWatchClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (isShortHeight) 210.dp else if (isCompact) 240.dp else 300.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.img_cinema_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )

        if (movie.posterUrl.isNotBlank()) {
            AsyncImage(
                model = movie.posterUrl,
                contentDescription = movie.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .padding(start = if (isCompact) 0.dp else 200.dp),
                alpha = if (isCompact) 0.34f else 0.48f
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            CinemaObsidian,
                            CinemaObsidian.copy(alpha = 0.88f),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            CinemaObsidian
                        ),
                        startY = 140f
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = if (isCompact) 14.dp else 20.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            if (movie.posterUrl.isNotBlank() && !isCompact) {
                val posterW = if (isShortHeight) 114.dp else 148.dp
                val posterH = if (isShortHeight) 170.dp else 222.dp
                AsyncImage(
                    model = movie.posterUrl,
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(posterW)
                        .height(posterH)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.width(20.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CinemaEmerald.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, CinemaEmerald.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "LIVE • ${sourceUrl.removePrefix("https://").trimEnd('/')}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CinemaEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (movie.quality.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CinemaCrimson
                        ) {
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
                }

                Text(
                    text = movie.title,
                    style = if (isCompact || isShortHeight) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvActionButton(
                        label = stringResource(R.string.action_watch_now),
                        icon = Icons.Filled.PlayArrow,
                        isPrimary = true,
                        onClick = onWatchClick,
                        modifier = Modifier.focusRequester(primaryFocusRequester),
                        testTag = "hero_watch_button"
                    )
                    TvActionButton(
                        label = if (isFavorite) "Tersimpan" else "Favorit",
                        icon = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        onClick = onFavoriteClick,
                        testTag = "hero_favorite_button"
                    )
                    TvActionButton(
                        label = "Segarkan",
                        icon = Icons.Filled.Refresh,
                        onClick = onRefresh,
                        testTag = "hero_refresh_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroLoadingBanner(
    baseUrl: String,
    horizontalPad: Dp,
    isCompact: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 10.dp)
            .heightIn(min = if (isCompact) 180.dp else 220.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(CinemaSurface)
    ) {
        Image(
            painter = painterResource(R.drawable.img_cinema_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.45f,
            modifier = Modifier.matchParentSize()
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isCompact) 18.dp else 28.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = CinemaCrimson,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.loading_catalog),
                        style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Menghubungkan ke $baseUrl & memverifikasi Cloudflare otomatis…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ErrorBannerCard(
    message: String,
    horizontalPad: Dp,
    primaryFocusRequester: FocusRequester,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 16.dp),
        shape = RoundedCornerShape(22.dp),
        color = CinemaSurfaceElevated,
        border = BorderStroke(1.dp, CinemaCardBorder)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Koneksi Terputus",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TvActionButton(
                    label = stringResource(R.string.action_retry),
                    icon = Icons.Filled.Refresh,
                    isPrimary = true,
                    onClick = onRetry,
                    modifier = Modifier.focusRequester(primaryFocusRequester),
                    testTag = "error_retry"
                )
            }
        }
    }
}

@Composable
private fun MovieRowSection(
    row: MovieCategoryRow,
    horizontalPad: Dp,
    cardWidth: Int,
    onMovieClick: (MovieItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = row.title,
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = horizontalPad)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPad),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            itemsIndexed(
                items = row.movies,
                key = { idx, movie -> "${row.title}_${idx}_${movie.detailUrl}" }
            ) { _, movie ->
                MoviePosterCard(
                    movie = movie,
                    cardWidthDp = cardWidth,
                    onClick = { onMovieClick(movie) }
                )
            }
        }
    }
}
