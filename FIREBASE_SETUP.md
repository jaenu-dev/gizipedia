# Menyambungkan Firebase (akun, kontribusi, moderasi)

Tanpa langkah ini aplikasi tetap jalan: scan, analisis, riwayat, dan ensiklopedia bekerja offline. Menu akun hanya menampilkan "Fitur akun belum aktif".

Semua langkah memakai paket gratis **Spark**. Tidak perlu kartu kredit dan tidak perlu Cloud Storage: foto kontribusi disimpan di Firestore (maks. 3 foto, masing-masing ≤ 300 KB).

## 1. Buat project dan daftarkan aplikasi

1. Buka https://console.firebase.google.com → **Create a project** → nama mis. `gizipedia`. Google Analytics boleh dimatikan.
2. Di halaman project, klik ikon **Android** (Add app).
   - Android package name: `id.ac.uii.gizipedia` (harus persis).
   - App nickname: `GiziPedia`. SHA-1 boleh dikosongkan.
3. Klik **Download google-services.json**, lalu taruh di folder **`app/`** (sejajar `app/build.gradle.kts`).
   File ini sudah masuk `.gitignore`; jangan unggah ke repo publik.
4. Lewati langkah "Add Firebase SDK" di Console (sudah ada di proyek). Di Android Studio klik **Sync Project with Gradle Files**.
   Plugin google-services otomatis aktif hanya bila file itu ada.
5. Bagikan ke tim: Console → ⚙️ **Project settings → Users and permissions → Add member**, undang akun Google anggota tim sebagai **Editor**.
   Kirim `google-services.json` ke mereka lewat chat pribadi (bukan grup, bukan GitHub). Setiap anggota menaruhnya di `app/` di laptop masing-masing.

## 2. Authentication

Console → **Build → Authentication → Get started → Sign-in method → Email/Password → Enable → Save**.
(Bagian "Email link" tidak perlu diaktifkan.)

## 3. Firestore

1. Console → **Build → Firestore Database → Create database**.
2. Lokasi: `asia-southeast2 (Jakarta)`. Lokasi tidak bisa diubah setelah dibuat.
3. Pilih **Start in production mode**.
4. Buka tab **Rules**, hapus isinya, tempel seluruh isi file `firestore.rules` dari proyek ini, lalu **Publish**.

Yang dijaga oleh aturan itu:
- Pengguna hanya bisa membuat kontribusi atas namanya sendiri, berstatus `PENDING`, dengan ukuran tiap field dibatasi.
- Foto ada di subkoleksi `contributions/{id}/photos/{front|ingredients|nutrition}`, hanya bisa dibaca pemiliknya dan admin.
- Hanya admin yang bisa menulis `products`, `ruleset`, `ruleset_items`, dan menyetujui/menolak kontribusi.
- Peran di `users/{uid}` tidak bisa diubah dari aplikasi.

Jangan aktifkan **Storage**. Kalau sudah terlanjur aktif, tempel `storage.rules` (menolak semua akses).

### Uji aturan keamanan (sekali, dan setiap kali `firestore.rules` diubah)

Butuh Node.js dan Java (`brew install node openjdk`):

```
cd firestore-tests
npm install
npm test
```

Ada 8 tes, dan semuanya harus `pass`. Tes ini membuktikan bahwa pengguna tidak bisa menjadikan dirinya admin, tidak bisa menulis produk, tidak bisa melihat atau menempelkan foto ke kontribusi orang lain, dan foto lebih dari 300 KB ditolak. Tes jalan di emulator lokal, jadi tidak menyentuh project Firebase asli.

## 4. App Check (melindungi backend dari klien palsu)

Karena aplikasi tidak lewat Play Store, App Check memakai **debug token** untuk tiap HP/emulator demo.

1. Console → **Build → App Check → Apps** → pilih aplikasi Android → provider **Play Integrity** → Save (wajib diisi walau tidak dipakai).
2. Jalankan aplikasi versi debug di HP/emulator. Di **Logcat**, cari `DebugAppCheckProvider` dan salin token di baris
   `Enter this debug secret into the allow list...`.
3. Console → App Check → titik tiga pada aplikasi → **Manage debug tokens → Add debug token** → tempel → Save.
   Ulangi untuk setiap perangkat demo.
4. **Wajib.** Setelah semua perangkat terdaftar: App Check → tab **APIs** → **Cloud Firestore → Enforce**. Tanpa ini, siapa pun yang punya akun bisa mengirim data lewat script di luar aplikasi dan menghabiskan kuota gratis.
   Sebelum Enforce, cek grafik "verified requests" sudah naik, supaya demo tidak terkunci.

Debug token sama dengan kata sandi: jangan dibagikan di grup atau slide.

## 5. Jadikan akun sebagai admin

1. Dari aplikasi: **Profil → Masuk atau daftar** → buat akun.
2. Console → **Authentication → Users** → salin **User UID** akun itu.
3. Console → **Firestore → Data** → koleksi `users` → dokumen dengan ID UID tadi → ubah field `role` dari `USER` menjadi `ADMIN` → Update.
4. Tutup dan buka lagi tab Profil: menu **Moderasi** muncul.

## 6. Uji cepat

1. Akun biasa: scan barcode yang tidak dikenal → **Tambahkan produk** → isi dan kirim dengan foto.
2. **Profil → Kontribusiku**: statusnya `Menunggu`.
3. Akun admin: **Profil → Moderasi** → foto tampil → **Setujui**.
4. Scan barcode itu lagi: hasilnya kini dari GiziPedia, bukan Open Food Facts.

## 7. (Opsional) Perbarui daftar aturan tanpa update aplikasi

- Isi koleksi `ruleset_items` (satu dokumen per bahan; field sama dengan `assets/rules.json` bagian `rules`: `name`, `category`, `synonyms`, `eCodes`, `allergen`, `exceptions`, `reason`).
- Buat dokumen `ruleset/meta` dengan `version` lebih besar dari versi di `assets/rules.json`.
- Aplikasi mengunduhnya saat dibuka dengan internet. Daftar di Firestore harus **lengkap**, karena menggantikan daftar bawaan.

## Batas paket Spark yang relevan

- Firestore: 1 GiB data, 50 ribu baca dan 20 ribu tulis per hari. Satu kontribusi dengan 3 foto ≈ 4 tulis dan ≤ 0,9 MB.
- Authentication email/password: gratis tanpa batas praktis untuk demo.
