package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Language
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
    onOpenPortal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp
        val pad = if (isWide) 28.dp else 16.dp
        val columns = if (isWide) GridCells.Adaptive(152.dp) else GridCells.Fixed(2)

        Column(
            modifier = Modifier
                .fillMaxSize()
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
                                cardWidthDp = if (isWide) 152 else 148,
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
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TvActionButton(
                                    label = "Tampilkan Halaman Kategori",
                                    icon = Icons.Filled.Language,
                                    isPrimary = true,
                                    onClick = { onOpenPortal(selectedGenre.url) },
                                    testTag = "category_open_portal"
                                )
                                TvActionButton(
                                    label = "Coba Lagi",
                                    icon = Icons.Filled.Refresh,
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
