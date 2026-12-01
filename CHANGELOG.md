# Changelog

Semua perubahan penting pada proyek **LayarTV** dicatat di dokumen ini mengikuti format [Keep a Changelog](https://keepachangelog.com/id-ID/1.1.0/) dan [Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-01

### Ditambahkan
- **Tampilan Android TV Penuh:** `TvNavigationRail`, `TvTopStatusBar`, navigasi remote D-pad, dan orientasi lanskap layar penuh (`sensorLandscape` + edge-to-edge system bar tersembunyi).
- **Pemutar Video Native Universal (Media3 1.11.1):** Mendukung format HLS, DASH, SmoothStreaming, RTSP, MP4, MKV, WebM, MPEG-TS, FLV, AVI, MOV, serta subtitle VTT/SRT/ASS/TTML.
- **Ekstraktor Server & Aliran LK21:** Deteksi daftar server pemutar bawaan web LK21, pembacaan `performance.getEntriesByType('resource')`, probing `Content-Type` header `Range`, penerusan header `Referer`/`Origin`/`Cookie`, dan auto-fallback antar server LK21.
- **Kesiapan GitHub & CI:** Menambahkan `.github/workflows/ci.yml`, `.github/PULL_REQUEST_TEMPLATE.md`, `README.md`, `CHANGELOG.md`, `docs/GITHUB_WORKFLOW.md`, serta pembaruan `.gitignore`.

### Diperbaiki
- **Kompatibilitas Emulator & GPU (`rendernode`):** Mengganti `PlayerView` ke `TextureView` (`view_tv_player.xml`), menghapus layer `alpha(0f)` pada WebView tersembunyi, melepas sniffer WebView segera setelah aliran native berjalan, serta memakai layer software + `onRenderProcessGone` pada headless scraper WebView.
- **Akurasi Server & Ekstraksi Stream:** Mencegah segmen `.ts` HLS tertukar sebagai aliran utama, menyaring aset gambar/CSS/JS dari daftar server, dan memperbaiki thread-safety pada pengecekan URL background.
- **Stabilitas Unit Test JVM:** Mengganti parsing JSON di `Lk21StreamExtractor` dengan `MiniJsonReader` agar berjalan konsisten baik di Android maupun unit test JVM offline.
