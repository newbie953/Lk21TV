package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.UserPreferencesRepository
import com.example.ui.components.TvActionButton
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaEmerald
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsTvScreen(
    currentBaseUrl: String,
    adBlockEnabled: Boolean,
    onSaveBaseUrl: (String) -> Unit,
    onToggleAdBlock: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var urlInput by remember(currentBaseUrl) { mutableStateOf(currentBaseUrl) }
    var savedFeedback by remember { mutableStateOf(false) }

    @OptIn(ExperimentalLayoutApi::class)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompact = maxWidth < 560.dp
        val pad = if (isCompact) 16.dp else 28.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding(),
            contentPadding = PaddingValues(start = pad, end = pad, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // Mirror URL Config
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 960.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = CinemaSurfaceElevated,
                    border = BorderStroke(1.dp, CinemaCardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = CinemaGold
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Alamat Situs Sumber (Mirror LK21)",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "Secara bawaan terhubung ke https://tv13.lk21official.cc/. Anda dapat mengganti jika alamat mirror berubah.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = {
                                urlInput = it
                                savedFeedback = false
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FocusRingWhite,
                                unfocusedBorderColor = CinemaCardBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_url_input")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TvActionButton(
                                label = if (savedFeedback) "Tersimpan" else "Simpan & Muat",
                                icon = Icons.Filled.Check,
                                isPrimary = true,
                                onClick = {
                                    onSaveBaseUrl(urlInput)
                                    savedFeedback = true
                                },
                                testTag = "settings_save_url"
                            )
                            TvActionButton(
                                label = "Reset Default",
                                icon = Icons.Filled.Restore,
                                onClick = {
                                    urlInput = UserPreferencesRepository.DEFAULT_BASE_URL
                                    onSaveBaseUrl(UserPreferencesRepository.DEFAULT_BASE_URL)
                                    savedFeedback = true
                                },
                                testTag = "settings_reset_url"
                            )
                        }
                    }
                }
            }

            // AdBlocker & History
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 960.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = CinemaSurfaceElevated,
                    border = BorderStroke(1.dp, CinemaCardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = CinemaEmerald
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Proteksi Iklan & Verifikasi Otomatis",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "Verifikasi Cloudflare berjalan otomatis di latar belakang tanpa membuka halaman web.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TvActionButton(
                                label = if (adBlockEnabled) "Blokir Pop-up Iklan: AKTIF" else "Blokir Pop-up Iklan: NONAKTIF",
                                isPrimary = adBlockEnabled,
                                onClick = { onToggleAdBlock(!adBlockEnabled) },
                                testTag = "settings_toggle_adblock"
                            )
                            TvActionButton(
                                label = "Hapus Riwayat",
                                icon = Icons.Filled.DeleteSweep,
                                onClick = onClearHistory,
                                testTag = "settings_clear_history"
                            )
                        }
                    }
                }
            }

            // TV Remote Control Guide
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 960.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = CinemaSurfaceElevated,
                    border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Gamepad,
                                contentDescription = null,
                                tint = CinemaGold
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Panduan Tombol Remote TV (D-Pad)",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                        }
                        RemoteGuideRow("Tombol Panah (▲ ▼ ◀ ▶)", "Pindah fokus film, kategori, atau menu navigasi.", isCompact)
                        RemoteGuideRow("Tombol OK / Tengah / Enter", "Pilih film, langsung putar video, atau ganti server.", isCompact)
                        RemoteGuideRow("Tombol Kembali (Back)", "Mundur ke halaman sebelumnya atau keluar dari pemutar.", isCompact)
                        RemoteGuideRow("Play / Pause / Rewind / FF", "Kontrol pemutaran video secara langsung saat menonton.", isCompact)
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteGuideRow(keyName: String, description: String, isCompact: Boolean) {
    if (isCompact) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = keyName,
                style = MaterialTheme.typography.labelLarge,
                color = CinemaGold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = keyName,
                style = MaterialTheme.typography.labelLarge,
                color = CinemaGold,
                modifier = Modifier.width(200.dp)
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
