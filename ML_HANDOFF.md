# Serah terima: Foto Makanan (ML) dan data TKPI

Bagian ini dikerjakan teman tim. Semua UI-nya sudah ada dan tersembunyi sampai kamu mengisi dua "colokan" di `GiziPediaApp.kt`:

```kotlin
val foodPhoto: FoodPhotoRecognizer? = null   // isi -> tombol "Foto makanan" muncul
val nutrition: NutritionSource? = null       // isi -> panel "Perkiraan Nilai Gizi" muncul
```

Antarmukanya ada di `domain/MlSeams.kt`. Kamu tidak perlu mengubah layar.

## 0. Urutan kerja

1. Clone repo: `git clone https://github.com/jaenu-dev/gizipedia.git`, buka di Android Studio, lalu Run sekali untuk memastikan build jalan.
2. Pasang Firebase dulu ikuti [FIREBASE_SETUP.md](FIREBASE_SETUP.md). Gemini dipanggil lewat Firebase, jadi langkah ini wajib.
3. Kerjakan di branch sendiri (`git checkout -b ml-foto-tkpi`), lalu buka Pull Request ke `main`.
4. Jangan commit `app/google-services.json`, API key, atau file data mentah yang besar.

### Menyalakan Gemini (Firebase AI Logic)

1. Firebase Console → **Build → AI Logic → Get started** → pilih **Gemini Developer API** (bisa di paket gratis Spark).
2. Tambahkan dependensi. Di `gradle/libs.versions.toml` bagian `[libraries]`:
   `firebase-ai = { group = "com.google.firebase", name = "firebase-ai" }`
   lalu di `app/build.gradle.kts`: `implementation(libs.firebase.ai)` (versinya ikut Firebase BoM yang sudah ada).
3. Di App Check → tab **APIs**, nyalakan **Enforce** juga untuk **Firebase AI Logic**, supaya kuota Gemini tidak bisa dipakai dari luar aplikasi.
4. Pakai model Gemini Flash terbaru yang tersedia di Console sebagai `GEMINI_MODEL`.

## 1. `NutritionSource` (TKPI)

```kotlin
interface NutritionSource {
    suspend fun search(query: String, limit: Int = 10): List<FoodItem>
}
data class FoodItem(val code: String, val name: String, val per100g: Nutrients)
```

- Nilai **per 100 g** (energi kkal, protein, lemak, karbohidrat).
- Pastikan dulu izin pemakaian ulang data TKPI (pertanyaan Q-5 di dokumen). Cantumkan sumber dan tahunnya.
- Saran: simpan sebagai `assets/tkpi.json` atau `.csv` lalu cari di memori (data kecil, bisa offline). Pencarian toleran huruf besar/kecil dan kata sebagian.
- Dipakai di: layar Tanya Penjual (panel estimasi) dan layar Foto Makanan.

## 2. `FoodPhotoRecognizer` (Gemini lewat Firebase AI Logic)

```kotlin
fun interface FoodPhotoRecognizer {
    suspend fun recognize(jpeg: ByteArray): FoodGuess   // jpeg sudah dikompres, sisi terpanjang <= 1024 px
}
```

Isi `FoodGuess`:

| Field | Isi |
|---|---|
| `isFood` | `false` bila foto bukan makanan |
| `dishes` | maksimal 3 tebakan nama hidangan + `confidence` 0..1 |
| `categoryId` | salah satu id di `assets/tanya_penjual.json` (`gorengan`, `bakso`, `mi_ayam`, `chinese_food`, `sate`, `roti_kue`, `martabak`, `minuman`, `olahan_daging`, `sambal_bumbu`) atau `null` |
| `components` | komponen terlihat + perkiraan gram; `estimatePer100g` hanya cadangan bila tidak ada di TKPI |

Aturan yang wajib dijaga (dari SRS FR-32..FR-37):

- Pakai **Firebase AI Logic** (`com.google.firebase:firebase-ai`, backend Gemini Developer API). Jangan menaruh API key Gemini di aplikasi.
- Minta jawaban JSON terstruktur (`responseMimeType = "application/json"` + `responseSchema`), validasi hasilnya: gram dibatasi 1–1500, nama tidak kosong.
- Prompt: kenali makanan Indonesia, maksimal 3 tebakan, pecah komponen dengan gram, pilih kategori dari daftar di atas, **jangan menilai halal**.
- Batasi 20 foto per pengguna per hari (simpan hitungan di DataStore) dan aktifkan App Check (lihat FIREBASE_SETUP.md bagian 4).
- Lempar exception bila gagal; layar sudah menampilkan pesan dan jalur pilih manual.

Contoh kerangka:

```kotlin
class GeminiFoodRecognizer : FoodPhotoRecognizer {
    private val model = Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(GEMINI_MODEL, generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = FOOD_SCHEMA
        })

    override suspend fun recognize(jpeg: ByteArray): FoodGuess {
        val bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
        val text = model.generateContent(content { image(bmp); text(FOOD_PROMPT) }).text ?: error("kosong")
        return parseAndValidate(text)
    }
}
```

## 3. Uji

Rencana uji di dokumen tim: data uji **DS-5** (30 foto makanan, 10 kategori × 3) dan kasus **TC-17..TC-22**. Target: hidangan benar ada di 3 tebakan ≥ 80%.

## 4. Privasi

Foto dikirim ke Google untuk dikenali. Ini sudah ditulis di layar Foto Makanan dan kebijakan privasi (Profil → Tentang). Bila caranya berubah, perbarui teks `photo_privacy` dan `privacy_photos_body` di `strings.xml`.
