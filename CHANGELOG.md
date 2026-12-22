# Catatan Rilis (Changelog)

Semua perubahan penting pada proyek pribadi **PindaiKilat** dicatat di dokumen ini.

## [v2.0] — Perbaikan Instalasi APK & Rilis Otomatis (`versionCode = 2`)

### Diperbaiki
- Menambahkan penandatanganan APK lengkap **skema v1 + v2 + v3** (`SHA256withRSA`) dengan tanggal berlaku sertifikat aman (`2024/01/01`) agar valid dipasang di semua perangkat Android.
- Menambahkan penyelarasan **16KB page-aligned** (`zipalign -P 16 -f 4`) dan verifikasi `apksigner` otomatis sebelum APK diunggah ke GitHub Releases.
- Memperbaiki workflow GitHub Actions agar otomatis mempublikasikan/memperbarui **GitHub Release** di halaman awal repositori pada setiap *push* ke `main`/`master` beserta ukuran berkas dan checksum SHA-256.

---

## [v1.0.0] — Rilis Perdana (`versionCode = 1`)

### Ditambahkan
- Pemindai barcode dan QR Code **100% offline** untuk 15 format menggunakan ZXing Core dan CameraX.
- Kontrol pemindai: senter (flash), balik kamera, zoom 1x/2x + cubit (*pinch-to-zoom*), dan mode pindai beruntun (*batch mode*).
- Pemindaian gambar dari galeri melalui Android Photo Picker (tanpa izin penyimpanan luas).
- Input barcode manual sekaligus pratinjau grafik barcode offline.
- Riwayat pemindaian lokal berbasis Room (SQLite) dengan pengelompokan tanggal, pencarian, filter kategori, urutan, favorit, catatan pribadi, mode pilih banyak item, dan tombol Urungkan (*Undo*).
- Ekspor laporan PDF A4 bawaan Android (`PdfDocument`) dengan ringkasan statistik, pilihan cakupan data, simpan melalui SAF, dan bagikan melalui `FileProvider`.
- Dukungan penuh tema mengikuti sistem (dengan pilihan Terang, Gelap, dan Warna Dinamis Android 12+).
- Antarmuka Bahasa Indonesia yang bersih dan adaptif (ponsel & tablet) dengan ikon aplikasi adaptif khusus.
- Optimasi dependensi ringan (menonaktifkan Firebase, Retrofit, OkHttp, Moshi, dan paket ikon besar).
- Dokumentasi `README.md`, `CHANGELOG.md`, dan workflow GitHub Actions untuk rilis otomatis berbasis tag versi.
