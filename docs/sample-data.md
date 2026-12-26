# Sample Data Development — Enterprise POS System

Dokumen ini mendokumentasikan dataset pengembangan berskala menengah-besar pada [seed_dev.sql](file:///home/agung/Development/metroindonesia/pos-system/shared-db/seed/seed_dev.sql) untuk pengujian `posadmin`, `pos-api`, dan `pos-desktop` (termasuk pengujian filter, *multi-picker* Unit/Cabang/Brand, serta View Detail relasi).

---

## Ringkasan Volume Sample Data

| Entitas / Tabel | Jumlah Baris | Keterangan |
| :--- | :--- | :--- |
| **Unit Bisnis (`unit`)** | **6 Unit** | 5 Aktif (`UNIT-FSH`, `UNIT-LFS`, `UNIT-BTY`, `UNIT-KDS`, `UNIT-HME`) & 1 Nonaktif (`UNIT-OUT`) |
| **Partner (`partner`)** | **6 Partner** | 5 Partner konsinyasi Aktif & 1 Nonaktif (`PT Mitra Mode Nusantara`, `PT Kosmetik Prestige Indonesia`, dll.) |
| **Brand (`brand`)** | **60 Brand** | Tersebar di 6 Unit (47 Reguler + 13 Consignment; 56 Aktif, 4 Nonaktif) |
| **Cabang (`site`)** | **15 Cabang** | 14 Aktif & 1 Nonaktif (`BTM01`), mencakup `site_unit` (42 relasi) & `site_brand` (76 relasi) |
| **Terminal & Perangkat** | **22 Terminal & 16 Device** | Status *Online*, *Warning* (>15 mnt), dan *Offline* (>60 mnt), beserta EDC BCA/Mandiri & QRIS |
| **Pengguna (`user`)** | **13 User** | Multi-Unit (`user_unit`) & Multi-Site (`user_site`) lintas `ADMIN`, `SUPERVISOR`, `CASHIER`, & `PARTNER` |
| **Salesperson (`salesperson`)** | **16 SPG** | Tersebar di seluruh 15 Cabang (mencakup SPG Internal & SPG Partner konsinyasi) |
| **Master SKU & Barcode** | **2.128 SKU & 2.132 Barcode** | **30–41 SKU per Brand** (mencakup SKU Reguler & Consignment) + 6 aturan `sku_branch_price` |
| **Promo (`promo`)** | **12 Promo** | `ITEM_DISC`, `TX_DISC`, `BUY_X_GET_Y`, `BUNDLE` (cakupan 1 Brand, 1 Unit penuh, maupun khusus SKU milik Partner tertentu) |
| **Shift, Transaksi & Audit** | **6 Shift, 9 Transaksi, 4 Audit** | Mencakup `PAID` (termasuk snapshot `partner_id` pada `sales_tx_item` konsinyasi), `VOID`, dan `RETURN` |

---

## 1. Unit Bisnis (`unit`) & Distribusi 60 Brand (`brand`)

Setiap Brand mereferensi tepat ke **1 Unit Bisnis** (`brand.unit_id`):

| `unit_id` | `unit_code` | `unit_name` | Status | Rentang `brand_id` | Jumlah Brand | Contoh Brand |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `1` | `UNIT-FSH` | Metro Fashion & Footwear | Aktif | `101` – `118` | **18 Brand** | `GEOX`, `CLARKS`, `ECCO`, `HUSHPUPPIES`, `PEDRO`, `ALDO`, `CHARLESKEITH`, `LACOSTE`, `LEVIS`, `COACH`, `NINEWEST` *(nonaktif)* |
| `2` | `UNIT-LFS` | Metro Lifestyle & Travel | Aktif | `201` – `212` | **12 Brand** | `SAMSONITE`, `AMERICANTOUR`, `DELSEY`, `TUMI`, `LOJEL`, `THULE`, `FOSSIL`, `SEIKO`, `CASIO`, `RAYBAN`, `SWATCH` *(nonaktif)* |
| `3` | `UNIT-OUT` | Metro Outlet Clearance | Nonaktif | `301` – `303` | **3 Brand** | `METRO_BASIC`, `URBAN_CLEAR`, `BAZAAR_LINE` *(nonaktif)* |
| `4` | `UNIT-BTY` | Metro Beauty & Fragrance | Aktif | `401` – `410` | **10 Brand** | `LANCOME`, `ESTEELAUDER`, `CLINIQUE`, `SHISEIDO`, `SKII`, `KIEHLS`, `YSL_BEAUTY`, `DIOR_BEAUTY`, `LOCCITANE`, `BODYSHOP` *(nonaktif)* |
| `5` | `UNIT-KDS` | Metro Kids & Toys | Aktif | `501` – `509` | **9 Brand** | `LEGO`, `MOTHERCARE`, `CARTERS`, `OSHKOSH`, `HOTWHEELS`, `BARBIE`, `FISHERPRICE`, `PIGEON`, `SMIGGLE` |
| `6` | `UNIT-HME` | Metro Home & Living | Aktif | `601` – `608` | **8 Brand** | `KINGKOIL`, `SERTA`, `AKEMI`, `ZWILLING`, `TEFAL`, `LOCKNLOCK`, `CORELLE`, `NESPRESSO` |

---

## 2. Daftar 15 Cabang (`site`, `site_unit`, & `site_brand`)

Dataset 15 cabang dibagi menjadi dua pola cakupan brand sesuai aturan bisnis:
- **Mode Otomatis (`site_brand` dikosongkan — 7 Cabang)**: Otomatis meng-include seluruh brand yang berada di bawah `unit_id` terpilih pada `site_unit`.
- **Mode Brand Spesifik (`site_brand` diisi — 8 Cabang)**: Hanya brand yang terdaftar di `site_brand` (dan berasal dari `site_unit` cabang tersebut) yang berlaku efektif.

| `site_id` | `site_code` | `site_name` | Status | Unit Terpilih (`site_unit`) | Mode `site_brand` | Jumlah Brand Efektif |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `1` | `JKT01` | Metro Pondok Indah Mall | Aktif | `1, 2, 4, 5, 6` (5 Unit) | **Kosong (Otomatis)** | **57 Brand** (Semua brand Unit 1, 2, 4, 5, 6) |
| `2` | `JKT02` | Metro Gandaria City | Aktif | `1, 2, 4` (3 Unit) | **Spesifik** | **12 Brand** (`GEOX`, `ECCO`, `PEDRO`, `COACH`, `SAMSONITE`, `TUMI`, `LANCOME`, dll.) |
| `3` | `BDG01` | Metro Trans Studio Bandung | Aktif | `1, 5` (2 Unit) | **Spesifik** | **8 Brand** (`GEOX`, `CLARKS`, `HUSHPUPPIES`, `ALDO`, `LEVIS`, `LEGO`, `MOTHERCARE`, `HOTWHEELS`) |
| `4` | `SBY01` | Metro Tunjungan Plaza Surabaya | Aktif | `2, 4, 6` (3 Unit) | **Kosong (Otomatis)** | **30 Brand** (Semua brand Unit 2, 4, 6) |
| `5` | `JKT03` | Metro Plaza Senayan | Aktif | `1, 2, 4, 6` (4 Unit) | **Kosong (Otomatis)** | **48 Brand** (Semua brand Unit 1, 2, 4, 6) |
| `6` | `JKT04` | Metro Puri Indah Mall | Aktif | `1, 5, 6` (3 Unit) | **Kosong (Otomatis)** | **35 Brand** (Semua brand Unit 1, 5, 6) |
| `7` | `JKT05` | Metro Mall Taman Anggrek | Aktif | `1, 2` (2 Unit) | **Spesifik** | **10 Brand** Fashion & Travel pilihan |
| `8` | `DPK01` | Metro Margocity Depok | Aktif | `1, 5` (2 Unit) | **Kosong (Otomatis)** | **27 Brand** (Semua brand Unit 1 & 5) |
| `9` | `TGR01` | Metro Bintaro Jaya Xchange | Aktif | `1, 2, 5` (3 Unit) | **Spesifik** | **11 Brand** Fashion, Travel & Kids pilihan |
| `10` | `BGR01` | Metro Botani Square Bogor | Aktif | `1, 6` (2 Unit) | **Spesifik** | **7 Brand** Fashion & Home pilihan |
| `11` | `SMG01` | Metro Ciputra Mall Semarang | Aktif | `1, 4` (2 Unit) | **Spesifik** | **8 Brand** Fashion & Beauty pilihan |
| `12` | `SOL01` | Metro The Park Solo | Aktif | `1, 5` (2 Unit) | **Spesifik** | **6 Brand** Fashion & Kids pilihan |
| `13` | `MKS01` | Metro Trans Studio Makassar | Aktif | `1, 2, 4` (3 Unit) | **Kosong (Otomatis)** | **40 Brand** (Semua brand Unit 1, 2, 4) |
| `14` | `MDN01` | Metro Centre Point Medan | Aktif | `1, 2, 4, 6` (4 Unit) | **Spesifik** | **14 Brand** pilihan lintas 4 Unit |
| `15` | `BTM01` | Metro Mega Mall Batam | Nonaktif | `1, 3` (2 Unit) | **Kosong (Otomatis)** | **21 Brand** (Semua brand Unit 1 & 3) |

---

## 3. Pengguna Multi-Unit & Multi-Site (`user`, `user_unit`, `user_site`)

| `user_id` | `username` | `full_name` | Role | Unit (`user_unit`) | Cabang (`user_site`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `1` | `admin` | Administrator Pusat | `ADMIN` | `1, 2, 4, 5, 6` | Seluruh 14 Cabang Aktif (`JKT01`..`MDN01`) |
| `2` | `spv01` | Supervisor Area Jakarta | `SUPERVISOR` | `1, 2, 4, 5` | 7 Cabang Jabodetabek (`JKT01`..`TGR01`) |
| `3` | `kasir01` | Kasir Pondok Indah | `CASHIER` | `1, 2` | `JKT01` |
| `4` | `spv02` | Supervisor Lifestyle & East | `SUPERVISOR` | `2, 4, 6` | `JKT01`, `SBY01`, `JKT03`, `MKS01` |
| `5` | `spv03` | Supervisor Jabar & Jateng | `SUPERVISOR` | `1, 4, 5, 6` | `BDG01`, `BGR01`, `SMG01`, `SOL01` |
| `6` | `spv04` | Supervisor Sumatera | `SUPERVISOR` | `1, 2, 4, 6` | `MDN01`, `BTM01` |
| `7` | `kasir02` | Kasir Plaza Senayan | `CASHIER` | `1, 4` | `JKT03` |
| `8` | `kasir03` | Kasir Tunjungan Surabaya | `CASHIER` | `2, 4, 6` | `SBY01` |
| `9` | `kasir04` | Kasir Makassar | `CASHIER` | `1, 2, 4` | `MKS01` |
| `10` | `kasir_btm` | Kasir Batam *(Nonaktif)* | `CASHIER` | `1, 3` | `BTM01` |
| `11` | `partner_mode` | PIC PT Mitra Mode Nusantara | `PARTNER` (`partner_id=1`) | `1` | `JKT01`, `JKT02`, `BDG01`, `JKT03` |
| `12` | `partner_beauty` | PIC PT Kosmetik Prestige Indonesia | `PARTNER` (`partner_id=2`) | `4` | `JKT01`, `JKT02`, `SBY01`, `JKT03` |
| `13` | `partner_travel` | PIC PT Koper & Gaya Hidup Prima | `PARTNER` (`partner_id=3`) | `2` | `JKT01`, `JKT02`, `JKT03`, `MDN01` |

---

## 4. Master SKU, Promo & Transaksi

- **Master SKU (`sku` — 2.128 item) & Barcode (`sku_barcode` — 2.132 barcode)**:
  - **28 SKU utama** (`1001`–`1014`, `2001`–`2005`, `4001`–`4004`, `5001`–`5002`, `6001`–`6003`) dengan multi-barcode.
  - **2.100 SKU bulk** (`10101`–`60838`) yang digenerate otomatis untuk seluruh 60 Brand (masing-masing 30–41 SKU per Brand) lengkap dengan barcode EAN-13 primary, variasi kategori, harga, diskon (`NONE`, `RATE`, `VALUE`), dan status aktif/nonaktif.
- **Promo (`promo` — 10 aturan)**:
  - Promo khusus **1 Brand**: `DISC10-FOOTWEAR` (`GEOX`), `BUY2-SANDAL` (`GEOX`), `BUNDLE-TAS-SEPATU` (`GEOX`), `SAM-TRAVEL-150K` (`SAMSONITE`), `LEGO-HOLIDAY-200K` (`LEGO`), `LANCOME-VIP-15PCT` (`LANCOME`).
  - Promo **Semua Barang di 1 Unit** (`brand_id IS NULL`): `YE-CASHBACK-100K` (`UNIT-FSH`), `ALL-FSH-5PCT` (`UNIT-FSH`), `BTY-GLOW-10PCT` (`UNIT-BTY`), `HOME-YEAREND-250K` (`UNIT-HME`).
- **Transaksi (`sales_tx` — `10001`..`10008`)**:
  - Mencakup penjualan hari ini & kemarin di cabang `JKT01`, `JKT02`, `JKT03` (Plaza Senayan), `SBY01` (Surabaya), dan `MKS01` (Makassar), lengkap dengan pembayaran Tunai, EDC, QRIS, Split Payment, serta skenario `VOID` dan `RETURN` yang tercatat pada `audit_log`.

---

## Cara Menjalankan Ulang Seed Data

Script [seed_dev.sql](file:///home/agung/Development/metroindonesia/pos-system/shared-db/seed/seed_dev.sql) bersifat **idempotent** (aman dijalankan berulang kali tanpa melanggar trigger immutability `sales_tx` dan otomatis menyelaraskan sequence `site_id_seq`, `user_id_seq`, `salesperson_id_seq`, serta `sku_sync_version_seq`).
