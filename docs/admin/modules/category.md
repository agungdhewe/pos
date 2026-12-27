# Modul: Category (`category`)

> **Status:** Rancangan (*Design Only* — belum diimplementasikan di kode/migrasi).

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master kategori produk yang bernaung di bawah tepat 1 `group` (relasi **1 Group : Banyak Category**), dirujuk oleh `sku.ctg_id` dan `promoitem_target` (`target_type = 'CATEGORY'`).
- **Endpoint API (rancangan):** `GET /api/admin/categories`, `GET /api/admin/categories/{id}`, `POST /api/admin/categories`, `DELETE /api/admin/categories/{id}` (`CategoryController`).
- **Tampilan UI (rancangan):** `static/views/menus/category.html` & `static/js/menus/category.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `ctg` (PK `ctg_id` bertipe `int4` / `INTEGER`).
- **Struktur Kolom:**
  | Kolom | Tipe | Wajib / Nullable | Keterangan |
  | :--- | :--- | :--- | :--- |
  | `ctg_id` | `int4` (`INTEGER`) | `NOT NULL` (PK) | Primary key via sequence `ctg_id_seq` / `GREATEST(nextval('ctg_id_seq'), COALESCE(MAX(ctg_id)+1, 1))`. |
  | `ctg_code` | `VARCHAR(10)` | `NOT NULL`, `UNIQUE` | Kode unik kategori, mis. `SEPATU`, `TAS`, `PAKAIAN`. |
  | `ctg_name` | `VARCHAR(60)` | `NOT NULL` `UNIQUE`| Nama kategori. |
  | `ctg_descr` | `VARCHAR(255)` | `NULL` | Deskripsi / keterangan tambahan kategori. |
  | `gro_id` | `int4` (`INTEGER`) | `NOT NULL` (FK) | Referensi ke `gro.gro_id` (**1 Group punya banyak Category**). |
  | `is_active` | `BOOLEAN` | `NOT NULL`, default `TRUE` | Status aktif/nonaktif kategori. |
- **Relasi & Foreign Key:**
  - `ctg.gro_id -> gro.gro_id` (`ON DELETE RESTRICT`).
  - Direferensikan oleh `sku.ctg_id` dan `promoitem_target` (`target_type = 'CATEGORY'`).
- **Aturan DB:** Wajib menyertakan `COMMENT ON TABLE ctg` dan `COMMENT ON COLUMN` saat migrasi Flyway dibuat.

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` saat create bila `null`).
- Gunakan `is_active = false` untuk menonaktifkan kategori yang sudah memiliki histori transaksi/`sku`.

---

## 4. Aturan Bisnis & Validasi
- `ctg_code` wajib non-blank, di-trim & di-uppercase, maks. `10` karakter, unik (`409 Conflict` bila duplikat).
- `ctg_name` wajib non-blank, di-trim, maks. `60` karakter, unik (`409 Conflict` bila duplikat).
- `ctg_descr` opsional (string kosong disimpan sebagai `null`), maks. `255` karakter.
- `gro_id` **wajib diisi** dan harus merujuk ke baris `gro` yang valid (`400 Bad Request` / `404` bila tidak ditemukan).
- Filter list mendukung pencarian `q` (`ctg_code`/`ctg_name`), `groId`, dan `isActive`.
- Detail `GET /api/admin/categories/{id}` menampilkan info `gro` induk dan ringkasan jumlah SKU terkait (opsional).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/categories/{id}`).
- `404 Not Found` jika `ctg_id` tidak ditemukan.
- `409 Conflict` jika masih direferensikan oleh `sku.ctg_id` atau `promoitem_target` (arahkan untuk menonaktifkan lewat `is_active = false`).

---

## 6. Pengingat & Catatan Teknis
- Menggantikan pembacaan `SELECT DISTINCT orictg FROM sku` di `PromoController.getTargetOptions()` dengan query ke master `ctg` (`WHERE is_active = TRUE`, lengkap dengan info `gro_id` / `gro_name`).
- Frontend wajib mengikuti pola modular ES6+ (`static/views/menus/category.html` & `static/js/menus/category.js`) tanpa markup HTML inline di JS.

---

## 7. Audit Trail
- Pencatatan mutasi (create/update/delete/nonaktif) ke `audit_log` disarankan ditambahkan mengikuti standar Fase 2 `pos-admin`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** **Eksklusif role `ADMIN`** — seluruh endpoint (`GET`, `POST`, `DELETE`) dan menu `role_menu` (`category`) hanya dapat dibuka dan diakses oleh `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")` pada level class controller).
- **Cakupan Data:** Global (seluruh master category).
