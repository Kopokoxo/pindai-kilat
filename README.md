# PindaiKilat

![Versi](https://img.shields.io/badge/versi-v2.0-006A6A?style=flat-square)
![Platform](https://img.shields.io/badge/platform-Android-2E9E6B?style=flat-square)
![Offline](https://img.shields.io/badge/mode-100%25%20Offline-0C5254?style=flat-square)
![Penggunaan](https://img.shields.io/badge/penggunaan-Pribadi-4A6363?style=flat-square)

**PindaiKilat** adalah aplikasi Android pemindai barcode dan QR Code yang bersih, cepat, ringan, dan **100% offline**, lengkap dengan penyimpanan riwayat lokal serta ekspor laporan ke format PDF.

> **Catatan Penggunaan Pribadi**
> Aplikasi dan repositori ini dibangun **khusus untuk kebutuhan pemakaian pribadi** pemilik repositori. Tidak terhubung ke server eksternal, tanpa akun/login, tanpa iklan, dan tanpa pelacakan data.

---

## Keterangan Versi Rilis

| Atribut | Nilai |
| --- | --- |
| **Versi Aplikasi** | `v2.0` (`versionName = "2.0"`) |
| **Kode Versi** | `2` (`versionCode = 2`) |
| **Status Rilis** | Rilis Terbaru — Perbaikan Tanda Tangan APK (v1+v2+v3) & Rilis Otomatis |
| **ID Aplikasi** | `com.aistudio.pindaikilat.bxqrmk` |
| **Minimum Android** | Android 7.0 (`minSdk = 24`) |
| **Target Android** | API 37 (`targetSdk = 37`) |
| **Bahasa Antarmuka** | Bahasa Indonesia |

Riwayat perubahan lengkap dapat dilihat di [CHANGELOG.md](./CHANGELOG.md).

---

## Fitur Utama

### 1. Pemindai Barcode Semua Format (100% Offline)
- Mendukung **15 format barcode & QR Code** menggunakan mesin dekode offline **ZXing Core** (`com.google.zxing:core`).
- Pratinjau kamera langsung berbasis **CameraX** dengan bingkai bidik (*viewfinder*) animasi.
- Kontrol cepat di layar pemindai:
  - **Senter (Flash)** untuk memindai di tempat gelap.
  - **Balik Kamera** (belakang / depan).
  - **Zoom 1x / 2x** dan cubit (*pinch-to-zoom*).
  - **Mode Beruntun (*Batch Mode*)** untuk memindai banyak kode berturut-turut tanpa membuka lembar detail setiap kali.
- **Pindai dari Galeri** menggunakan Android Photo Picker tanpa izin akses penyimpanan luas.
- **Input Manual** untuk mencatat, membuat pratinjau grafik barcode, atau mengekspor kode secara manual tanpa kamera.
- Deteksi cerdas untuk tautan web (URL), jaringan Wi-Fi, email, telepon, SMS, lokasi peta (`geo:`), kontak (`vCard`/`MECARD`), kode produk, dan teks biasa.

### 2. Riwayat Pemindaian Lokal
- Tersimpan otomatis di perangkat menggunakan database **Room (SQLite)**.
- **Pengelompokan tanggal** (`Hari Ini`, `Kemarin`, dan tanggal lengkap).
- **Pencarian instan** berdasarkan isi kode, judul, catatan, atau format.
- **Filter kategori**: `Semua`, `QR Code`, `Produk`, `1D Lain`, `2D Lain`, dan `Favorit`.
- **Urutkan** berdasarkan `Terbaru`, `Terlama`, atau `A–Z`.
- **Mode pilih banyak item** (*multi-select*) untuk menghapus atau mengekspor item terpilih ke PDF.
- Fitur **Favorit**, **Catatan Pribadi**, **Salin**, **Bagikan**, **Pratinjau Grafik Barcode Offline**, dan **Urungkan (Undo)** saat menghapus.

### 3. Ekspor Laporan ke PDF Native
- Menggunakan API bawaan Android **`PdfDocument`** (tanpa pustaka PDF pihak ketiga yang memberatkan ukuran aplikasi).
- Menghasilkan dokumen **A4 rapi** dengan:
  - Header laporan & waktu ekspor.
  - Kartu ringkasan statistik (Total Pindai, Format Unik, Favorit, Format Terbanyak).
  - Tabel bernomor dengan baris berselang-seling & paginasi otomatis.
- Pilihan cakupan ekspor: **Semua**, **Hasil Filter**, **Favorit**, **Item Terpilih**, atau **1 item detail**.
- Dukungan **Simpan PDF** (Storage Access Framework) dan **Bagikan PDF** (`FileProvider`).

### 4. Tampilan Bersih & Tema Mengikuti Sistem
- Dibangun dengan **Jetpack Compose** & **Material Design 3** dengan tata letak responsif (*NavigationBar* di ponsel, *NavigationRail* di layar lebar/tablet).
- **Tema mengikuti sistem** secara bawaan (*default*), dengan opsi manual **Terang**, **Gelap**, serta **Warna Dinamis (Material You)** untuk Android 12+.
- Umpan balik getar dan bunyi bip ringan yang dapat diatur di menu **Pengaturan**.
- Menampilkan ukuran aktual database lokal secara langsung di perangkat.

---

## 15 Format Barcode Didukung

| Kategori | Format |
| --- | --- |
| **2D** | QR Code, Data Matrix, Aztec, PDF417 |
| **Produk (1D)** | EAN-13, EAN-8, UPC-A, UPC-E |
| **Industri / Lainnya (1D)** | Code 128, Code 39, Code 93, ITF, Codabar, RSS-14, RSS Expanded |

---

## Arsitektur & Teknologi

- **Bahasa**: Kotlin
- **Antarmuka**: Jetpack Compose + Material Design 3
- **Kamera**: AndroidX CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`)
- **Mesin Barcode**: ZXing Core `3.5.3` (murni Java, tanpa native `.so`, 100% offline)
- **Database Lokal**: AndroidX Room (`2.7.0`) dengan KSP
- **Ekspor PDF**: Android `android.graphics.pdf.PdfDocument` + `FileProvider`
- **Tipografi**: *Plus Jakarta Sans* & *JetBrains Mono* (dibundel lokal)
- **Optimasi Ukuran**: Dependensi berat yang tidak digunakan (Firebase, Retrofit, OkHttp, Moshi, paket ikon extended) telah dinonaktifkan.

---

## Izin & Privasi

Aplikasi hanya menggunakan izin minimal yang diperlukan:
- `CAMERA` — untuk memindai barcode secara langsung.
- `VIBRATE` — untuk umpan balik haptik singkat saat barcode terdeteksi.

Aplikasi **tidak meminta izin `INTERNET`** dan **tidak meminta izin penyimpanan luas**, karena seluruh proses pemindaian, penyimpanan riwayat, pembuatan grafik barcode, dan ekspor PDF berjalan sepenuhnya di dalam perangkat.

---

## Struktur Proyek Singkat

```text
app/src/main/java/com/example/
├── MainActivity.kt               # Entry point, navigasi adaptif, integrasi SAF & Share PDF
├── data/
│   ├── AppDatabase.kt            # Singleton database Room (pindai_kilat.db)
│   ├── AppPreferences.kt         # Preferensi tema & perilaku pemindai
│   ├── ScanDao.kt                # Query reaktif Flow & operasi CRUD
│   ├── ScanRecord.kt             # Entitas data riwayat pemindaian
│   └── ScanRepository.kt         # Abstraksi data & hitung ukuran database
├── scanner/
│   └── BarcodeDecoder.kt         # Dekoder offline ZXing untuk CameraX & galeri
├── ui/
│   ├── MainViewModel.kt          # Manajemen state MVVM
│   ├── components/               # Komponen bersama, lembar detail, dialog manual & PDF
│   ├── screens/                  # Layar Pindai, Riwayat, dan Pengaturan
│   └── theme/                    # Palet warna, tipografi, dan tema sistem M3
└── util/
    ├── BarcodeHelper.kt          # Daftar 15 format, parser cerdas, generator barcode
    ├── FeedbackHelper.kt         # Getar & suara bip offline
    └── PdfExporter.kt            # Pembuat dokumen PDF A4 native
```

---

## Build & Rilis Otomatis (GitHub)

- Saat repositori di-*push* ke GitHub, halaman ini (`README.md`) akan **otomatis tampil di halaman awal repositori**.
- Workflow GitHub Actions di `.github/workflows/android-release.yml` akan otomatis:
  - Membaca `versionName` & `versionCode` dari `app/build.gradle.kts`.
  - Membangun APK (`PindaiKilat-v2.0.apk`) dan mengunggahnya ke artefak Actions.
  - Mempublikasikan/memperbarui **GitHub Release** di sidebar kanan halaman awal repositori pada setiap *push* ke branch utama (`main`/`master`), *tag* `v*`, atau tombol *Run workflow* manual.

Build manual di komputer lokal:

```bash
./gradlew :app:assembleDebug
```
