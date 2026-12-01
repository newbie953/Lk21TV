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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.MovieItem
import com.example.ui.components.MoviePosterCard
import com.example.ui.components.TvActionButton
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun FavoritesTvScreen(
    favorites: List<MovieItem>,
    history: List<MovieItem>,
    onMovieClick: (MovieItem) -> Unit,
    onClearHistory: () -> Unit,
    onClearFavorites: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val activeList = if (selectedTab == 0) favorites else history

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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvActionButton(
                    label = "Favorit Saya (${favorites.size})",
                    icon = Icons.Filled.Bookmark,
                    isPrimary = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    testTag = "tab_favorites"
                )
                TvActionButton(
                    label = "Riwayat (${history.size})",
                    icon = Icons.Filled.History,
                    isPrimary = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    testTag = "tab_history"
                )
                Spacer(modifier = Modifier.weight(1f))
                if (activeList.isNotEmpty()) {
                    TvActionButton(
                        label = "Bersihkan",
                        icon = Icons.Filled.DeleteSweep,
                        onClick = {
                            if (selectedTab == 0) onClearFavorites() else onClearHistory()
                        },
                        testTag = "clear_collection_button"
                    )
                }
            }

            if (activeList.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selectedTab == 0) Icons.Filled.Bookmark else Icons.Filled.History,
                        contentDescription = null,
                        tint = CinemaGold.copy(alpha = 0.7f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (selectedTab == 0) {
                            "Belum ada film favorit. Tekan 'Favorit' pada film pilihan Anda."
                        } else {
                            "Riwayat tontonan masih kosong. Mulai tonton film dari Beranda."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = columns,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    itemsIndexed(activeList, key = { idx, m -> "${selectedTab}_${idx}_${m.detailUrl}" }) { _, movie ->
                        MoviePosterCard(
                            movie = movie,
                            cardWidthDp = if (isWide) 152 else 148,
                            onClick = { onMovieClick(movie) }
                        )
                    }
                }
            }
        }
    }
}
