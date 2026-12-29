# QA Checklist: Master Data & Referensi

- **Acuan Spesifikasi:** [unit.md](../modules/unit.md), [partner.md](../modules/partner.md), [brand.md](../modules/brand.md), [group.md](../modules/group.md), [category.md](../modules/category.md), [season.md](../modules/season.md), [sku.md](../modules/sku.md), [site.md](../modules/site.md), [sitetype.md](../modules/sitetype.md), [sitegrade.md](../modules/sitegrade.md), [terminal.md](../modules/terminal.md), [paymentmethod.md](../modules/paymentmethod.md), [binset.md](../modules/binset.md), [device.md](../modules/device.md), [customer.md](../modules/customer.md), [salesperson.md](../modules/salesperson.md)
- **Prasyarat:** Akun `ADMIN`, `PARTNER`, dan data seed awal tersedia.

---

## 1. Standar UI Grid, Form & Searchable Combobox

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `MD-01` | Navigasi View via link kolom utama | `ADMIN` | Klik hyperlink nama/kode utama pada grid master data | Modal View/Detail terbuka; garis bawah hanya muncul saat hover | ` ` | |
| `MD-02` | Tombol Edit & Hapus sesuai standar | `ADMIN` | Buka modal Edit pada salah satu record | Kolom aksi grid hanya tombol Edit; tombol **Hapus** berada di kiri bawah modal Edit | ` ` | |
| `MD-03` | Searchable combobox master besar | `ADMIN` | Buka form yang memilih `Brand`, `SKU`, `Product`, atau `Partner` | Menggunakan *searchable combobox* (bisa mengetik untuk memfilter), bukan `<select>` polos | ` ` | |

---

## 2. Organisasi & Produk (`unit`, `partner`, `brand`, `group`, `category`, `season`, `sku`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `MD-04` | CRUD `unit` & guard duplikasi | `ADMIN` | Tambah, edit, dan coba duplikasi `unit_code` | Create/Edit sukses; duplikasi → `409 Conflict` | ` ` | |
| `MD-05` | CRUD `partner` & guard hapus | `ADMIN` | Coba hapus `partner` yang dipakai `brand`/`sku`/`user` | Ditolak `409 Conflict` | ` ` | |
| `MD-06` | Constraint konsinyasi pada `brand` | `ADMIN` | Set `is_consignment = TRUE` tanpa `partner_id`, lalu coba `FALSE` dengan `partner_id` | Keduanya ditolak `400 Bad Request` | ` ` | |
| `MD-07` | Akses eksklusif `ADMIN` pada `group`, `category`, `season` | `SUPERVISOR` / `MANAGER` / `PARTNER` | Akses endpoint `GET /POST /DELETE` untuk `group`, `category`, `season` | Ditolak `403 Forbidden`; hanya `ADMIN` yang berhasil | ` ` | |
| `MD-08` | Relasi `group` → `category` | `ADMIN` | Buat `category` baru, filter berdasarkan `group` | Kategori terhubung dan tampil sesuai `group`-nya | ` ` | |
| `MD-09` | Validasi `sku` (konsinyasi, diskon & barcode) | `ADMIN` | 1. Simpan SKU `is_consignment = TRUE` tanpa partner<br>2. Set `disctype = RATE`, `discvalue = 120`<br>3. Set `disctype = NONE` | 1 & 2 ditolak `400`; 3 me-reset `discvalue = 0` (disabled) | ` ` | |
| `MD-10` | Keunikan `sku_code` per brand | `ADMIN` | Buat 2 SKU dengan `sku_code` sama pada brand berbeda vs brand sama | Brand berbeda diizinkan; brand sama ditolak `409 Conflict` | ` ` | |

---

## 3. Site, Perangkat & Referensi Operasional (`site`, `sitetype`, `sitegrade`, `terminal`, `customer`, `salesperson`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `MD-11` | CRUD `sitetype`, `sitegrade`, `site` | `ADMIN` | Tambah & edit site lengkap dengan relasi `site_unit` & `site_brand` | Tersimpan; hapus `sitetype`/`sitegrade` terpakai → `409 Conflict` | ` ` | |
| `MD-12` | Validasi `terminal` per site | `ADMIN` | Buat terminal baru dengan `terminal_id` valid (0–4095) & duplikat `terminal_code` | Valid tersimpan; duplikat → `409 Conflict` | ` ` | |
| `MD-13` | `device` independen dari `paymentmethod` | `ADMIN` | Buka form tambah/edit `device` | Tidak ada field `paymentmethod`; hanya `device_code`, `device_name`, `site_id`, `is_active` | ` ` | |
| `MD-14` | Cakupan `user_site` pada `device` | `SUPERVISOR` dengan `user_site` terbatas | Akses list & detail `device` di luar sitenya | List hanya menampilkan device site yang diizinkan; detail luar site → `403 Forbidden` | ` ` | |
| `MD-15` | CRUD `customer` & `salesperson` | `ADMIN` | Uji validasi gender `customer` (`M`/`F`), relasi `site`/`partner` pada `salesperson` | Gender selain `M`/`F` ditolak `400`; data valid tersimpan | ` ` | |

---

## 4. Metode Pembayaran & BIN (`paymentmethod`, `binset`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `MD-16` | Multi-`binset` pada `paymentmethod` | `ADMIN` | Hubungkan 2 `binset` ke 1 `paymentmethod`, simpan & buka detail | Kedua `binset` tersimpan di `paymentmethod_binset` dan tampil di detail (tanpa daftar `device`) | ` ` | |
| `MD-17` | Flag `is_cash`, `allow_split_default`, `requires_bin` | `ADMIN` | Set dan simpan ketiga flag pada `paymentmethod` | Nilai tersimpan & konsisten saat dibuka kembali | ` ` | |
| `MD-18` | Validasi `bin_number` & multi-binset | `ADMIN` | 1. Input BIN tidak valid (3 digit / huruf)<br>2. Input BIN duplikat dalam 1 binset<br>3. Masukkan BIN `411111` ke `Binset A` dan `Binset B` | 1 & 2 ditolak `400`; 3 diizinkan | ` ` | |
| `MD-19` | Info `binsetCount` & search by BIN | `ADMIN` | 1. Buka detail `Binset A`<br>2. Cari `411111` di filter `binset` | Detail menampilkan jumlah binset (`binsetCount >= 2`) untuk `411111`; filter menemukan kedua binset | ` ` | |
| `MD-20` | Guard pelepasan/hapus `binset` terpakai | `ADMIN` | 1. Hapus `binset` yang terpasang di `paymentmethod_binset`<br>2. Lepas `binset` dari `paymentmethod` saat BIN-nya di-exclude di `promopayment` aktif | Keduanya ditolak `409 Conflict` | ` ` | |

---

## 5. Catatan Temuan / Defect
| Defect ID | Referensi Test ID | Ringkasan Masalah | Severity | Status |
| :--- | :--- | :--- | :---: | :---: |
| | | | | |
