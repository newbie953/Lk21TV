package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MovieItem
import com.example.ui.components.MoviePosterCard
import com.example.ui.components.TvActionButton
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SearchTvScreen(
    query: String,
    sourceUrl: String = "",
    results: List<MovieItem>,
    isLoading: Boolean,
    statusMessage: String?,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onMovieClick: (MovieItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickTags = listOf("Action", "Horror", "Comedy", "Korea", "Indonesia", "Anime", "Marvel", "2025")
    val sourceHost = androidx.compose.runtime.remember(sourceUrl) {
        runCatching { android.net.Uri.parse(sourceUrl).host?.takeIf { it.isNotBlank() } }
            .getOrNull()
            ?: sourceUrl.removePrefix("https://").removePrefix("http://").trimEnd('/').ifBlank { "situs sumber" }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_hint),
                            color = TextSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FocusRingWhite,
                        unfocusedBorderColor = CinemaCardBorder,
                        focusedContainerColor = CinemaSurfaceElevated,
                        unfocusedContainerColor = CinemaSurfaceElevated,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_input")
                )

                TvActionButton(
                    label = "Cari",
                    icon = Icons.Filled.Search,
                    isPrimary = true,
                    onClick = { onSearch(query) },
                    testTag = "search_submit_button"
                )
            }

            // Quick remote-friendly search chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(quickTags) { tag ->
                    TvActionButton(
                        label = tag,
                        onClick = {
                            onQueryChange(tag)
                            onSearch(tag)
                        },
                        testTag = "quick_tag_$tag"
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
                            text = "Mencari \"$query\" di $sourceHost…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                    }
                }

                results.isNotEmpty() -> {
                    LazyVerticalGrid(
                        columns = columns,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        itemsIndexed(results, key = { idx, item -> "${idx}_${item.detailUrl}" }) { _, movie ->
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
                            text = statusMessage ?: "Pilih kata kunci cepat di atas atau ketik judul film.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                        if (query.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            TvActionButton(
                                label = "Cari Lagi",
                                icon = Icons.Filled.Search,
                                isPrimary = true,
                                onClick = { onSearch(query) },
                                testTag = "search_retry_button"
                            )
                        }
                    }
                }
            }
        }
    }
}
