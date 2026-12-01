package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.MovieItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "layartv_prefs")

class UserPreferencesRepository(private val context: Context) {

    companion object {
        const val DEFAULT_BASE_URL = "https://tv13.lk21official.cc/"
        private val KEY_BASE_URL = stringPreferencesKey("base_url")
        private val KEY_FAVORITES = stringPreferencesKey("favorites_json")
        private val KEY_HISTORY = stringPreferencesKey("history_json")
        private val KEY_AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        private val KEY_CURSOR_SPEED = floatPreferencesKey("cursor_speed")
    }

    val baseUrlFlow: Flow<String> = context.dataStore.data.map { prefs ->
        normalizeUrl(prefs[KEY_BASE_URL] ?: DEFAULT_BASE_URL)
    }

    val favoritesFlow: Flow<List<MovieItem>> = context.dataStore.data.map { prefs ->
        decodeMovieList(prefs[KEY_FAVORITES])
    }

    val historyFlow: Flow<List<MovieItem>> = context.dataStore.data.map { prefs ->
        decodeMovieList(prefs[KEY_HISTORY])
    }

    val adBlockEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AD_BLOCK] ?: true
    }

    val cursorSpeedFlow: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[KEY_CURSOR_SPEED] ?: 18f
    }

    suspend fun setBaseUrl(url: String) {
        val cleaned = normalizeUrl(url)
        context.dataStore.edit { prefs ->
            prefs[KEY_BASE_URL] = cleaned
        }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AD_BLOCK] = enabled
        }
    }

    suspend fun setCursorSpeed(speed: Float) {
        context.dataStore.edit { prefs ->
            prefs[KEY_CURSOR_SPEED] = speed.coerceIn(8f, 40f)
        }
    }

    suspend fun toggleFavorite(movie: MovieItem) {
        context.dataStore.edit { prefs ->
            val current = decodeMovieList(prefs[KEY_FAVORITES]).toMutableList()
            val existingIdx = current.indexOfFirst { it.detailUrl == movie.detailUrl || it.id == movie.id }
            if (existingIdx >= 0) {
                current.removeAt(existingIdx)
            } else {
                current.add(0, movie)
            }
            prefs[KEY_FAVORITES] = encodeMovieList(current.take(80))
        }
    }

    suspend fun addToHistory(movie: MovieItem) {
        context.dataStore.edit { prefs ->
            val current = decodeMovieList(prefs[KEY_HISTORY]).toMutableList()
            current.removeAll { it.detailUrl == movie.detailUrl || it.id == movie.id }
            current.add(0, movie)
            prefs[KEY_HISTORY] = encodeMovieList(current.take(50))
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { prefs ->
            prefs[KEY_HISTORY] = "[]"
        }
    }

    suspend fun clearFavorites() {
        context.dataStore.edit { prefs ->
            prefs[KEY_FAVORITES] = "[]"
        }
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return DEFAULT_BASE_URL
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    private fun encodeMovieList(list: List<MovieItem>): String {
        val array = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("detailUrl", item.detailUrl)
                put("posterUrl", item.posterUrl)
                put("backdropUrl", item.backdropUrl)
                put("quality", item.quality)
                put("rating", item.rating)
                put("year", item.year)
                put("duration", item.duration)
                put("genre", item.genre)
                put("category", item.category)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeMovieList(raw: String?): List<MovieItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val title = obj.optString("title")
                    val detailUrl = obj.optString("detailUrl")
                    if (title.isNotBlank() && detailUrl.isNotBlank()) {
                        add(
                            MovieItem(
                                id = obj.optString("id", detailUrl),
                                title = title,
                                detailUrl = detailUrl,
                                posterUrl = obj.optString("posterUrl"),
                                backdropUrl = obj.optString("backdropUrl"),
                                quality = obj.optString("quality"),
                                rating = obj.optString("rating"),
                                year = obj.optString("year"),
                                duration = obj.optString("duration"),
                                genre = obj.optString("genre"),
                                category = obj.optString("category")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
