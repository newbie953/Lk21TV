# LayarTV — Android TV Streaming Client

LayarTV adalah aplikasi **Android TV** berbasis **Kotlin + Jetpack Compose (Material 3)** dengan dukungan penuh navigasi remote **D-pad**, pemutar video native universal berbasis **AndroidX Media3 (ExoPlayer)**, serta ekstraksi server streaming langsung dari katalog web LK21 (`tv13.lk21official.cc`).

## Fitur Utama

- **Tampilan Android TV Penuh (10-Foot UI):** Tata letak lanskap layar penuh dengan `TvNavigationRail`, `TvTopStatusBar`, kartu poster ramah fokus D-pad, serta dukungan keyboard/remote TV (`Panah`, `OK/Enter`, `Back`, tombol media).
- **Katalog, Pencarian & Kategori:** Jelajah film terbaru, populer, serial, genre, serta halaman detail film dengan sinopsis, rating, daftar episode, dan daftar server pemutar LK21.
- **Pemutar Video Native Universal (Media3 ExoPlayer 1.11.1):**
  - Mendukung `HLS (.m3u8)`, `DASH (.mpd)`, `SmoothStreaming (.ism/.isml)`, `RTSP`, `MP4`, `MKV`, `WebM`, `MPEG-TS`, `FLV`, `AVI`, `MOV`.
  - Mendukung subtitle eksternal (`VTT`, `SRT`, `ASS/SSA`, `TTML`).
  - Otomatis masuk mode layar penuh saat memutar film, dilengkapi HUD kontrol remote TV (Putar/Jeda, Seek `-10d/+10d/-30d/+30d`, Ganti Server LK21, Kecepatan Putar, Aspek Rasio, Toggle Subtitle).
  - Fallback otomatis ke server LK21 lainnya atau mode fullscreen terisolasi jika server memakai aliran terenkripsi (`blob:`/MSE).
- **Mode Web TV & Ad-Blocker:** Browser TV terintegrasi dengan kursor virtual yang dikendalikan D-pad serta pemblokir pop-up/iklan (`Lk21AdBlocker`).
- **Favorit & Riwayat Lokal:** Tersimpan persisten di perangkat menggunakan Jetpack DataStore (`UserPreferencesRepository`).

## Struktur Proyek

```text
.
├── .github/
│   ├── PULL_REQUEST_TEMPLATE.md
│   └── workflows/
│       └── ci.yml                 # GitHub Actions CI (JDK 21, Gradle 9.3.1)
├── app/
│   ├── build.gradle.kts           # Konfigurasi modul Android & dependencies Media3
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt
│       │   │   ├── data/
│       │   │   │   ├── Lk21AdBlocker.kt
│       │   │   │   ├── Lk21Scripts.kt
│       │   │   │   ├── Lk21StreamExtractor.kt
│       │   │   │   ├── Lk21WebScraperEngine.kt
│       │   │   │   └── UserPreferencesRepository.kt
│       │   │   ├── model/
│       │   │   │   └── MovieModels.kt
│       │   │   └── ui/
│       │   │       ├── MainViewModel.kt
│       │   │       ├── components/
│       │   │       ├── screens/
│       │   │       └── theme/
│       │   └── res/layout/view_tv_player.xml
│       └── test/java/com/example/
│           ├── ExampleRobolectricTest.kt
│           ├── ExampleUnitTest.kt
│           ├── Lk21AdBlockerTest.kt
│           └── Lk21StreamExtractorTest.kt
├── docs/
│   └── GITHUB_WORKFLOW.md         # Panduan alur GitHub & rilis
├── gradle/
│   ├── libs.versions.toml         # Version catalog dependensi
│   └── wrapper/gradle-wrapper.properties
├── .env.example
├── .gitignore
├── CHANGELOG.md
├── metadata.json
└── settings.gradle.kts
```

## Prasyarat Build & Development

- **JDK:** 21 (Temurin 21 direkomendasikan)
- **Gradle:** 9.3.1 (`gradle` terpasang di PATH atau generate wrapper dengan `gradle wrapper`)
- **Android SDK:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`

## Instalasi & Konfigurasi Lokal

1. **Siapkan environment file (opsional untuk Secrets Gradle Plugin):**
   ```bash
   cp .env.example .env
   ```
   > Jangan pernah meng-commit `.env`, keystore produksi (`*.jks`), atau API key ke GitHub. Di Google AI Studio, gunakan panel **Secrets**.

2. **Siapkan Debug Keystore (jika build APK debug secara lokal di luar AI Studio):**
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```

3. **Jalankan Unit Test:**
   ```bash
   gradle :app:testDebugUnitTest
   ```

4. **Build Debug APK:**
   ```bash
   gradle :app:assembleDebug
   ```
   Output APK akan tersedia di `app/build/outputs/apk/debug/`.

## Workflow Google AI Studio ↔ GitHub

Lihat panduan lengkap branching, format commit, rilis SemVer, dan sinkronisasi di [`docs/GITHUB_WORKFLOW.md`](docs/GITHUB_WORKFLOW.md).
