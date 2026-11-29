# Atelier Kurasi

Marketplace kurasi eksklusif untuk karya fashion desainer ternama berbasis **Kotlin + Jetpack Compose (Material 3)** yang terintegrasi dengan **Firebase Authentication (Google Sign-In via Credential Manager)**, **Cloud Firestore**, dan **Firebase Storage**.

---

## Arsitektur Modular (Clean MVVM)

```
app/src/main/java/com/example/
├── MainActivity.kt                  # Entry point, deep link affiliate, & role-based routing
├── core/
│   ├── data/                        # Repository layer (Auth, Catalog, CartAndOrder, Seller, Affiliate, Admin)
│   ├── firebase/                    # FirebaseProvider (named DB), StorageService (pre-upload validation), UiState
│   ├── model/                       # Firestore models (@Keep, @IgnoreExtraProperties, toCreateMap sanitizers)
│   └── util/                        # Formatters (IDR, rating, tanggal ulasan)
├── feature/
│   ├── auth/                        # Google Sign-In, RoleOnboardingScreen, & AuthViewModel
│   ├── customer/                    # Katalog, Profil Desainer, Detail Produk + Ulasan, Keranjang, Checkout, Pesanan
│   ├── seller/                      # Studio Desainer: Produk, Varian/Stok, Lookbook Storage, Pesanan Masuk
│   ├── affiliator/                  # Studio Affiliator: Tautan Referral, Statistik Klik/Konversi, Estimasi Komisi
│   └── admin/                       # Panel Super Admin: Kurasi Desainer, Moderasi, Pesanan, Komisi, RBAC, Platform
└── ui/
    ├── components/                  # Komponen editorial bersama (StarRatingRow, BusyButtonContent, Empty/Error/Loading)
    └── theme/                       # Material 3 Theme, ColorScheme, & Typography
```

---

## Kontrol Akses & Peran (RBAC)

- **Customer**: Menjelajahi katalog & rumah mode terkurasi, mencari & memfilter kategori, memilih varian ukuran/warna, menggunakan kode/link affiliator (`atelierkurasi://...`), mengelola keranjang per desainer, checkout, melacak pesanan, serta memberi **rating & ulasan terverifikasi** untuk pesanan berstatus `completed`.
- **Seller (Desainer)**: Mengelola profil rumah mode, menambah/mengedit produk & varian stok, mengunggah foto lookbook ke Firebase Storage (maks. 5 MB, JPEG/PNG/WebP), dan memproses pesanan masuk (`confirmed -> packed -> shipped -> completed`).
- **Affiliator**: Membuat kode & tautan referral unik per produk atau koleksi desainer, memantau klik, konversi, serta status komisi (`pending`, `eligible`, `paid`, `void`).
- **Super Admin**: Menyetujui/menangguhkan profil desainer, memoderasi & menyorot produk, memantau seluruh pesanan, mengatur komisi berjenjang (**Override Produk > Tarif Desainer > Global Default**), memperbarui status komisi, mengelola RBAC pengguna, dan mengatur banner/maintenance platform.

---

## Keamanan Data & Pemisahan Konfigurasi Lingkungan

- **Aturan Keamanan Firestore (`firestore.rules`)**:
  - RBAC berbasis dokumen `users/{uid}` dengan pencegahan eskalasi hak akses (`role` & `accountStatus` hanya dapat diubah oleh `super_admin`; pengguna hanya bisa mendaftar sebagai `customer`, `seller`, atau `affiliator`, kecuali email admin terotorisasi).
  - Validasi invarian server-side pada `orders`: `totalIdr == subtotalIdr + shippingFeeIdr + serviceFeeIdr`, kepemilikan `customerUid`, dan batas transisi status yang sah per peran.
  - Perlindungan manipulasi harga keranjang (`carts/{userId}/items/{itemId}` memverifikasi produk berstatus `active` dan `unitPriceIdr == product.priceIdr`).
  - Anti-spam ulasan terverifikasi (`product_reviews/rev_{orderId}_{productId}`): hanya pemilik pesanan berstatus `completed` yang dapat menulis satu ulasan per produk per pesanan (`rating` 1–5, komentar 5–600 karakter).
- **Aturan Keamanan Storage (`storage.rules`)**:
  - Unggahan gambar lookbook dibatasi pada jalur `products/{sellerUid}/{fileName}` milik seller terautentikasi, format gambar valid (`image/jpeg`, `image/png`, `image/webp`), dan ukuran maksimal `5 MB`.
- **Konfigurasi Lingkungan**:
  - Salin `.env.example` menjadi `.env` untuk variabel rahasia lokal (`.env`, `local.properties`, `*.jks`, dan `*.keystore` sudah dikecualikan di `.gitignore`).
  - Konfigurasi Firebase disimpan terpisah di `app/google-services.json` dan `app/src/main/res/values/firebase_applet_config.xml`. Jangan pernah melakukan hardcode API key atau kredensial pembayaran di dalam kode sumber Kotlin.
  - `android:allowBackup="false"` aktif pada `AndroidManifest.xml` serta aturan ProGuard menjaga model serialisasi Firestore di build rilis.

---

## Kesiapan Pembayaran & Backend Produksi

Pada fase prototipe ini, alur checkout dan pembaruan status awal berjalan langsung melalui Firestore dengan validasi aturan keamanan. Sebelum rilis produksi penuh ke pengguna akhir, hubungkan langkah pembayaran ke backend aman:

1. **Payment Gateway & Webhook (Midtrans / Xendit / Stripe)**:
   - Buat **Cloud Function / Backend API** untuk membuat *payment token / Snap URL* saat pesanan `pending_payment` dibuat.
   - Verifikasi tanda tangan webhook (*signature verification*) di backend sebelum mengubah status pesanan menjadi `paid` dan memotong stok varian secara atomik (*Firestore transaction*).
   - Batasi aturan `firestore.rules` pada transisi `pending_payment -> paid` agar hanya bisa ditulis oleh Admin SDK dari Cloud Function.
2. **Perhitungan Komisi & Pencairan Affiliator**:
   - Gunakan trigger `onDocumentUpdated` di Cloud Functions pada koleksi `orders` untuk memvalidasi atribusi referral dan mengonversi status komisi dari `pending` ke `eligible` saat pesanan berstatus `completed`.

---

## Pengujian Lokal

```bash
# 1. Unit tests Kotlin (model, validasi komisi, keranjang, ulasan & rating)
gradle :app:testDebugUnitTest

# 2. Pengujian Firestore Security Rules (memerlukan Firebase Emulator)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
