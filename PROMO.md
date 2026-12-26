# Panduan & Manual Fitur Promo — Enterprise POS System (`posadmin`)

Dokumen ini menjelaskan seluruh kemampuan modul **Promo** pada `posadmin`, struktur pengaturannya, serta panduan langkah demi langkah untuk berbagai skenario promo ritel.

---

## 1. Tampilan Grid, Filter, Urutan & Status Jadwal

Pada halaman **Promo**, daftar promo ditampilkan dan dikelola dengan fitur berikut:

- **Urutan Otomatis Berdasarkan Siklus Jadwal (`scheduleStatus`)**:
  1. **`Running`** *(hijau)* — Promo sedang aktif berjalan pada tanggal/waktu saat ini.
  2. **`Pending`** *(kuning)* — Promo terjadwal yang tanggal mulainya belum tiba.
  3. **`Finish`** *(abu-abu)* — Promo yang periode berlakunya sudah lewat; seluruh kolom baris otomatis dibuat *greyed out* **kecuali kolom Aksi** agar tombol tetap jelas.
- **Filter Pencarian**:
  - Cari berdasarkan kode/nama promo.
  - Filter berjenjang **Unit &rarr; Partner &rarr; Brand** (pilihan Brand otomatis disaring sesuai irisan Unit dan Partner).
  - Filter **Tipe Promo**, **Jadwal** (`Running` / `Pending` / `Finish`), dan **Status Aktif** (`Aktif` / `Nonaktif`).
- **Aksi pada Grid**:
  - **`View`**: Membuka ringkasan *read-only* lengkap (cakupan unit/partner/multi-brand, skema benefit, daftar item, scope cabang, dan tier).
  - **`Edit`**: Membuka dialog terpadu 4 tab (*Info & Skema Promo*, *Item Promo*, *Scope Cabang*, *Tier Qty / Member*) untuk mengubah seluruh konfigurasi promo sekaligus.
  - **`Hapus`**: Menghapus promo (jika belum pernah dipakai pada transaksi penjualan; jika sudah dipakai, nonaktifkan promo).

---

## 2. Tipe Promo & Skema Benefit yang Didukung

| Tipe Promo | Kegunaan Utama | Skema Benefit yang Tersedia |
| :--- | :--- | :--- |
| **`ITEM_DISC`** | Diskon langsung pada item/SKU/kategori/brand tertentu. | • `RATE` (%) + opsional Maks. Potongan (Cap)<br>• `VALUE` (Nominal Rp) |
| **`TX_DISC`** | Diskon total transaksi/struk berdasarkan minimum belanja. | • `RATE` (%) + opsional Maks. Potongan (Cap)<br>• `VALUE` (Nominal Rp) |
| **`BUY_X_GET_Y`** | Beli X dapat Y, **GWP** (*Gift With Purchase*), dan **PWP** (*Purchase With Purchase* / Tebus Murah). Item `TRIGGER` dibayar harga normal; benefit hanya berlaku pada item `REWARD`. | • `FREE_ITEM` — Gratis item Reward (GWP 100%)<br>• `SPECIAL_PRICE` — Harga tebus murah item Reward (PWP Rp)<br>• `RATE` — Diskon % pada item Reward<br>• `VALUE` — Potongan Rp pada item Reward |
| **`BUNDLE`** | Paket bundling harga gabungan atau diskon kumpulan item member bundling. | • `BUNDLE_PRICE` — Harga paket gabungan tetap (Rp)<br>• `VALUE` — Potongan nominal paket (Rp)<br>• `RATE` — Diskon paket (%) |

---

## 3. Cakupan Unit, Partner Konsinyasi, Multi-Brand & Cabang

Di tab **Info & Skema Promo**, cakupan berlaku promo diatur secara berurutan:

1. **Unit Bisnis (Opsional)**:
   - Pilih 1 Unit tertentu, atau kosongkan (**Semua Unit**) untuk promo lintas unit.
2. **Batasi Partner (Opsional)**:
   - Jika diisi, promo **hanya berlaku untuk SKU milik Partner konsinyasi tersebut**.
   - Jika dikosongkan, promo berlaku untuk barang Reguler maupun Consignment.
3. **Cakupan Brand (Multi-Brand)**:
   - Daftar Brand otomatis difilter berdasarkan irisan **Unit** dan **Partner** yang dipilih.
   - Anda dapat mencentang **lebih dari 1 Brand** (dilengkapi pencarian cepat, *Pilih Terfilter*, dan *Kosongkan*).
   - Jika **dikosongkan**, promo berlaku untuk **semua Brand** yang masuk dalam irisan Unit & Partner tersebut.
4. **Scope Cabang** *(tab `Scope Cabang`)*:
   - Centang cabang spesifik tempat promo berlaku, atau **kosongkan semua** agar promo berlaku **Nasional (Semua Cabang)** yang sesuai cakupan Unit & Brand.

---

## 4. Mode Pencocokan Item (`MIX_MATCH` vs `ALL_REQUIRED`) & Kuota Grup

Untuk menangani promo yang melibatkan **banyak SKU sekaligus** (mis. `SKU A, B, C, D, E, F, G`), tersedia pengaturan di tab **Info & Skema Promo**:

- **Mode Pencocokan Daftar Item**:
  - **`MIX_MATCH` (Bebas Pilih / Campur dari Daftar Item)**: Daftar SKU di tab *Item Promo* berfungsi sebagai *member pool*. Pelanggan boleh membeli kombinasi SKU mana saja dari daftar tersebut selama total kuantitasnya memenuhi **`Total Qty Trigger`**.
  - **`ALL_REQUIRED` (Wajib Beli Semua Item)**: Pelanggan wajib membeli **seluruh baris `TRIGGER`** yang didaftarkan sesuai `Qty` masing-masing baris (cocok untuk paket set komponen tetap, misalnya *1 Sepatu + 1 Tas*).
- **Kuota Grup**:
  - **`Total Qty Trigger (Min. Beli)`**: Total jumlah item yang harus dibeli dari daftar `TRIGGER`.
  - **`Total Qty Reward`**: Total jumlah item yang didapat dari daftar `REWARD` (`0` jika promo tidak memakai item reward terpisah).
- **Checklist Multi-SKU** *(tab `Item Promo`)*:
  - Saat *Tipe Target = `SKU`*, Anda dapat mencari dan **mencentang banyak SKU sekaligus**, memilih peran (`TRIGGER` atau `REWARD`), lalu klik **`+ Tambahkan SKU Tercentang`**.

---

## 5. Pengaturan Waktu, Prioritas & Tier Member

- **Periode Berlaku**: Menggunakan input **Rentang Tanggal** (`YYYY-MM-DD s/d YYYY-MM-DD`).
- **Jam & Hari Berlaku (Opsional)**: Batasi jam tertentu (mis. *Happy Hour* `14:00 - 17:00`) dan hari tertentu (Sen–Min). Kosongkan jika berlaku sepanjang hari/setiap hari.
- **Min. Belanja (Rp)**: Syarat minimum total transaksi sebelum promo dapat digunakan.
- **Prioritas & Combinable**:
  - Angka **Prioritas** lebih kecil dieksekusi lebih dulu.
  - Centang **Combinable** jika promo boleh digabung dengan promo lain dalam satu transaksi.
- **Tier Qty / Member** *(tab `Tier Qty / Member`)*:
  - Opsional: atur diskon bertingkat berdasarkan `Min Qty` dan `Tier Pelanggan` (`ALL`, `REGULAR`, `MEMBER`, `VIP`).

---

## 6. Contoh Kasus & Panduan Input

### Kasus 1: Diskon Item Reguler (`ITEM_DISC`)
*Contoh: Diskon 10% (maksimal potongan Rp 500.000) untuk kategori `SEPATU` brand `GEOX`.*
1. **Info & Skema Promo**:
   - Tipe Promo: `ITEM_DISC` | Skema: `RATE`, Nilai Diskon: `10`, Maks. Potongan: `500000`.
   - Unit: `UNIT-FSH` | Brand: centang `GEOX`.
   - Mode Item: `MIX_MATCH`, Total Qty Trigger: `1`, Total Qty Reward: `0`.
2. **Item Promo**: Tipe Target `CATEGORY` &rarr; pilih `SEPATU` &rarr; Peran `TRIGGER` &rarr; klik `+ Tambah Target`.

---

### Kasus 2: Member Bundling Mix & Match Banyak SKU (`SKU A..G` Beli Min. 3)
*Contoh: Beli minimal 3 item bebas pilih dari `SKU A, B, C, D, E, F, G` dengan harga paket fix Rp 299.000 (atau diskon 20%).*
1. **Info & Skema Promo**:
   - Tipe Promo: **`BUNDLE`**.
   - Skema Paket Bundling:
     - Pilih **`BUNDLE_PRICE`** dan isi **`Harga Paket Bundling (Rp)` = `299000`** *(untuk harga fix)*, **atau**
     - Pilih **`RATE`** dan isi `20` *(untuk diskon 20%)*.
   - Mode Pencocokan Item: **`MIX_MATCH`**.
   - **`Total Qty Trigger` = `3`**, **`Total Qty Reward` = `0`**.
2. **Item Promo**:
   - Tipe Target: `SKU` | Peran Item: **`TRIGGER`**.
   - Centang `SKU A, B, C, D, E, F, G` pada daftar checklist &rarr; klik **`+ Tambahkan SKU Tercentang`**.

---

### Kasus 3: 3 Item Trigger Mendapat 2 Item Reward (Level Banyak SKU)
*Contoh: Beli bebas 3 pcs dari `SKU A, B, C, D` &rarr; dapat bebas 2 pcs dari `SKU X, Y, Z` (gratis / harga tebus).*
1. **Info & Skema Promo**:
   - Tipe Promo: **`BUY_X_GET_Y`** *(untuk GWP/PWP)* atau **`BUNDLE`** *(jika ingin 1 harga paket gabungan)*.
   - Skema Benefit:
     - **`FREE_ITEM`** jika 2 item Reward **gratis 100%** (GWP).
     - **`SPECIAL_PRICE`** jika 2 item Reward **tebus murah** (PWP, mis. Rp 50.000).
   - Mode Pencocokan Item: **`MIX_MATCH`**.
   - **`Total Qty Trigger` = `3`**, **`Total Qty Reward` = `2`**.
2. **Item Promo**:
   - Pilih Peran **`TRIGGER`** &rarr; centang `SKU A, B, C, D` &rarr; klik **`+ Tambahkan SKU Tercentang`**.
   - Pilih Peran **`REWARD`** &rarr; centang `SKU X, Y, Z` &rarr; klik **`+ Tambahkan SKU Tercentang`**.

---

### Kasus 4: Paket Bundling Set Komponen Wajib (`ALL_REQUIRED`)
*Contoh: Paket 1 Sepatu `GEOX-SP-001` + 1 Tas `GEOX-TS-001` seharga Rp 3.899.000.*
1. **Info & Skema Promo**:
   - Tipe Promo: **`BUNDLE`** | Skema: **`BUNDLE_PRICE`**, Harga Paket Bundling: `3899000`.
   - Mode Pencocokan Item: **`ALL_REQUIRED`**.
2. **Item Promo**:
   - Masukkan `GEOX-SP-001` (`TRIGGER`, Qty `1`) dan `GEOX-TS-001` (`TRIGGER`, Qty `1`).

---

### Kasus 5: PWP / GWP Berdasarkan Minimum Belanja Struk (Tanpa Item Trigger)
*Contoh: Belanja minimal Rp 1.500.000, bisa tebus murah `Tas Travel` seharga Rp 199.000.*
1. **Info & Skema Promo**:
   - Tipe Promo: **`BUY_X_GET_Y`** | Skema: **`SPECIAL_PRICE`**, Harga Tebus Reward: `199000`.
   - **Min. Belanja (Rp)**: `1500000`.
   - Mode: `MIX_MATCH`, **`Total Qty Trigger` = `0`**, **`Total Qty Reward` = `1`**.
2. **Item Promo**:
   - Pilih Peran **`REWARD`** &rarr; centang SKU `Tas Travel` &rarr; klik **`+ Tambahkan SKU Tercentang`**.

---

### Kasus 6: Promo Khusus Partner Konsinyasi & Multi-Brand
*Contoh: Diskon 10% khusus koleksi konsinyasi Partner `PT Mitra Mode Nusantara` pada brand `CLARKS` dan `COACH`.*
1. **Info & Skema Promo**:
   - **1. Unit Bisnis**: `UNIT-FSH`.
   - **2. Batasi Partner**: pilih `PT Mitra Mode Nusantara`.
   - **3. Cakupan Brand**: daftar brand otomatis hanya menampilkan brand milik partner tersebut di `UNIT-FSH`; centang `CLARKS` dan `COACH`.
2. **Simpan** — sistem otomatis memvalidasi bahwa seluruh SKU/Brand yang ditargetkan benar-benar milik partner tersebut.
