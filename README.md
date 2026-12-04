# SharpScan

Pemindai dokumen Android. Deteksi tepi, crop perspektif, dan koreksi sudut memakai **ML Kit Document Scanner**. Hasil diekspor ke **PDF** atau **JPG**.

## Fitur

- Scan dokumen dengan deteksi tepi otomatis, maksimal 50 halaman per sesi.
- Ekspor PDF (satu file) atau JPG (satu file per halaman).
- Simpan ke `Downloads` (PDF) dan `Pictures/SharpScan` (JPG).
- Riwayat scan: buka, ekspor ulang, ganti nama, hapus.
- Tanpa akun, tanpa iklan, tanpa tombol share.
- Proses sepenuhnya di perangkat setelah modul ML Kit terunduh sekali.

## Kebutuhan

- Android 6.0+ (API 23). Library ML Kit Document Scanner 16.0.0 mewajibkan API 23.
- Google Play Services aktif.
- RAM minimal 1.7 GB.
- Internet saat scan pertama untuk mengunduh modul scanner.

## Build

Butuh JDK 17 dan Android SDK 35.

```
gradlew.bat assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Pasang ke HP

Lewat ADB (tanpa mencabut kabel untuk refresh):

```
install.bat
```

Atau kirim APK ke HP dan install manual.

## Struktur

- `MainActivity.kt` — host Compose, peluncur scanner ML Kit.
- `ScanViewModel.kt` — simpan hasil scan, ekspor, riwayat.
- `data/HistoryStore.kt` — metadata riwayat (file JSON).
- `data/Storage.kt` — simpan PDF/JPG ke MediaStore.
- `ui/` — layar utama, layar hasil, tema.
