# Spesifikasi Skema Database — Enterprise POS System

Dokumen ini mendefinisikan spesifikasi bisnis dan aturan validasi skema database yang menjadi acuan bersama antara `shared-db/` (PostgreSQL & Firebird), `pos-api`, `pos-admin`, dan `pos-desktop`.

---

## 1. Tabel `sku` (Master Data Item)

Tabel `sku` menyimpan master data item yang disinkronkan dengan sistem inventory.

### Daftar Field Minimal

| Nama Field | Tipe Data (Konseptual) | Wajib / Nullable | Keterangan |
| :--- | :--- | :--- | :--- |
| `sku_id` | `int8` (BIGINT) | `NOT NULL` | Primary key |
| `sku_isdisabled` | `bool` (BOOLEAN) | `NOT NULL`, default `false` | Jika `true`, produk nonaktif dan tidak dapat ditransaksikan di POS |
| `sku_code` | `varchar(90)` | `NULL` | Kode unik SKU untuk masing-masing brand |
| `sku_name` | `varchar(256)` | `NULL` | Nama item SKU |
| `product_code` | `varchar(30)` | `NOT NULL`, default `''` | Kode product / article |
| `variance_code` | `varchar(30)` | `NOT NULL`, default `''` | Kode variasi (misalnya warna, material) |
| `skuopt_code` | `varchar(30)` | `NOT NULL`, default `''` | Kode opsi SKU (misalnya size) |
| `brand_id` | `int4` (INTEGER) | `NULL` / FK | Foreign key ke `brand.brand_id` (setiap `brand` merujuk ke 1 `unit`) |
| `is_consignment` | `bool` (BOOLEAN) | `NOT NULL`, default `false` | Status konsinyasi SKU (`true` = barang konsinyasi milik `partner`, `false` = barang reguler) |
| `partner_id` | `int4` (INTEGER) | `NULL` / FK | Foreign key ke `partner.partner_id` (**wajib diisi** jika `is_consignment = true`, dan **wajib `NULL`** jika `is_consignment = false`) |
| `origro` | `varchar(120)` | `NULL` | Nama group original dari supplier / principal |
| `orictg` | `varchar(120)` | `NULL` | Nama kategori original dari supplier / principal |
| `gro_id` | `int4` (INTEGER) | `NULL` | Kode group konsolidasi / mapping internal |
| `ctg_id` | `int4` (INTEGER) | `NULL` | Kode kategori konsolidasi / mapping internal |
| `sea_id` | `int2` (SMALLINT) | `NULL` | Kode season |
| `sellprice` | `decimal(15, 2)` | `NULL` / default `0` | Harga jual default |
| `disctype` | `varchar(10)` | `NOT NULL`, default `'NONE'` | Tipe diskon: `'NONE'`, `'VALUE'` (nominal Rupiah), atau `'RATE'` (persentase) |
| `discvalue` | `decimal(15, 2)` | `NOT NULL`, default `0` | Nilai diskon sesuai `disctype` (nominal Rupiah jika `'VALUE'`, persentase jika `'RATE'`) |
| `is_taxable` | `bool` (BOOLEAN) | `NOT NULL`, default `true` | Jika `true`, item dikenai pajak; jika `false`, item dibebaskan dari pajak |
| `source_updated_at` | `timestamp` | `NULL` | Waktu update terakhir data di sistem utama / inventory (acuan delta sync ke `pos-admin`) |
| `updated_at` | `timestamp` | `NOT NULL`, default `CURRENT_TIMESTAMP` | Waktu update terakhir di `pos-admin` (PostgreSQL) |
| `sync_version` | `int8` (BIGINT) | `NOT NULL`, default `1` | Versi sinkronisasi inkremental untuk *delta sync* dari `pos-admin`/`pos-api` ke `pos-desktop` |
| `synced_at` | `timestamp` | `NULL` | Waktu terakhir data berhasil disinkronkan (ke `pos-admin` maupun di sisi lokal `pos-desktop`) |

### Catatan Teknis & Constraint
1. **Keunikan `sku_code` per Brand:**
   - Gunakan composite unique constraint `UNIQUE (brand_id, sku_code)` (bukan unique pada `sku_code` saja).
2. **Aturan Konsinyasi (`is_consignment` & `partner_id`):**
   - Gunakan `CHECK` constraint `(is_consignment = TRUE AND partner_id IS NOT NULL) OR (is_consignment = FALSE AND partner_id IS NULL)`.
3. **Kompatibilitas PostgreSQL & Firebird:**
   - Saat diimplementasikan di `shared-db/migrations/` (PostgreSQL) dan `shared-db/firebird/` (Firebird), sesuaikan tipe `text` menjadi `VARCHAR(n)` dengan panjang yang jelas agar kompatibel di kedua database.
3. **Alur Sinkronisasi (Delta Sync):**
   - **Sistem Utama -> `pos-admin` (PostgreSQL):** Gunakan `source_updated_at` untuk menarik perubahan data terbaru dari sistem inventory, lalu perbarui `updated_at`, naikkan `sync_version`, dan catat `synced_at`.
   - **`pos-admin` / `pos-api` -> `pos-desktop` (Firebird):** `pos-desktop` mengirim `sync_version` terakhir yang dimiliki untuk mengunduh hanya baris `sku` dengan `sync_version > last_sync_version`, lalu memperbarui `synced_at` lokal.

---

## 2. Aturan Validasi Diskon (`disctype` & `discvalue`)

Pada tabel `sku`, jenis dan nilai diskon ditentukan menggunakan `disctype` dan `discvalue` agar tidak terjadi konflik antara diskon nominal dan persentase.

1. **Database Level (`shared-db/`):**
   - `disctype` hanya boleh bernilai `'NONE'`, `'VALUE'`, atau `'RATE'`.
   - Tambahkan `CHECK` constraint untuk konsistensi nilai:
     ```sql
     CHECK (disctype IN ('NONE', 'VALUE', 'RATE'))
     CHECK (discvalue >= 0)
     CHECK (disctype <> 'RATE' OR discvalue <= 100)
     ```
2. **API Level (`pos-api` & `pos-admin`):**
   - Tolak request dengan HTTP `400 Bad Request` apabila `disctype` tidak valid, `discvalue < 0`, atau `disctype = 'RATE'` dengan `discvalue > 100`.
3. **UI Level (`pos-admin`):**
   - Sediakan pemilih `disctype` (*Tidak Ada* / *Nominal (Rp)* / *Persentase (%)*). Jika `'NONE'` dipilih, input `discvalue` otomatis dinonaktifkan (*disabled*) dan di-reset ke `0`.

---

## 3. Aturan Pricing, Pajak & Pembulatan

1. **Harga Default vs Harga Khusus Site (PostgreSQL vs Firebird):**
   - **Di PostgreSQL (`pos-admin` — Pusat):** `sellprice`, `disctype`, dan `discvalue` pada tabel `sku` berfungsi sebagai **harga default/pusat**, sedangkan harga khusus per site dan periode disimpan pada tabel terpisah (`sku_branch_price` dengan `site_id`, `sku_id`, `sellprice`, `disctype`, `discvalue`, `effective_from`, `effective_to`, `sync_version`).
   - **Di Firebird (`pos-desktop` — Site):** Mesin kasir hanya menyimpan harga yang **sudah di-resolve** untuk site dan periode aktifnya langsung pada tabel `sku` lokal, sehingga tidak perlu menyimpan data site lain maupun riwayat periode.
2. **Status Pajak (`is_taxable`):**
   - `is_taxable` menentukan apakah item dikenai pajak (`true`) atau dibebaskan dari pajak (`false`), sedangkan tarif pajak mengikuti konfigurasi sistem/site.
   - `sellprice` diasumsikan sudah termasuk pajak (*tax-inclusive*) untuk item dengan `is_taxable = true`, kecuali ditentukan lain oleh konfigurasi site.
3. **Pemisahan Diskon Item (`sku`) vs Promo Engine (`pos.desktop.promo.jar`):**
   - `disctype` dan `discvalue` pada `sku` digunakan untuk diskon langsung/permanen (*markdown price*) dari sistem utama.
   - Diskon berjadwal, bersyarat, atau kombinasi (seperti beli X gratis Y, bundling, periode tanggal/jam) ditangani oleh `pos.desktop.promo.jar`.
4. **Aturan Pembulatan (*Rounding*):**
   - Perhitungan diskon persentase (`disctype = 'RATE'`) menggunakan pembulatan `HALF_UP` ke Rupiah terdekat agar hasil kalkulasi di `pos-admin`, `pos-api`, dan `pos-desktop` selalu konsisten.

---

## 4. Tabel Transaksi Penjualan

Transaksi dibuat secara *offline-first* di `pos-desktop` (Firebird) dan dikirim ke `pos-api` (PostgreSQL) secara *idempotent*.

### A. `sales_tx` (Header Transaksi)

| Nama Field | Tipe Data (Konseptual) | Wajib / Nullable | Keterangan |
| :--- | :--- | :--- | :--- |
| `tx_id` | `int8` (BIGINT) | `NOT NULL` | Primary key (TSID 64-bit) sekaligus **idempotency key** untuk mencegah duplikasi saat retry sync |
| `tx_number` | `varchar(50)` | `NOT NULL` | Nomor struk unik per terminal/site |
| `site_id` | `int4` (INTEGER) | `NOT NULL` | Kode site |
| `channel_id` | `int2` (SMALLINT) | `NOT NULL` | Foreign key ke tabel `channel` (misalnya reguler/kasir, Tokopedia, dll.) |
| `siteevent_id` | `int8` (BIGINT) | `NULL` | Foreign key ke tabel `siteevent` (event tertentu yang diadakan toko saat transaksi) |
| `terminal_id` | `int2` (SMALLINT) | `NOT NULL` | Foreign key ke tabel `terminal` (`0`–`4095`, sekaligus `nodeId` TSID) |
| `shift_id` | `int8` (BIGINT) | `NOT NULL` | Foreign key ke tabel `shift` (TSID 64-bit) |
| `cashier_id` | `int8` (BIGINT) | `NOT NULL` | Foreign key ke tabel `user` (`user_id` kasir) |
| `salesperson_id` | `int8` (BIGINT) | `NULL` | Foreign key ke tabel `salesperson` (sales/SPG yang melayani transaksi) |
| `customer_id` | `int8` (BIGINT) | `NULL` | Foreign key ke tabel `customer` (`NULL` untuk transaksi *walk-in* / non-member) |
| `txstatus_id` | `int2` (SMALLINT) | `NOT NULL` | Foreign key ke tabel `txstatus` (misalnya `COMPLETED`, `VOID`, `RETURN`) |
| `ref_tx_id` | `int8` (BIGINT) | `NULL` | Referensi ke `sales_tx.tx_id` transaksi asli (wajib jika status = `VOID` atau `RETURN`) |
| `tx_date` | `timestamp` | `NOT NULL` | Waktu transaksi dibuat di kasir |
| `gross_amount` | `decimal(15, 2)` | `NOT NULL` | Total harga sebelum diskon |
| `discount_amount` | `decimal(15, 2)` | `NOT NULL`, default `0` | Total seluruh diskon (item + transaksi/promo) |
| `tax_amount` | `decimal(15, 2)` | `NOT NULL`, default `0` | Total pajak (untuk item dengan `is_taxable = true`) |
| `net_amount` | `decimal(15, 2)` | `NOT NULL` | Total akhir yang harus dibayar |
| `void_reason` | `text` / `varchar(255)` | `NULL` | Alasan pembatalan/retur (wajib jika status = `VOID` / `RETURN`) |
| `approved_by` | `int8` (BIGINT) | `NULL` | Foreign key ke tabel `user` (`user_id` supervisor yang mengotorisasi void/retur/diskon manual) |
| `pos_version` | `varchar(16)` | `NOT NULL` | Versi aplikasi `pos-desktop` yang digunakan saat transaksi dibuat (untuk tracking) |

### B. `sales_tx_item` (Detail Item Transaksi)

Menyimpan **snapshot** harga, diskon, dan status pajak saat transaksi terjadi agar perubahan master `sku` di masa depan tidak mengubah histori struk.

| Nama Field | Tipe Data (Konseptual) | Wajib / Nullable | Keterangan |
| :--- | :--- | :--- | :--- |
| `tx_item_id` | `int8` (BIGINT) | `NOT NULL` | Primary key (TSID 64-bit) |
| `tx_id` | `int8` (BIGINT) | `NOT NULL` | Foreign key ke `sales_tx.tx_id` |
| `sku_id` | `int8` (BIGINT) | `NOT NULL` | Referensi ke `sku.sku_id` |
| `sku_code` | `varchar(100)` | `NOT NULL` | Snapshot kode SKU saat transaksi |
| `sku_name` | `varchar(255)` | `NOT NULL` | Snapshot nama item saat transaksi |
| `partner_id` | `int4` (INTEGER) | `NULL` / FK | Snapshot pemilik SKU (`partner.partner_id`) saat transaksi apabila item konsinyasi (`NULL` jika reguler) |
| `qty` | `decimal(12, 3)` | `NOT NULL` | Kuantitas (mendukung desimal untuk timbangan) |
| `orisellprice` | `decimal(15, 2)` | `NOT NULL` | Snapshot harga jual asli dari master `sku` saat transaksi |
| `oridisctype` | `varchar(10)` | `NOT NULL`, default `'NONE'` | Snapshot tipe diskon asli dari master `sku` (`'NONE'`, `'VALUE'`, `'RATE'`) |
| `oridiscvalue` | `decimal(15, 2)` | `NOT NULL`, default `0` | Snapshot nilai diskon asli dari master `sku` |
| `sellprice` | `decimal(15, 2)` | `NOT NULL` | Harga jual satuan final yang dipakai saat transaksi (bisa sama dengan `orisellprice` atau hasil ubah harga manual) |
| `disctype` | `varchar(10)` | `NOT NULL`, default `'NONE'` | Tipe diskon item final saat transaksi (`'NONE'`, `'VALUE'`, `'RATE'`) |
| `discvalue` | `decimal(15, 2)` | `NOT NULL`, default `0` | Nilai diskon item final saat transaksi |
| `promo_id` | `int8` (BIGINT) | `NULL` | Referensi ke `promoitem.promoitem_id` yang digunakan (nama kolom `promo_id` dipertahankan demi backward compatibility kontrak sync) |
| `promo_discount` | `decimal(15, 2)` | `NOT NULL`, default `0` | Diskon tambahan dari `pos.desktop.promo.jar` |
| `is_taxable` | `bool` (BOOLEAN) | `NOT NULL` | Snapshot status pajak item saat transaksi |
| `tax_amount` | `decimal(15, 2)` | `NOT NULL`, default `0` | Nilai pajak baris item |
| `subtotal` | `decimal(15, 2)` | `NOT NULL` | Nilai akhir baris item setelah diskon |

### C. `sales_tx_payment` (Detail Pembayaran / Split Payment)

| Nama Field | Tipe Data (Konseptual) | Wajib / Nullable | Keterangan |
| :--- | :--- | :--- | :--- |
| `tx_payment_id` | `int8` (BIGINT) | `NOT NULL` | Primary key (TSID 64-bit) |
| `tx_id` | `int8` (BIGINT) | `NOT NULL` | Foreign key ke `sales_tx.tx_id` |
| `paymentmethod_id` | `int2` (SMALLINT) | `NOT NULL` | Foreign key ke tabel `paymentmethod` (misalnya Tunai, EDC/Kartu, QRIS, Voucher) |
| `device_id` | `int4` (INTEGER) | `NULL` | Foreign key ke tabel `device` (perangkat EDC/pembayaran non-tunai yang digunakan) |
| `amount` | `decimal(15, 2)` | `NOT NULL` | Nominal yang dibayar dengan metode ini |
| `reference_no` | `varchar(100)` | `NULL` | Nomor referensi / approval code EDC / QRIS / kode voucher |
| `paid_at` | `timestamp` | `NOT NULL` | Waktu pembayaran dicatat |

### D. Tabel Referensi Transaksi (`channel` & `txstatus`)

1. **`channel`**
   - `channel_id` (`int2`, PK), `channel_code` (`varchar(20)`, unique, misal `'REGULER'`, `'TOPED'`), `channel_name` (`varchar(100)`).
2. **`txstatus`**
   - `txstatus_id` (`int2`, PK), `txstatus_code` (`varchar(20)`, unique, misal `'COMPLETED'`, `'VOID'`, `'RETURN'`), `txstatus_name` (`varchar(100)`).
3. **`terminal`**
   - `terminal_id` (`int2`, PK, `0`–`4095`), `terminal_code` (`varchar(20)`, unique), `site_id` (`int4`), `terminal_name` (`varchar(100)`), `is_active` (`bool`).
4. **`shift`**
   - `shift_id` (`int8`, PK, TSID 64-bit), `site_id` (`int4`), `terminal_id` (`int2`), `cashier_id` (`int8`), `opened_at` (`timestamp`), `closed_at` (`timestamp`, nullable), `opening_cash` (`decimal(15, 2)`), `closing_cash` (`decimal(15, 2)`, nullable), `shift_status` (`varchar(20)` — `'OPEN'` / `'CLOSED'`).
5. **`paymentmethod`**
   - `paymentmethod_id` (`int2`, PK, auto-increment via `paymentmethod_id_seq`), `paymentmethod_code` (`varchar(20)`, unique, misal `'CASH'`, `'EDC_CARD'`, `'QRIS'`, `'VOUCHER'`), `paymentmethod_name` (`varchar(100)`), `is_active` (`bool`).
6. **`device`**
   - `device_id` (`int4`, PK, auto-increment via `device_id_seq`), `device_code` (`varchar(30)`, unique), `device_name` (`varchar(100)`), `site_id` (`int4`), `paymentmethod_id` (`int2`, FK ke `paymentmethod`), `is_active` (`bool`).
6b. **`binset` & `bin` (Kelompok BIN Kartu Kredit/Debit)**
   - `binset`: `binset_id` (`int2`, PK, auto-increment via `binset_id_seq`), `binset_name` (`varchar(60)`, `NOT NULL`, unique), `is_active` (`bool`, default `true`).
   - `bin`: `binset_id` (`int2`, `NOT NULL`, FK ke `binset.binset_id` `ON DELETE CASCADE`), `bin_number` (`varchar(8)`, `NOT NULL`, 4–8 digit angka), dengan `PRIMARY KEY (binset_id, bin_number)` sehingga `bin_number` unik di dalam setiap `binset`.
7. **`customer`**
   - `customer_id` (`int8`, PK, auto-increment via `customer_id_seq`), `customer_code` (`varchar(30)`, unique), `customer_name` (`varchar(100)`), `gender` (`varchar(1)`, nullable, hanya `'M'` atau `'F'`), `phone` (`varchar(30)`), `email` (`varchar(100)`), `is_active` (`bool`).
8. **`unit` (Unit Bisnis)**
   - `unit_id` (`int4`, PK), `unit_code` (`varchar(30)`, unique), `unit_name` (`varchar(90)`, `NOT NULL`), `description` (`varchar(255)`, nullable), `is_active` (`bool`, default `true`), `updated_at` (`timestamp`), `sync_version` (`int8`, default `1`).
8b. **`partner` (Pemilik SKU Konsinyasi)**
   - `partner_id` (`int4`, PK, auto-increment via `partner_id_seq`), `partner_name` (`varchar(255)`, `NOT NULL`, unique), `is_active` (`bool`, default `true`).
9. **`brand`**
   - `brand_id` (`int4`, PK), `brand_code` (`varchar(30)`, unique), `brand_name` (`varchar(100)`, `NOT NULL`), `unit_id` (`int4`, `NOT NULL`, FK ke `unit.unit_id`), `is_consignment` (`bool`, `NOT NULL`, default `false`), `partner_id` (`int4`, nullable, FK ke `partner.partner_id`), `is_active` (`bool`, default `true`).
   - **Rule:**
     1. 1 `brand` wajib mereferensi ke 1 `unit`.
     2. Apabila `is_consignment = true`, maka `partner_id` **wajib diisi**; apabila `is_consignment = false`, maka `partner_id` **tidak boleh diisi (`NULL`)**.
10. **`sitetype`, `sitegrade`, `site`, `site_unit`, & `site_brand`**
    - `sitetype`: `sitetype_id` (`int2`, PK, auto-increment via `sitetype_id_seq`), `sitetype_name` (`varchar(30)`, `NOT NULL`, unique — contoh: `1 = Main Store`, `2 = Temporary Store`, `3 = Bazar`, `4 = Staffsale`).
    - `sitegrade`: `sitegrade_id` (`int2`, PK, auto-increment via `sitegrade_id_seq`), `sitegrade_name` (`varchar(30)`, `NOT NULL`, unique — contoh: `1 = A`, `2 = B`, `3 = C`).
    - `site`: `site_id` (`int4`, PK, auto-increment via `site_id_seq` & tidak dapat diubah), `site_code` (`varchar(20)`, unique), `site_name` (`varchar(100)`), `site_title` (`varchar(150)`, nullable), `site_address` (`varchar(500)`, nullable), `site_phone` (`varchar(30)`, nullable), `site_email` (`varchar(100)`, nullable), `sitetype_id` (`int2`, `NOT NULL`, FK ke `sitetype.sitetype_id`), `sitegrade_id` (`int2`, `NOT NULL`, FK ke `sitegrade.sitegrade_id`), `updated_at` (`timestamp`), `sync_version` (`int8`, default `1`), `is_active` (`bool`).
    - `site_unit`: `site_id` (`int4`, FK ke `site.site_id`), `unit_id` (`int4`, FK ke `unit.unit_id`), dengan `PRIMARY KEY (site_id, unit_id)`.
    - `site_brand`: `site_id` (`int4`, FK ke `site.site_id`), `brand_id` (`int4`, FK ke `brand.brand_id`), dengan `PRIMARY KEY (site_id, brand_id)`.
    - **Rule Cakupan Unit & Brand pada Site (`site`):**
      1. **Multi-Unit (`site_unit`):** 1 `site` wajib memiliki minimal 1 `unit` dan dapat memiliki **lebih dari 1 `unit`** (relasi *many-to-many*: 1 site/department store dapat menaungi beberapa unit bisnis sekaligus, dan 1 unit dapat hadir di banyak site).
      2. **Multi-Brand & Fallback Otomatis (`site_brand`):** 1 `site` dapat memilih banyak `brand` spesifik di `site_brand` dengan syarat setiap `brand.unit_id` **wajib termasuk** dalam `site_unit` site tersebut.
      3. **Aturan Brand Dikosongkan (*Include All Brands in Selected Units*):** Apabila `site_brand` untuk suatu `site_id` **dikosongkan** (tidak ada baris di `site_brand`), maka site tersebut secara otomatis **mencakup seluruh `brand`** yang berada di dalam seluruh `unit` terpilih pada `site_unit` site tersebut:
         ```sql
         -- Query resolusi Effective Brands pada suatu Site:
         SELECT b.*
         FROM brand b
         WHERE (
             EXISTS (SELECT 1 FROM site_brand sb WHERE sb.site_id = :siteId)
             AND EXISTS (SELECT 1 FROM site_brand sb WHERE sb.site_id = :siteId AND sb.brand_id = b.brand_id)
         ) OR (
             NOT EXISTS (SELECT 1 FROM site_brand sb WHERE sb.site_id = :siteId)
             AND EXISTS (SELECT 1 FROM site_unit su WHERE su.site_id = :siteId AND su.unit_id = b.unit_id)
         );
         ```
11. **`role`**
    - `role_id` (`int2`, PK), `role_code` (`varchar(20)`, unique — `'ADMIN'`, `'SUPERVISOR'`, `'CASHIER'`, `'PARTNER'`, `'MANAGER'`), `role_name` (`varchar(50)`).
12. **`user`, `user_unit`, & `user_site`**
    - `user`: `user_id` (`int8`, PK, auto-increment via `user_id_seq` & tidak dapat diubah), `username` (`varchar(50)`, unique), `full_name` (`varchar(100)`), `email` (`varchar(100)`, nullable, unique case-insensitive bila diisi), `role_id` (`int2`, FK ke `role`), `partner_id` (`int4`, nullable, FK ke `partner.partner_id`), `password_hash` (`varchar(255)`, nullable, khusus `pos-admin`), `pin_hash` (`varchar(255)`, nullable, untuk kasir/supervisor di `pos-desktop`), `last_login_at` (`timestamp`, nullable, waktu login terakhir), `created_at` (`timestamp`), `updated_at` (`timestamp`), `sync_version` (`int8`, default `1`), `is_active` (`bool`).
    - `user_unit`: `user_id` (`int8`, FK ke `user.user_id`), `unit_id` (`int4`, FK ke `unit.unit_id`), dengan `PRIMARY KEY (user_id, unit_id)`.
    - `user_site`: `user_id` (`int8`, FK ke `user.user_id`), `site_id` (`int4`, FK ke `site.site_id`), dengan `PRIMARY KEY (user_id, site_id)`.
    - **Rule:**
      1. 1 `user` dapat mengelola **lebih dari 1 `unit`** (`user_unit`) dan **lebih dari 1 `site` / site** (`user_site`).
      2. Apabila role user adalah `'PARTNER'`, maka `partner_id` **wajib diisi**; apabila role bukan `'PARTNER'`, maka `partner_id` **tidak boleh diisi (`NULL`)**.
13. **`promoitem`, `promoitem_brand`, `promoitem_site`, `promoitem_target`, & `promoitem_tier` (Promo Item / Barang)**
    *(Dipisahkan penamaannya dengan prefix `promoitem` agar berdampingan bersih dengan `promopayment` untuk promo pembayaran/kartu)*
    - `promoitem`: `promoitem_id` (`int8`, PK), `promoitem_code` (`varchar(30)`, unique), `promoitem_name` (`varchar(100)`), `promoitem_type` (`varchar(30)` — `'ITEM_DISC'`, `'TX_DISC'`, `'BUY_X_GET_Y'`, `'BUNDLE'`), `unit_id` (`int4`, `NULL`, FK ke `unit.unit_id` — kosong/`NULL` berarti berlaku untuk semua unit), `partner_id` (`int4`, `NULL`, FK ke `partner.partner_id`), `start_at` (`timestamp`), `end_at` (`timestamp`), `priority` (`int4`, default `100`), `is_combinable` (`bool`, default `false`), `min_tx_amount` (`decimal(15, 2)`, default `0`), `item_match_mode` (`varchar(20)`, default `'MIX_MATCH'` — `'MIX_MATCH'` untuk bebas pilih/campur dari *member pool* atau `'ALL_REQUIRED'` untuk wajib semua komponen), `trigger_qty` (`decimal(12, 3)`, default `1.000` — total kuota syarat item `TRIGGER` gabungan pada mode `MIX_MATCH`), `reward_qty` (`decimal(12, 3)`, default `0.000` — total kuota hadiah/tebus item `REWARD` per paket; `0` jika promo tanpa item reward terpisah), `discount_type` (`varchar(15)` — `'NONE'`, `'RATE'`, `'VALUE'`, `'FREE_ITEM'`, `'SPECIAL_PRICE'`, `'BUNDLE_PRICE'`), `discount_value` (`decimal(15, 2)`), `bundle_price` (`decimal(15, 2)`, nullable — harga jual paket tetap apabila `promoitem_type = 'BUNDLE'` dan `discount_type = 'BUNDLE_PRICE'`), `max_discount_amount` (`decimal(15, 2)`, nullable), `valid_days` (`varchar(20)`, nullable), `valid_time_from` (`time`, nullable), `valid_time_to` (`time`, nullable), `sync_version` (`int8`), `is_active` (`bool`).
    - `promoitem_brand`: `promoitem_id` (`int8`, FK ke `promoitem`), `brand_id` (`int4`, FK ke `brand`), PK `(promoitem_id, brand_id)`. 1 `promoitem` dapat memilih **lebih dari 1 `brand`** (kosong = berlaku untuk seluruh brand yang masuk dalam irisan `unit_id` dan `partner_id` promo tersebut).
    - `promoitem_site`: `promoitem_id` (`int8`, FK ke `promoitem`), `site_id` (`int4`, FK ke `site`), PK `(promoitem_id, site_id)`. Hanya boleh berisi `site` yang memenuhi cakupan unit/brand promo tersebut (kosong = berlaku di seluruh site yang memenuhi cakupan).
    - `promoitem_target`: `promoitem_target_id` (`int8`, PK), `promoitem_id` (`int8`, FK ke `promoitem`), `target_type` (`varchar(20)` — `'UNIT'`, `'BRAND'`, `'CATEGORY'`, `'SKU'`), `target_code` (`varchar(100)`), `min_qty` (`decimal(12, 3)`), `item_role` (`varchar(15)` — `'TRIGGER'`, `'REWARD'`).
    - `promoitem_tier`: `promoitem_tier_id` (`int8`, PK), `promoitem_id` (`int8`, FK ke `promoitem`), `min_qty` (`decimal(12, 3)`), `customer_tier` (`varchar(30)`), `discount_type` (`varchar(15)`), `discount_value` (`decimal(15, 2)`).
    - **Rule Cakupan Promo Item terhadap Unit, Partner, Multi-Brand & Jadwal:**
      1. `promoitem.unit_id` bersifat opsional: jika diisi, promo dibatasi pada 1 unit tersebut; jika `NULL`, promo berlaku lintas **semua unit**.
      2. Jika `promoitem.partner_id IS NOT NULL`, maka promo **hanya berlaku untuk SKU milik partner tersebut** (`sku.partner_id = promoitem.partner_id`).
      3. Jika `promoitem_brand` memiliki baris untuk `promoitem_id` tersebut, maka promo hanya berlaku untuk **daftar brand terpilih** (dan setiap brand terpilih wajib berada di dalam irisan `unit_id` dan `partner_id` promo tersebut); jika `promoitem_brand` kosong, promo berlaku untuk seluruh brand pada irisan tersebut.
      4. Status jadwal aktif (`schedule_status`) dihitung dari `start_at` dan `end_at` terhadap waktu saat ini: `RUNNING` (`start_at <= now <= end_at`), `PENDING` (`start_at > now`), dan `FINISH` (`end_at < now`), dengan urutan tampil `RUNNING -> PENDING -> FINISH`.
14. **`audit_log`**
    - `audit_id` (`int8`, PK, TSID 64-bit), `site_id` (`int4`), `terminal_id` (`int2`), `user_id` (`int8`, FK ke `user`), `action` (`varchar(50)`), `entity_name` (`varchar(50)`), `entity_id` (`varchar(50)`), `reason` (`varchar(255)`, nullable), `created_at` (`timestamp`).
15. **`salesperson`**
    - `salesperson_id` (`int8`, PK, auto-increment via `salesperson_id_seq`), `salesperson_code` (`varchar(30)`, unique), `salesperson_name` (`varchar(100)`), `site_id` (`int4`, FK ke `site`), `partner_id` (`int4`, nullable, FK ke `partner.partner_id` — opsional), `updated_at` (`timestamp`), `sync_version` (`int8`, default `1`), `is_active` (`bool`).
16. **`siteevent`**
    - `siteevent_id` (`int8`, PK), `site_id` (`int4`, FK ke `site`), `event_code` (`varchar(30)`, unique), `event_name` (`varchar(100)`), `start_at` (`timestamp`), `end_at` (`timestamp`), `is_active` (`bool`).
17. **`sku_barcode`**
    - `barcode_id` (`int8`, PK), `sku_id` (`int8`, FK ke `sku`), `brand_id` (`int4`, nullable), `barcode` (`varchar(100)`), `is_primary` (`bool`, default `false`), `sync_version` (`int8`, default `1`), `is_active` (`bool`, default `true`), dengan `UNIQUE (brand_id, barcode)`.
    - Satu `sku` dapat memiliki lebih dari satu `barcode` untuk keperluan scan di `pos-desktop`.
18. **`terminal_status`**
    - `terminal_id` (`int2`, PK & FK ke `terminal`), `last_seen_at` (`timestamp`, nullable), `last_sync_at` (`timestamp`, nullable), `pos_version` (`varchar(16)`, nullable).
    - Menyimpan status heartbeat & sinkronisasi terakhir per terminal (dianggap **ONLINE** jika `last_seen_at` masih dalam rentang threshold, misalnya `<= 5 menit`).

### Catatan Teknis & Immutability Transaksi
1. **Append-Only & Immutable:**
   - Tabel `sales_tx`, `sales_tx_item`, dan `sales_tx_payment` bersifat **immutable** (hanya `INSERT` dan `SELECT`, dilarang `UPDATE` maupun `DELETE`).
   - Pasang trigger `BEFORE UPDATE OR DELETE` di PostgreSQL maupun Firebird untuk menolak setiap percobaan perubahan atau penghapusan data.
2. **Void & Return sebagai Transaksi Baru:**
   - Pembatalan (`VOID`) atau pengembalian (`RETURN`) tidak mengubah baris transaksi asli, melainkan membuat **baris baru** di `sales_tx` dengan nominal pembalik/negatif dan `ref_tx_id` mengarah ke `tx_id` transaksi asli.
3. **Pemisahan Draft (`sales_tx_hold`) & Antrean Sync (`tx_sync_outbox`):**
   - Transaksi `HOLD` (parkir struk) disimpan di tabel draft lokal terpisah (`sales_tx_hold` di Firebird) dan tidak masuk ke `sales_tx` sebelum final.
   - Status antrean upload ke `pos-api` disimpan di tabel terpisah (`tx_sync_outbox` di Firebird) agar `sales_tx` tidak pernah di-`UPDATE` saat status sync berubah.
4. **Idempotency & Format TSID (`int8`):**
   - `tx_id`, `tx_item_id`, dan `tx_payment_id` menggunakan **TSID 64-bit (`int8`)** dengan alokasi `41 bit timestamp + 12 bit nodeId + 10 bit sequence`, yang mendukung maksimal **4.096 terminal** (`nodeId` `0`–`4095`) dan hingga `1.024` transaksi per milidetik per terminal.
   - `pos-api` wajib mengecek `tx_id` sebelum menyimpan. Jika `tx_id` sudah ada di PostgreSQL, kembalikan respons sukses (*idempotent*) tanpa membuat baris duplikat.
5. **Format Penomoran Struk (`tx_number`):**
   - `tx_number` di-generate di `pos-desktop` dengan format `{SITE_CODE}-{TERMINAL_CODE}-{YYMMDD}-{SEQ}` (contoh: `JKT01-T05-261217-000001`).
   - `SEQ` menggunakan 6 digit zero-padded (`000001` s/d `999999`) berdasarkan counter lokal terminal di Firebird dan di-reset ke `000001` setiap berganti hari.
