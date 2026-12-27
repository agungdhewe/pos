# Modul: Master SKU & Barcode (`sku`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master data produk (SKU), harga jual default, diskon langsung item, status konsinyasi, status pajak, dan daftar barcode per SKU.
- **Endpoint API:** `GET /api/admin/skus`, `GET /api/admin/skus/brands`, `POST /api/admin/skus`, `DELETE /api/admin/skus/{id}`, `GET /api/admin/skus/{id}/barcodes`, `POST /api/admin/skus/{id}/barcodes`, `PUT /api/admin/skus/{id}/barcodes/{barcodeId}/primary`, `DELETE /api/admin/skus/{id}/barcodes/{barcodeId}` (`SkuController`).
- **Tampilan UI:** `static/views/menus/sku.html` & `static/js/menus/sku.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `sku` (`SkuEntity`, PK `sku_id`), `sku_barcode` (`SkuBarcodeEntity`, PK `barcode_id`).
- **Relasi & Foreign Key:**
  - `sku.brand_id -> brand.brand_id` (melalui `brand.unit_id` terhubung ke `unit`)
  - `sku.partner_id -> partner.partner_id`
  - `sku_barcode.sku_id -> sku.sku_id`, `sku_barcode.brand_id` disalin dari `sku.brand_id`
  - Direferensikan oleh `sku_branch_price` dan `sales_tx_item`.
- **Aturan field & constraint:**
  - `UNIQUE (brand_id, sku_code)` (kode SKU unik per Brand).
  - `skuCode`, `skuName`, dan `brandId` wajib diisi saat simpan.

---

## 3. Status & Siklus Hidup
- `sku_isdisabled` (`boolean`, default `false` saat simpan bila `null`; `true` berarti nonaktif dan tidak boleh ditransaksikan di POS).
- `is_taxable` (`boolean`, default `true` saat simpan bila `null`).
- `is_consignment` (`boolean`, default `false`).
- `sku_barcode.is_active` (`boolean`, default `true`) dan `sku_barcode.is_primary` (`boolean`).
- `sync_version` pada `sku` dan `sku_barcode` dinaikkan menggunakan `GREATEST(nextval('sku_sync_version_seq'), MAX(sync_version)+1)`.

---

## 4. Aturan Bisnis & Validasi
- **Aturan Konsinyasi:**
  - Jika `isConsignment = true`, `partnerId` **wajib diisi** (`400 Bad Request`).
  - Jika `isConsignment = false`, `partnerId` **wajib `null`** (`400`).
- **Validasi Diskon Item:**
  - `disctype` (di-uppercase, default `"NONE"`) harus `"NONE"`, `"VALUE"`, atau `"RATE"`.
  - `"NONE"` memaksa `discvalue = 0`; `discvalue < 0` ditolak; `"RATE"` dengan `discvalue > 100` ditolak (`400`).
- **Aturan Barcode:**
  - `barcode` wajib non-blank.
  - Menandai satu barcode sebagai `isPrimary = true` otomatis mereset `is_primary = FALSE` pada barcode lain di `sku_id` yang sama.
- Pelanggaran constraint unik/FK mengembalikan `409 Conflict`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hapus SKU (`DELETE /api/admin/skus/{id}`):** mengecek `SELECT COUNT(*) FROM sales_tx_item WHERE sku_id = ?`. Jika `> 0`, ditolak `409 Conflict` (arahkan untuk menonaktifkan lewat `sku_isdisabled = true`). Jika `0`, menghapus `sku_barcode` dan `sku_branch_price` terkait lalu menghapus `sku`.
- **Hapus Barcode (`DELETE /api/admin/skus/{id}/barcodes/{barcodeId}`):** Hard delete langsung pada `sku_barcode` (`404` bila tidak ditemukan).

---

## 6. Pengingat & Catatan Teknis
- `sellprice`, `disctype`, dan `discvalue` di `sku` adalah harga pusat; override per site disimpan di `sku_branch_price` (`site-price`).

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:**
  - Baca (`GET`): seluruh role `/api/admin/**`.
  - Tulis/Hapus (`POST`, `PUT`, `DELETE`): `@PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")`.
- **Cakupan Data (`resolveUserSkuScope`):**
  - `GET /api/admin/skus` memfilter `s.partner_id = ?` jika user memiliki `partner_id`, dan `b.unit_id IN (...)` jika memiliki `user_unit`.
  - Mutasi barcode (`POST`/`PUT`/`DELETE`) memeriksa kesesuaian `scope.partnerId()` dengan `sku.partnerId` (`403 Forbidden` jika tidak cocok).
  - Catatan: `GET /{id}/barcodes` dan `POST /` / `DELETE /{id}` belum menerapkan pemeriksaan scope `partnerId`/`unitId` yang sama secara penuh.
