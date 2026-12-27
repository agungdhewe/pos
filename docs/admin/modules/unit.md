# Modul: Unit Bisnis (`unit`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master Unit Bisnis sebagai pengelompokan tingkat atas bagi Brand, Site, Promo, dan hak akses pengguna.
- **Endpoint API:** `GET /api/admin/units`, `GET /api/admin/units/{id}`, `POST /api/admin/units`, `DELETE /api/admin/units/{id}` (`UnitController`).
- **Tampilan UI:** `static/views/menus/unit.html` & `static/js/menus/unit.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `unit` (`unit_id` PK, `unit_code` unique, `unit_name`, `description`, `is_active`, `updated_at`, `sync_version`).
- **Relasi & Foreign Key:**
  - Induk dari `brand.unit_id` dan `promoitem.unit_id`.
  - Terhubung M:N dengan `site` via `site_unit` dan dengan `"user"` via `user_unit`.
- **Aturan field & constraint:**
  - `unitCode` dan `unitName` wajib diisi (di-trim); `unitName` maksimal `90` karakter; `description` kosong disimpan sebagai `null`.
  - ID baru saat insert: `COALESCE(MAX(unit_id), 0) + 1`, disimpan dengan `ON CONFLICT (unit_id) DO UPDATE`.

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).
- `sync_version` naik (`MAX(sync_version) + 1`) dan `updated_at` diset `CURRENT_TIMESTAMP` pada setiap simpan.

---

## 4. Aturan Bisnis & Validasi
- Duplikasi `unit_code` mengembalikan `409 Conflict`.
- `GET /api/admin/units/{id}` menampilkan detail relasi `brands` dan `sites`; untuk tiap site, `all_unit_brands` bernilai `true` bila `site_brand` kosong pada site tersebut (otomatis mencakup semua brand milik unit).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/units/{id}`).
- `404 Not Found` jika `unit_id` tidak ada; `409 Conflict` jika masih direferensikan oleh `brand`, `site_unit`, atau `promoitem`.

---

## 6. Pengingat & Catatan Teknis
- Perubahan `unit` menaikkan `sync_version` untuk kebutuhan sinkronisasi master.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** `GET` belum menerapkan filter otomatis berdasarkan `user_unit`.
