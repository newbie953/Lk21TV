package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.GenreLink
import com.example.model.MovieItem
import com.example.ui.components.MoviePosterCard
import com.example.ui.components.TvActionButton
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CategoriesTvScreen(
    genres: List<GenreLink>,
    selectedGenre: GenreLink?,
    movies: List<MovieItem>,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectGenre: (GenreLink) -> Unit,
    onMovieClick: (MovieItem) -> Unit,
    modifier: Modifier = Modifier
) {
    @OptIn(ExperimentalLayoutApi::class)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompact = maxWidth < 600.dp
        val isWide = maxWidth >= 900.dp
        val pad = if (isCompact) 16.dp else 28.dp
        val columns = GridCells.Adaptive(
            minSize = when {
                isCompact -> 114.dp
                isWide -> 164.dp
                else -> 140.dp
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(start = pad, end = pad, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(genres, key = { idx, g -> "${idx}_${g.url}" }) { _, genre ->
                    val isSelected = selectedGenre?.url == genre.url
                    TvActionButton(
                        label = genre.name,
                        isPrimary = isSelected,
                        onClick = { onSelectGenre(genre) },
                        testTag = "genre_${genre.name}"
                    )
                }
            }

            when {
                isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = CinemaCrimson)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Memuat kategori ${selectedGenre?.name.orEmpty()}…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                    }
                }

                movies.isNotEmpty() -> {
                    LazyVerticalGrid(
                        columns = columns,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        itemsIndexed(movies, key = { idx, m -> "${idx}_${m.detailUrl}" }) { _, movie ->
                            MoviePosterCard(
                                movie = movie,
                                cardWidthDp = null,
                                onClick = { onMovieClick(movie) }
                            )
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = errorMessage ?: "Pilih salah satu kategori di atas dengan remote TV.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                        if (selectedGenre != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TvActionButton(
                                    label = "Muat Ulang Kategori",
                                    icon = Icons.Filled.Refresh,
                                    isPrimary = true,
                                    onClick = { onSelectGenre(selectedGenre) },
                                    testTag = "category_retry"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
