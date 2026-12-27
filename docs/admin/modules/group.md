# Modul: Group (`group`)

> **Status:** Rancangan (*Design Only* — belum diimplementasikan di kode/migrasi).

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master grup produk tingkat atas (mis. `APPAREL`, `FOOTWEAR`, `BAGS`, `BEAUTY`) yang mengelompokkan banyak `category` (relasi **1 Group : Banyak Category**) serta dirujuk oleh `sku.gro_id` dan `promoitem_target` (`target_type = 'GROUP'`).
- **Endpoint API (rancangan):** `GET /api/admin/groups`, `GET /api/admin/groups/{id}`, `POST /api/admin/groups`, `DELETE /api/admin/groups/{id}` (`GroupController`).
- **Tampilan UI (rancangan):** `static/views/menus/group.html` & `static/js/menus/group.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `gro` (PK `gro_id` bertipe `int4` / `INTEGER`).
- **Struktur Kolom:**
  | Kolom | Tipe | Wajib / Nullable | Keterangan |
  | :--- | :--- | :--- | :--- |
  | `gro_id` | `int4` (`INTEGER`) | `NOT NULL` (PK) | Primary key via sequence `gro_id_seq` / `GREATEST(nextval('gro_id_seq'), COALESCE(MAX(gro_id)+1, 1))`. |
  | `gro_name` | `VARCHAR(60)` | `NOT NULL`, `UNIQUE` | Nama grup produk, mis. `APPAREL`, `BAGS`, `FOOTWEAR`. |
  | `gro_descr` | `VARCHAR(255)` | `NULL` | Deskripsi / keterangan tambahan grup. |
- **Relasi & Foreign Key:**
  - **1 Group memiliki banyak Category:** `ctg.gro_id -> gro.gro_id` (`ON DELETE RESTRICT`).
  - Direferensikan oleh `sku.gro_id` dan `promoitem_target` (`target_type = 'GROUP'`).
- **Aturan DB:** Wajib menyertakan `COMMENT ON TABLE gro` dan `COMMENT ON COLUMN` saat migrasi Flyway dibuat.

---

## 3. Status & Siklus Hidup
- Sesuai spesifikasi awal, tabel `gro` tidak memiliki kolom status `is_active`. *(Bila kelak dibutuhkan penonaktifan tanpa hapus, dapat ditambahkan `is_active BOOLEAN NOT NULL DEFAULT TRUE`.)*

---

## 4. Aturan Bisnis & Validasi
- `gro_name` wajib non-blank, di-trim, maks. `60` karakter; unik *case-insensitive* disarankan melalui unique index `LOWER(gro_name)` (`409 Conflict` bila duplikat).
- `gro_descr` opsional (string kosong disimpan sebagai `null`), maks. `255` karakter.
- Update membutuhkan `gro_id` yang valid (`404 Not Found` bila tidak ada).
- Detail `GET /api/admin/groups/{id}` menampilkan daftar `ctg` yang tergabung di dalam grup tersebut beserta jumlah SKU terkait (opsional).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/groups/{id}`).
- `404 Not Found` jika `gro_id` tidak ditemukan.
- `409 Conflict` jika masih memiliki `ctg` (`ON DELETE RESTRICT`), masih direferensikan oleh `sku.gro_id`, atau dipakai pada `promoitem_target`.

---

## 6. Pengingat & Catatan Teknis
- Menggunakan nama tabel fisik `gro` untuk menghindari bentrok *reserved keyword* SQL `GROUP` di PostgreSQL dan Firebird.
- Menggantikan pembacaan `SELECT DISTINCT origro FROM sku` di `PromoController.getTargetOptions()` dengan query ke master `gro`.
- Frontend wajib mengikuti pola modular ES6+ (`static/views/menus/group.html` & `static/js/menus/group.js`) tanpa markup HTML inline di JS.

---

## 7. Audit Trail
- Pencatatan mutasi (create/update/delete) ke `audit_log` disarankan ditambahkan mengikuti standar Fase 2 `pos-admin`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** **Eksklusif role `ADMIN`** — seluruh endpoint (`GET`, `POST`, `DELETE`) dan menu `role_menu` (`group`) hanya dapat dibuka dan diakses oleh `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")` pada level class controller).
- **Cakupan Data:** Global (seluruh master group).
