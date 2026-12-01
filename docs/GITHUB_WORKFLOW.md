# Panduan Sinkronisasi Google AI Studio → GitHub

Dokumen ini menjelaskan alur kerja standar untuk menyinkronkan pengembangan **LayarTV** antara Google AI Studio dan repository GitHub.

## 1. Alur Kerja Utama

1. **Prototyping & Pengembangan (Google AI Studio):** Bangun fitur, perbaiki bug, dan verifikasi kompilasi APK (`compile_applet`).
2. **Push ke GitHub:** Gunakan menu integrasi **Push to GitHub** di Google AI Studio atau export ZIP dan push ke repository GitHub Anda.
3. **Validasi Otomatis (GitHub Actions):** Setiap push/PR ke `main` atau `master` menjalankan `.github/workflows/ci.yml` untuk verifikasi unit test dan build debug APK.
4. **Pengembangan Lanjutan via Branch:** Buat branch fitur terpisah (`feat/...` atau `fix/...`) untuk perubahan eksternal dan review melalui Pull Request sebelum merge ke `main`.

## 2. Format Commit

Gunakan Conventional Commits agar riwayat perubahan mudah dilacak:

- `feat: ...` — Penambahan fitur baru
- `fix: ...` — Perbaikan bug atau masalah kompatibilitas
- `refactor: ...` — Perubahan struktur kode tanpa mengubah perilaku
- `docs: ...` — Pembaruan dokumentasi
- `style: ...` — Perbaikan tampilan UI atau formatting
- `test: ...` — Penambahan atau pembaruan unit test
- `build: ...` — Pembaruan Gradle, dependencies, atau CI workflow
- `security: ...` — Peningkatan keamanan dan sanitasi

## 3. Instruksi Push Manual (Jika Menggunakan Git Lokal dari Export ZIP)

```bash
git init
git add .
git status   # Pastikan .env, *.jks, debug.keystore tidak ikut ter-stage
git commit -m "build: initialize LayarTV repository with CI and docs"
git branch -M main
git remote add origin https://github.com/<username>/<repo-name>.git
git push -u origin main
```

## 4. Aturan Keamanan Repository

- Pastikan `.env`, `local.properties`, `debug.keystore`, `*.jks`, dan `google-services.json` tetap berada di `.gitignore`.
- Gunakan **GitHub Actions Secrets** jika kelak menambahkan signing key rilis (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) atau API key eksternal.
