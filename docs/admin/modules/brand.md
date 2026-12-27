# Modul: Brand (`brand`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master Brand yang bernaung di bawah 1 Unit Bisnis, termasuk status kepemilikan reguler vs konsinyasi (`partner_id`).
- **Endpoint API:** `GET /api/admin/brands`, `GET /api/admin/brands/{id}`, `POST /api/admin/brands`, `PUT /api/admin/brands/{id}`, `DELETE /api/admin/brands/{id}` (`BrandController`).
- **Tampilan UI:** `static/views/menus/brand.html` & `static/js/menus/brand.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `brand` (`brand_id` PK, `brand_code` max `30`, `brand_name` max `100`, `unit_id`, `is_consignment`, `partner_id`, `is_active`).
- **Relasi & Foreign Key:**
  - `brand.unit_id -> unit.unit_id` (wajib 1 Unit).
  - `brand.partner_id -> partner.partner_id` (opsional, khusus konsinyasi).
  - Direferensikan oleh `sku.brand_id`, `site_brand`, dan `promoitem_target` (`target_type = 'BRAND'`).
- **Aturan field & constraint:** `brand_id` baru pada `POST` dibuat dengan `COALESCE(MAX(brand_id), 100) + 1`.

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).
- `is_consignment` (`boolean`, default `false`).

---

## 4. Aturan Bisnis & Validasi
- `POST`: `brandCode` (maks. 30), `brandName` (maks. 100), dan `unitId` wajib diisi (`400 Bad Request`).
- **Aturan Konsinyasi (`POST` & `PUT`):**
  - Jika `isConsignment = true`, `partnerId` **wajib diisi** (`400`).
  - Jika `isConsignment = false`, `partnerId` **wajib `null`** (`400`).
- **Perubahan `unitId` saat update (`POST`):**
  - Ditolak `409 Conflict` apabila brand sudah dipakai pada `promoitem_target` (`target_type = 'BRAND'`) untuk promo yang memiliki `promoitem.unit_id IS NOT NULL` berbeda dari `newUnitId`, atau pada `site_brand` untuk site yang tidak memiliki `newUnitId` di `site_unit`.
- **Cakupan Site Efektif (`total_sites` & detail `sites`):**
  - Site dianggap menjual brand ini jika `(site punya site_brand untuk brand ini DAN brand.unit_id ada di site_unit)` ATAU `(site tidak punya site_brand sama sekali DAN brand.unit_id ada di site_unit)`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/brands/{id}`).
- Sebelum menghapus, controller mengecek `SELECT COUNT(*) FROM sku WHERE brand_id = ?`; jika `> 0`, ditolak `409 Conflict`.
- `404` jika tidak ditemukan; `409 Conflict` bila masih terikat `site_brand`.

---

## 6. Pengingat & Catatan Teknis
- `PUT /api/admin/brands/{id}` melakukan `UPDATE` langsung tanpa validasi panjang field maupun pengecekan dependensi perubahan `unitId` seperti pada `POST` — pertahankan konsistensi bila menyentuh endpoint `PUT`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST`, `PUT`, `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data (`resolveUserBrandScope`):**
  - Pada `GET` list, paged, dan `findById`: jika `"user".partner_id` terisi, memfilter `b.partner_id = ?` (`403` pada `findById` jika tidak cocok); jika `user_unit` terisi, memfilter `b.unit_id IN (...)` (`403` pada `findById` jika tidak cocok).
