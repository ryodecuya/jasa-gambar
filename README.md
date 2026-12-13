# JasaGambar

Marketplace yang mempertemukan **pekerja** (drafter/engineer freelance) dengan **pemberi kerja** (kontraktor, konsultan, perusahaan) untuk pekerjaan gambar **MEP, arsitektur, dan struktur**.

- **Aplikasi Android** (`android/`): semua fitur. Kotlin + Jetpack Compose, compileSdk/targetSdk 36, minSdk 24.
- **Website** (`web/`): hanya pratinjau proyek dan talenta. Daftar akun dan semua aksi diarahkan ke aplikasi. Di-deploy ke GitHub Pages.
- **Backend**: Firebase Authentication (Google saja), Cloud Firestore, Cloud Storage, Cloud Functions.
- **Rekber (escrow)**: pembayaran lewat **Midtrans Snap**, pencairan otomatis lewat **Midtrans Payouts**, semuanya diatur Cloud Functions (`functions/`).

Nama "JasaGambar" masih sementara. Ganti di `android/app/src/main/res/values/strings.xml` dan judul di `web/index.html`.

## Fitur

| Fitur | Pekerja | Pemberi kerja |
|---|---|---|
| Pertama buka aplikasi: pilih "Pekerja" atau "Pemberi kerja", lalu masuk dengan Google | ✓ | ✓ |
| Profil: bidang (MEP/Arsitektur/Struktur), disiplin, software, pengalaman, tarif, sertifikasi | ✓ | |
| Portofolio gambar (gambar/PDF) | ✓ | |
| Pasang proyek: bidang, disiplin, jenis pekerjaan, lingkup, budget, deadline, file referensi | | ✓ |
| Cari proyek + filter bidang | ✓ | ✓ |
| Cari talenta + filter bidang dan software | ✓ | ✓ |
| Kirim / ubah penawaran (harga, waktu, catatan) | ✓ | |
| Bandingkan penawaran (penanda termurah dan tercepat), pilih pekerja | | ✓ |
| Bayar ke rekber (QRIS, VA, e-wallet, kartu lewat Midtrans) | | ✓ |
| Kirim hasil, minta revisi, riwayat revisi | ✓ | ✓ |
| Terima hasil: dana langsung masuk ke saldo pekerja | | ✓ |
| Chat dengan lampiran file, undang pekerja ke proyek | ✓ | ✓ |
| Saldo, tarik saldo otomatis ke rekening, riwayat penarikan | ✓ | |

### Alur proyek

```
terbuka ──pilih penawaran──▶ menunggu_pembayaran ──dana masuk (Midtrans)▶ dikerjakan
   │                                                                      │
   └──dibatalkan                         revisi ◀──minta revisi── review ◀┘ kirim hasil
                                           └──────kirim hasil──────▶ │
                                                                     └─terima hasil─▶ selesai
```

Status `dikerjakan` dan `selesai` hanya bisa diubah oleh Cloud Functions, jadi pekerja tidak mulai bekerja sebelum dana benar-benar masuk, dan dana tidak bisa dilepas tanpa persetujuan pemberi kerja.

### Cara kerja rekber dan saldo

1. Pemberi kerja memilih penawaran. `createEscrowPayment` membuat transaksi **Midtrans Snap** sebesar harga kesepakatan + biaya layanan (`PLATFORM_FEE_PERCENT`, default 5%). Pemberi kerja bayar lewat QRIS, VA, e-wallet, atau kartu.
2. Notifikasi Midtrans (tanda tangan diperiksa, lalu status diambil ulang dari API Midtrans) membuat proyek otomatis berstatus `dikerjakan`.
3. Pemberi kerja mengonfirmasi hasil. `releaseEscrow` menandai proyek `selesai` dan **langsung menambah saldo pekerja** (`wallets/{uid}`).
4. Pekerja menekan **Tarik saldo**. `requestWithdrawal` membuat dan menyetujui payout lewat **Midtrans Payouts** ke rekening pekerja. Notifikasi Payouts memperbarui status menjadi `berhasil`, atau `gagal` (saldo dikembalikan otomatis).

Tidak ada langkah yang butuh campur tangan admin selama Midtrans Payouts aktif. Selama Payouts belum aktif (secret `PAYOUT_*` diisi `-`), penarikan tercatat dengan status `menunggu`. Admin mentransfer manual lalu memanggil `markWithdrawalPaid`.

**Soal legalitas:** Midtrans menerima akun perorangan (KTP + NPWP) untuk menerima pembayaran. Fitur Payouts (transfer ke rekening orang lain) kemungkinan besar mensyaratkan badan usaha. Tanyakan ke Midtrans. Jika perlu, PT Perorangan bisa didirikan online lewat AHU tanpa notaris. Untuk sengketa (pemberi kerja tidak merespons, pekerja tidak mengirim hasil), tetapkan aturan di syarat dan ketentuan.

## Struktur folder

```
android/                 Proyek Android Studio
  app/google-services.json.example
functions/index.js       Cloud Functions (Midtrans, rekber, saldo)
web/                     Website preview (GitHub Pages)
firestore.rules          Aturan keamanan Firestore
storage.rules            Aturan keamanan Storage
firestore.indexes.json   Index Firestore
.github/workflows/       Build APK otomatis dan deploy website
```

## Setup langkah demi langkah

### 1. Firebase

1. Buat proyek di https://console.firebase.google.com.
2. **Authentication** > Sign-in method > aktifkan **Google**. Isi email dukungan.
3. **Firestore Database** > buat database, lokasi `asia-southeast2 (Jakarta)`.
4. **Storage** > aktifkan, lokasi yang sama.
5. **Project settings** > Your apps > tambahkan **aplikasi Android** dengan package `com.jasagambar.app`.
   - Tambahkan **SHA-1** sertifikat debug Anda (Android Studio: Gradle > app > Tasks > android > signingReport, atau `./gradlew signingReport`). Tanpa SHA-1, login Google akan gagal.
   - Unduh `google-services.json` dan taruh di `android/app/google-services.json`.
6. Tambahkan juga **aplikasi Web** (untuk website preview), lalu salin konfigurasinya ke `web/firebase-config.js`.
7. Cloud Functions memerlukan paket **Blaze** (bayar sesuai pemakaian, ada kuota gratis).

### 2. Midtrans

1. Daftar di https://dashboard.midtrans.com (bisa perorangan dengan KTP + NPWP). Mulai di mode **Sandbox**.
2. Ambil **Server Key** di Settings > Access Keys.
3. Settings > Payment > **Notification URL**: isi URL fungsi `midtransNotification` (terlihat setelah deploy), misalnya `https://asia-southeast2-PROJECT_ID.cloudfunctions.net/midtransNotification`.
4. **Midtrans Payouts** (untuk tarik saldo otomatis): ajukan aktivasi ke Midtrans. Setelah aktif:
   - Ambil **API key Creator** dan **API key Approver**, serta **Merchant Key** untuk tanda tangan notifikasi.
   - Isi Notification URL Payouts dengan URL fungsi `payoutNotification`.
   - Pastikan approval lewat API tidak meminta OTP, dan saldo Payouts terisi (atur agar settlement pembayaran masuk ke saldo Payouts, atau top up berkala).

### 3. Deploy aturan, index, dan Cloud Functions

```bash
npm install -g firebase-tools
firebase login
cp .firebaserc.example .firebaserc        # ganti project id
cd functions && npm install && cd ..

firebase functions:secrets:set MIDTRANS_SERVER_KEY
# Isi "-" untuk tiga secret di bawah jika Payouts belum aktif (penarikan jadi manual)
firebase functions:secrets:set PAYOUT_CREATOR_KEY
firebase functions:secrets:set PAYOUT_APPROVER_KEY
firebase functions:secrets:set PAYOUT_MERCHANT_KEY

cp functions/.env.example functions/.env   # sesuaikan isinya
firebase deploy --only firestore,storage,functions
```

Isi `functions/.env`:

| Variabel | Keterangan |
|---|---|
| `MIDTRANS_PRODUCTION` | `false` untuk sandbox, `true` untuk produksi |
| `PLATFORM_FEE_PERCENT` | Biaya layanan yang ditambahkan ke tagihan pemberi kerja |
| `MIN_WITHDRAWAL` | Minimal tarik saldo (default 50000) |
| `ADMIN_UIDS` | UID Firebase admin (pisahkan koma), untuk `markWithdrawalPaid` |
| `APP_RETURN_URL` | Halaman setelah bayar, misalnya `https://USERNAME.github.io/jasa-gambar/bayar-selesai.html` |

Setelah semua lancar di sandbox, ganti `MIDTRANS_PRODUCTION=true` dan pakai kunci produksi.

### 4. Aplikasi Android

1. Buka folder `android/` di Android Studio (versi terbaru yang mendukung AGP 8.13).
2. Pastikan `app/google-services.json` sudah ada.
3. Run ke HP atau emulator yang memiliki Google Play Services.
4. Region Cloud Functions ada di `Repo.REGION` (`asia-southeast2`). Harus sama dengan `functions/index.js`.

Untuk rilis ke Play Store: buat keystore, atur `signingConfigs` di `app/build.gradle.kts`, lalu tambahkan **SHA-1 release** dan **SHA-1 App Signing dari Play Console** ke Firebase.

### 5. Website di GitHub Pages

1. Push repo ke GitHub, lalu buka Settings > Pages > Source: **GitHub Actions**.
2. Workflow `Deploy website` akan menerbitkan folder `web/` setiap ada perubahan di branch `main`.
3. Selama `web/firebase-config.js` belum diisi, website menampilkan data contoh.
4. Isi `PLAY_STORE_URL` (atau `APK_URL`) di `web/firebase-config.js` supaya tombol "Unduh aplikasi" mengarah ke aplikasi.
5. Domain sendiri nanti: Settings > Pages > Custom domain, lalu ubah juga `APP_RETURN_URL`.

GitHub Pages gratis untuk repo **public**. Untuk repo private butuh GitHub Pro.

### 6. Build APK otomatis

Workflow `Build APK` berjalan setiap ada perubahan di `android/`. Hasil APK debug bisa diunduh dari tab Actions > run terakhir > Artifacts.

Tambahkan secret repo `GOOGLE_SERVICES_JSON` (Settings > Secrets and variables > Actions) berisi seluruh isi file `google-services.json` supaya APK dari Actions bisa login. Tanpa secret ini APK tetap dibuild memakai file contoh, tetapi login tidak berfungsi.

## Model data Firestore

| Koleksi | Isi | Akses |
|---|---|---|
| `users/{uid}` | Profil publik (peran, nama, keahlian, portofolio, perusahaan) | baca: semua; tulis: pemilik |
| `private/{uid}` | Email, nomor HP, rekening | hanya pemilik |
| `projects/{id}` | Proyek, status, kesepakatan, `escrow` | baca: semua; tulis: dibatasi per status (lihat `firestore.rules`) |
| `projects/{id}/offers/{uidPekerja}` | Penawaran | pekerja tersebut dan pemberi kerja |
| `projects/{id}/deliveries/{id}` | Kiriman hasil dan permintaan revisi | pemberi kerja dan pekerja terpilih |
| `chats/{uidA_uidB}/messages/{id}` | Chat dan lampiran | dua anggota chat |
| `wallets/{uid}` + `ledger` | Saldo pekerja dan riwayatnya | ditulis Cloud Functions, dibaca pemilik |
| `withdrawals/{id}` | Penarikan saldo ke rekening | ditulis Cloud Functions, dibaca pekerja |

## Tahap berikutnya

- Notifikasi push (Firebase Cloud Messaging) untuk penawaran, chat, dan status rekber.
- Rating dan ulasan setelah proyek selesai.
- Panel admin untuk penarikan manual dan sengketa.
- Verifikasi sertifikat dan identitas pekerja.

## Uji aturan keamanan

`tests/firestore.rules.test.mjs` menguji 40 skenario aturan Firestore (pasang proyek, penawaran, memilih pekerja, rekber dan saldo tidak bisa dipalsukan, kirim hasil, revisi, chat).

```bash
cd tests && npm install && npm test
```

## Perlindungan dana

| Aturan | Nilai | Diatur di |
| --- | --- | --- |
| Hasil diterima otomatis bila pemberi kerja diam | 7 hari (pengingat hari ke-3 dan ke-6) | `functions/index.js` `AUTO_ACCEPT_DAYS` |
| Pilihan penawaran dibatalkan bila dana tidak disetor | 3 hari (pengingat hari ke-2) | `PAY_DEADLINE_DAYS` |
| Batas revisi | 3 kali | `MAX_REVISIONS` dan `firestore.rules` |
| Sengketa | Pemberi kerja atau pekerja mengajukan, admin memutuskan persentase dana untuk pekerja | `openDispute`, `resolveDispute` |

Tenggat dijalankan fungsi terjadwal `deadlines` setiap jam. Admin adalah UID yang tercantum di `ADMIN_UIDS` (`functions/.env`); panel sengketa muncul di tab Akun milik admin. Bagian dana yang dikembalikan ke pemberi kerja ditransfer manual oleh admin.
