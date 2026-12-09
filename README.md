# GiziPedia

Aplikasi Android (Kotlin, Jetpack Compose) untuk mengecek **indikasi** bahan kritis halal, alergen, dan gizi makanan: scan barcode, scan label komposisi, dan panduan *Tanya Penjual* untuk makanan tanpa label.

> GiziPedia tidak menetapkan status halal dan bukan saran medis. Hasilnya indikasi dari teks yang terbaca.

## Fitur

| Fitur | Cara kerja | Butuh internet |
|---|---|---|
| Scan barcode | Google code scanner → data produk GiziPedia, lalu Open Food Facts | Ya (hasil disimpan 30 hari) |
| Scan label komposisi | Foto label → OCR ML Kit di HP → teks dicek pengguna → dianalisis | Tidak |
| Cek halal dan alergen | Daftar bahan kritis + 14 kelompok alergen, termasuk kode E dan salah ketik OCR | Tidak |
| Profil alergi | Disimpan hanya di HP, menandai alergen di setiap hasil | Tidak |
| Tanya Penjual | Pertanyaan siap pakai untuk 10 jenis makanan tanpa label | Tidak |
| Ensiklopedia | Penjelasan bahan kritis dan kode E | Tidak |
| Akun, kontribusi, moderasi | Pengguna menambah produk, admin menyetujui | Ya (Firebase) |
| Foto Makanan, estimasi gizi | Gemini dan data TKPI, sedang dikerjakan ([ML_HANDOFF.md](ML_HANDOFF.md)) | Ya |

## Teknologi

Kotlin, Jetpack Compose (Material 3), MVVM dengan DI manual, Navigation Compose, DataStore, ML Kit (barcode, OCR), Firebase Auth + Firestore + App Check, Open Food Facts API. minSdk 26, targetSdk 37.

## Tim

Janu Farras, Mochammad Hanif, Pradipta Pramatya P., M. Hafizh Hakim — Informatika UII.

Spesifikasi lengkap (PRD, SRS, FSD, alur, desain teknis, rencana uji) ada di dokumen tim **"GiziPedia — Dokumen Spesifikasi Proyek"**.

## Menjalankan

1. Buka folder ini di Android Studio, tunggu Gradle sync.
2. Pilih konfigurasi **app**, pilih emulator atau HP (USB debugging), tekan **Run**.
3. Scan barcode butuh Google Play services (pakai emulator image "Google Play" atau HP asli). Kamera emulator kurang andal untuk barcode; pakai HP asli saat demo.

Tanpa Firebase, semua fitur cek tetap jalan. Fitur akun (tambah produk, lapor, moderasi) aktif setelah mengikuti [FIREBASE_SETUP.md](FIREBASE_SETUP.md).

## Tes

```
./gradlew testDebugUnitTest
```

`AnalyzerTest` menguji mesin aturan (TC-ANL-01..05 dan kasus jebakan seperti "gelatin ikan", "kecap ikan", "E 471", salah ketik OCR, "peanut butter").

Aturan keamanan Firebase diuji di emulator lokal (butuh Node.js dan Java):

```
cd firestore-tests && npm install && npm test
```

## Struktur

```
app/src/main/
├─ assets/rules.json           daftar bahan kritis + alergen (DRAF, perlu validasi)
├─ assets/tanya_penjual.json   10 kategori makanan tanpa label
└─ java/id/ac/uii/gizipedia/
   ├─ GiziPediaApp.kt          AppContainer (DI manual)
   ├─ domain/                  Analyzer (pure Kotlin), Barcode, model, seam ML
   ├─ data/                    DataStore, Open Food Facts, Firebase, repository
   └─ ui/                      Compose: theme, komponen kartu, layar per fitur
firestore.rules             aturan keamanan backend, diuji oleh firestore-tests/ (storage.rules: tolak semua)
```

Arsitektur MVVM: layar membaca `StateFlow` dari ViewModel; ViewModel memanggil repository; logika halal/alergen ada di `domain/Analyzer.kt` tanpa ketergantungan Android.

## Keamanan dan privasi (ringkas)

- Profil alergi dan riwayat hanya disimpan di HP (DataStore); `allowBackup=false`.
- Hanya HTTPS (`network_security_config.xml`); barcode divalidasi checksum sebelum dikirim.
- Kamera lewat aplikasi kamera sistem dan Google code scanner: aplikasi tidak meminta izin `CAMERA`.
- Foto kontribusi dikompres ulang (metadata lokasi terbuang, ≤ 250 KB) lalu disimpan di Firestore; hanya pemilik dan admin yang bisa membacanya. Tidak butuh Cloud Storage, jadi cukup paket gratis Spark.
- Hak akses ditegakkan oleh `firestore.rules`, bukan oleh aplikasi. Peran admin hanya diubah dari Firebase Console.

## Yang dikerjakan teman (ML / TKPI)

Foto makanan (Gemini) dan data TKPI: lihat [ML_HANDOFF.md](ML_HANDOFF.md).

## Lisensi pihak ketiga

- Data produk: Open Food Facts (ODbL), foto CC BY-SA. Atribusi tampil di layar hasil dan Tentang.
- Huruf Archivo: SIL Open Font License 1.1 (`app/src/main/assets/licenses/archivo_ofl.txt`).
