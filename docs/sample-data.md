# Sample Data Development — Enterprise POS System

Dokumen ini mendokumentasikan sample data pada [seed_dev.sql](file:///home/agung/Development/metroindonesia/pos-system/shared-db/seed/seed_dev.sql) dan migrasi [V4__unit_and_relations.sql](file:///home/agung/Development/metroindonesia/pos-system/shared-db/migrations/V4__unit_and_relations.sql) untuk keperluan pengujian `posadmin`, `pos-api`, dan `pos-desktop`.

---

## 1. Unit Bisnis (`unit`) & Brand (`brand`)

### Unit Bisnis (`unit`)
| `unit_id` | `unit_code` | `unit_name` | `is_active` | Keterangan |
| :--- | :--- | :--- | :--- | :--- |
| `1` | `UNIT-FSH` | Metro Fashion & Footwear | `true` | Unit bisnis sepatu, sandal, tas, dan fashion utama |
| `2` | `UNIT-LFS` | Metro Lifestyle & Travel | `true` | Unit bisnis koper, perlengkapan travel, dan aksesoris |
| `3` | `UNIT-OUT` | Metro Outlet Clearance | `false` | Contoh unit bisnis nonaktif |

### Brand (`brand` — 1 Brand mereferensi ke 1 Unit)
| `brand_id` | `brand_code` | `brand_name` | `unit_id` | `is_active` |
| :--- | :--- | :--- | :--- | :--- |
| `101` | `GEOX` | GEOX | `1` (`UNIT-FSH`) | `true` |
| `102` | `CLARKS` | Clarks Originals | `1` (`UNIT-FSH`) | `true` |
| `201` | `SAMSONITE` | Samsonite Travel | `2` (`UNIT-LFS`) | `true` |

---

## 2. Cabang (`site`), Terminal (`terminal`), Perangkat (`device`), & Pengguna (`user` / `user_unit`)

### Cabang (`site` — 1 Unit memiliki lebih dari 1 Site)
| `site_id` | `site_code` | `site_name` | `unit_id` |
| :--- | :--- | :--- | :--- |
| `1` | `JKT01` | Metro Pondok Indah | `1` (`UNIT-FSH`) |
| `2` | `JKT02` | Metro Gandaria City | `1` (`UNIT-FSH`) |
| `3` | `BDG01` | Metro Trans Studio Bandung | `1` (`UNIT-FSH`) |
| `4` | `SBY01` | Metro Tunjungan Plaza Surabaya | `2` (`UNIT-LFS`) |

### Pengguna & Unit yang Dikelola (`user` & `user_unit` — 1 User dapat mengelola > 1 Unit)
| `user_id` | `username` | `full_name` | `role` | Unit yang Dikelola (`user_unit`) |
| :--- | :--- | :--- | :--- | :--- |
| `1` | `admin` | Administrator | `ADMIN` | `UNIT-FSH` (`1`), `UNIT-LFS` (`2`) |
| `2` | `spv01` | Supervisor Toko | `SUPERVISOR` | `UNIT-FSH` (`1`), `UNIT-LFS` (`2`) |
| `3` | `kasir01` | Kasir JKT01 | `CASHIER` | `UNIT-FSH` (`1`) |
| `4` | `spv02` | Supervisor Lifestyle | `SUPERVISOR` | `UNIT-LFS` (`2`) |

### Terminal (`terminal`)
| `terminal_id` | `terminal_code` | `site_id` | `terminal_name` |
| :--- | :--- | :--- | :--- |
| `1` | `T01` | `1` | Kasir Utama 1 - JKT01 |
| `2` | `T02` | `1` | Kasir Utama 2 - JKT01 |
| `3` | `T03` | `2` | Kasir Utama 1 - JKT02 |
| `4` | `T04` | `3` | Kasir Utama 1 - BDG01 |

### Perangkat Pembayaran (`device`)
| `device_id` | `device_code` | `device_name` | `site_id` | `paymentmethod_id` |
| :--- | :--- | :--- | :--- | :--- |
| `1` | `EDC-JKT01-01` | EDC BCA Kasir 1 JKT01 | `1` | `2` (`EDC_BCA`) |
| `2` | `EDC-JKT01-02` | EDC Mandiri Kasir 2 JKT01 | `1` | `3` (`EDC_MANDIRI`) |
| `3` | `QRIS-JKT02-01` | QRIS Static JKT02 | `2` | `4` (`QRIS`) |
| `4` | `EDC-BDG01-01` | EDC BCA Kasir 1 BDG01 | `3` | `2` (`EDC_BCA`) |

---

## 3. Master SKU (`sku`) — Multi-Brand & Multi-Unit

| `sku_id` | `sku_code` | `sku_name` | `brand_id` | `unit_id` (via Brand) | Kategori (`orictg`) | `sellprice` | `disctype` | `discvalue` |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `1001` | `GEOX-SP-001` | GEOX Nebula Man Black 42 | `101` (`GEOX`) | `1` (`UNIT-FSH`) | `SEPATU` | `2.499.000` | `NONE` | `0` |
| `1002` | `GEOX-SP-002` | GEOX Spherica Woman White 38 | `101` (`GEOX`) | `1` (`UNIT-FSH`) | `SEPATU` | `2.299.000` | `RATE` | `10%` |
| `1003` | `GEOX-SD-001` | GEOX Strada Man Brown 41 | `101` (`GEOX`) | `1` (`UNIT-FSH`) | `SANDAL` | `1.399.000` | `NONE` | `0` |
| `1004` | `GEOX-SD-002` | GEOX Brionia Woman Beige 37 | `101` (`GEOX`) | `1` (`UNIT-FSH`) | `SANDAL` | `1.499.000` | `VALUE` | `100.000` |
| `1005` | `GEOX-TS-001` | GEOX Urban Backpack Black | `101` (`GEOX`) | `1` (`UNIT-FSH`) | `TAS` | `1.899.000` | `NONE` | `0` |
| `1006` | `GEOX-TS-002` | GEOX Classic Tote Bag Navy | `101` (`GEOX`) | `1` (`UNIT-FSH`) | `TAS` | `1.699.000` | `RATE` | `15%` |
| `1007` | `CLK-SP-001` | Clarks Wallabee Maple Suede 42 | `102` (`CLARKS`) | `1` (`UNIT-FSH`) | `SEPATU` | `2.899.000` | `NONE` | `0` |
| `1008` | `CLK-SD-001` | Clarks Nature Sandal Dark Tan 41 | `102` (`CLARKS`) | `1` (`UNIT-FSH`) | `SANDAL` | `1.599.000` | `RATE` | `5%` |
| `2001` | `SAM-LG-001` | Samsonite Cosmolite Spinner 55cm Black | `201` (`SAMSONITE`) | `2` (`UNIT-LFS`) | `KOPER` | `7.499.000` | `NONE` | `0` |
| `2002` | `SAM-BP-001` | Samsonite Biz2Go Daypack Grey | `201` (`SAMSONITE`) | `2` (`UNIT-LFS`) | `TAS` | `2.599.000` | `VALUE` | `150.000` |

---

## 4. Multi-Barcode (`sku_barcode`)

| `barcode_id` | `sku_id` | `brand_id` | `barcode` | `is_primary` |
| :--- | :--- | :--- | :--- | :--- |
| `1` | `1001` | `101` | `8050036100011` | `true` |
| `2` | `1001` | `101` | `GEOX-SP-001-42` | `false` |
| `3` | `1002` | `101` | `8050036100028` | `true` |
| `4` | `1003` | `101` | `8050036100035` | `true` |
| `5` | `1004` | `101` | `8050036100042` | `true` |
| `6` | `1005` | `101` | `8050036100059` | `true` |
| `7` | `1005` | `101` | `GEOX-TS-001-OS` | `false` |
| `8` | `1006` | `101` | `8050036100066` | `true` |
| `9` | `1007` | `102` | `5059304000011` | `true` |
| `10` | `1008` | `102` | `5059304000028` | `true` |
| `11` | `2001` | `201` | `5400520100016` | `true` |
| `12` | `2002` | `201` | `5400520100023` | `true` |

---

## 5. Status Terminal (`terminal_status`), Customer, Salesperson & Event

- **`terminal_status`**: Terminal `T01`, `T02`, `T03` berstatus *online* (`last_seen_at` < 5 menit, versi `1.0.0`), sedangkan `T04` (BDG01) berstatus *offline* (`last_seen_at` 3 jam lalu, versi `0.9.9`) untuk menguji monitoring kesehatan terminal.
- **`customer`**: `WALKIN`, `CUST-001` (Budi Santoso), dan `CUST-002` (Siti Rahmawati).
- **`salesperson`**: `SPG-01` (JKT01), `SPG-02` (JKT02), dan `SPG-03` (BDG01).
- **`siteevent`**: `EVT-JKT01-YE26` (Year-End Sale Pondok Indah) dan `EVT-BDG01-BW26` (GEOX Brand Week Bandung).

---

## 6. Promo (`promo` — 1 Brand Spesifik vs Semua Barang di 1 Unit)

| `promo_id` | `promo_code` | `promo_type` | `unit_id` | `brand_id` (Cakupan) | `is_active` |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `1` | `DISC10-FOOTWEAR` | `ITEM_DISC` | `1` (`UNIT-FSH`) | `101` (Khusus Brand `GEOX`) | `true` |
| `2` | `YE-CASHBACK-100K` | `TX_DISC` | `1` (`UNIT-FSH`) | `NULL` (Semua Barang di `UNIT-FSH`) | `true` |
| `3` | `BUY2-SANDAL` | `BUY_X_GET_Y` | `1` (`UNIT-FSH`) | `101` (Khusus Brand `GEOX`) | `true` |
| `4` | `BUNDLE-TAS-SEPATU` | `BUNDLE` | `1` (`UNIT-FSH`) | `101` (Khusus Brand `GEOX`) | `false` |
| `5` | `ALL-FSH-5PCT` | `ITEM_DISC` | `1` (`UNIT-FSH`) | `NULL` (Semua Barang di `UNIT-FSH`: `GEOX` & `CLARKS`) | `true` |
| `6` | `SAM-TRAVEL-150K` | `ITEM_DISC` | `2` (`UNIT-LFS`) | `201` (Khusus Brand `SAMSONITE`) | `true` |

---

## 7. Shift, Transaksi (`sales_tx`), Pembayaran & Audit Log

- **`shift`**:
  - Shift `1` (`CLOSED`, kemarin, `T01`) untuk skenario tutup shift & rekonsiliasi kas.
  - Shift `2` (`OPEN`, hari ini, `T01`) dan Shift `3` (`OPEN`, hari ini, `T03`) untuk transaksi berjalan.
- **`sales_tx`**, **`sales_tx_item`**, **`sales_tx_payment`**:
  - `10001`: `PAID` Tunai (Shift 1).
  - `10002`: `PAID` EDC BCA + Promo `DISC10-FOOTWEAR` (Shift 2, hari ini).
  - `10003`: `PAID` Split Payment Tunai + QRIS (Shift 3, hari ini).
  - `10004`: `VOID` dengan `approved_by = 2` (Supervisor) & alasan tercatat.
  - `10005`: `RETURN` merujuk `ref_tx_id = 10001` dengan `approved_by = 2` (Supervisor).
- **`audit_log`**: Mencatat `CLOSE_SHIFT`, `VOID_TX`, dan `RETURN_TX`.
