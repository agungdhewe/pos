# Modul: Season (`season`)

> **Status:** Rancangan (*Design Only* — belum diimplementasikan di kode/migrasi).

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master musim/koleksi (*season*) produk (khususnya kebutuhan retail Fashion & Department Store) yang dirujuk oleh `sku.sea_id` dan `promoitem_target` (`target_type = 'SEASON'`).
- **Endpoint API (rancangan):** `GET /api/admin/seasons`, `GET /api/admin/seasons/{id}`, `POST /api/admin/seasons`, `DELETE /api/admin/seasons/{id}` (`SeasonController`).
- **Tampilan UI (rancangan):** `static/views/menus/season.html` & `static/js/menus/season.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `sea` (PK `sea_id` bertipe `int2` / `SMALLINT`).
- **Struktur Kolom:**
  | Kolom | Tipe | Wajib / Nullable | Keterangan |
  | :--- | :--- | :--- | :--- |
  | `sea_id` | `int2` (`SMALLINT`) | `NOT NULL` (PK) | Kode numerik **3 digit**: 2 digit akhir `sea_year` + 1 digit grup (`1` = `SS`, `2` = `FW`). Contoh: `251` (`SS25`), `252` (`FW25`). |
  | `sea_code` | `VARCHAR(4)` | `NOT NULL`, `UNIQUE` | Kode singkat season, mis. `SS25`, `FW25`. |
  | `sea_name` | `VARCHAR(30)` | `NOT NULL` `UNIQUE`| Nama lengkap season, mis. `Spring Summer 2025`, `Fall Winter 2025`. |
  | `sea_year` | `int2` (`SMALLINT`) | `NOT NULL` | Tahun koleksi 4 digit, mis. `2025`. |
  | `seagroup` | `VARCHAR(2)` | `NOT NULL` | Grup musim: `'SS'` (*Spring Summer*) atau `'FW'` (*Fall Winter*). |
  | `is_active` | `BOOLEAN` | `NOT NULL`, default `TRUE` | Status aktif/nonaktif season. |
- **Relasi & Foreign Key:** Direferensikan oleh `sku.sea_id` (dan dapat dipakai oleh `promoitem_target` saat `target_type = 'SEASON'`).
- **Aturan DB (`CHECK` & `COMMENT`):**
  - `CHECK (sea_id BETWEEN 100 AND 999)` *(atau `10`–`999` jika mendukung tahun `< 2010`)*; standar operasional 3 digit untuk tahun `2010`–`2099`.
  - `CHECK (seagroup IN ('SS', 'FW'))`.
  - Wajib menyertakan `COMMENT ON TABLE sea` dan `COMMENT ON COLUMN` saat migrasi Flyway dibuat.

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` saat create bila `null`).
- Jika season sudah selesai atau tidak dipakai untuk koleksi baru, nonaktifkan lewat `is_active = false` agar histori `sku` dan transaksi tetap utuh.

---

## 4. Aturan Bisnis & Validasi
- **Derivasi / Konsistensi `sea_id`, `sea_code`, `sea_year`, dan `seagroup`:**
  - `seagroup` wajib di-uppercase dan hanya boleh bernilai `'SS'` atau `'FW'` (`400 Bad Request`).
  - `sea_year` wajib berupa tahun 4 digit yang valid (mis. `2000`–`2099`, `400`).
  - Aturan **3 digit `sea_id`**:
    - `SS` → digit akhir `1`: `((sea_year % 100) * 10) + 1` (contoh: `2025` + `SS` = `251`).
    - `FW` → digit akhir `2`: `((sea_year % 100) * 10) + 2` (contoh: `2025` + `FW` = `252`).
  - `sea_code` (di-uppercase, maks. `4` karakter) konsisten dengan pola `seagroup + 2 digit akhir sea_year` (mis. `SS25`, `FW25`).
  - Backend wajib memvalidasi kesesuaian `sea_id` dan `sea_code` terhadap kombinasi `sea_year` & `seagroup` (atau meng-generate otomatis saat create).
- `sea_name` wajib non-blank, di-trim, maks. `30` karakter.
- Duplikasi `sea_id` atau `sea_code` mengembalikan `409 Conflict`; update `sea_id` yang tidak ditemukan mengembalikan `404 Not Found`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/seasons/{id}`).
- `404 Not Found` jika `sea_id` tidak ditemukan.
- `409 Conflict` jika masih direferensikan oleh `sku.sea_id` atau `promoitem_target` (arahkan untuk menonaktifkan lewat `is_active = false`).

---

## 6. Pengingat & Catatan Teknis
- Menggantikan pembacaan `SELECT DISTINCT sea_id FROM sku` di `PromoController.getTargetOptions()` dengan query ke master `sea` (`WHERE is_active = TRUE ORDER BY sea_id DESC`) agar UI promo menampilkan kode & nama season yang jelas.
- Pastikan migrasi Firebird (`shared-db/firebird/init_local.sql`) juga diselaraskan bila informasi season diperlukan offline di `pos-desktop`.
- Frontend wajib mengikuti pola modular ES6+ (`static/views/menus/season.html` & `static/js/menus/season.js`) tanpa markup HTML inline di JS.

---

## 7. Audit Trail
- Pencatatan mutasi (create/update/delete/nonaktif) ke `audit_log` disarankan ditambahkan mengikuti standar Fase 2 `pos-admin`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** **Eksklusif role `ADMIN`** — seluruh endpoint (`GET`, `POST`, `DELETE`) dan menu `role_menu` (`season`) hanya dapat dibuka dan diakses oleh `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")` pada level class controller).
- **Cakupan Data:** Global (seluruh master season).
