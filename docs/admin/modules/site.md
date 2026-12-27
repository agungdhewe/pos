# Modul: Site (`site`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master Site/Toko beserta tipe, grade, kontak, unit bisnis yang beroperasi (`site_unit`), dan pembatasan brand (`site_brand`).
- **Endpoint API:** `GET /api/admin/sites`, `GET /api/admin/sites/{id}`, `POST /api/admin/sites`, `DELETE /api/admin/sites/{id}` (`SiteController`).
- **Tampilan UI:** `static/views/menus/site.html` & `static/js/menus/site.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `site` (`SiteEntity`, PK `site_id` via `GREATEST(nextval('site_id_seq')::int, MAX(site_id)+1)`).
- **Relasi & Foreign Key:**
  - `site.sitetype_id -> sitetype.sitetype_id` (wajib)
  - `site.sitegrade_id -> sitegrade.sitegrade_id` (wajib)
  - `site_unit (site_id, unit_id)` & `site_brand (site_id, brand_id)`
  - Direferensikan oleh `terminal`, `device`, `salesperson`, `sales_tx`, `shift`, `sku_branch_price`, `promoitem_site`, `user_site`, `audit_log`.
- **Aturan field & constraint:**
  - `siteCode` dan `siteName` wajib; `site_code` unik.
  - Opsional (trim ke `null`): `siteTitle` (maks. 150), `siteAddress` (maks. 500), `sitePhone` (maks. 30), `siteEmail` (maks. 100, regex `^[^@\s]+@[^@\s]+\.[^@\s]+$`).

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).
- `updated_at` diisi `LocalDateTime.now()` dan `sync_version` dinaikkan (`MAX(sync_version) + 1`) setiap simpan.

---

## 4. Aturan Bisnis & Validasi
- `sitetypeId` dan `sitegradeId` wajib diisi (`400 Bad Request`).
- `unitIds`: **minimal 1 Unit wajib dipilih** (`400`).
- `brandIds` (opsional): setiap `brandId` harus ada di tabel `brand` dan `brand.unit_id` **harus termasuk** dalam `unitIds` yang dikirim (`400` jika tidak sesuai).
- **Mode Cakupan Brand (`allUnitBrands`):**
  - Jika `site_brand` kosong (`explicitBrands.isEmpty()`), `allUnitBrands = true` → site otomatis menjual seluruh brand milik unit-unit di `site_unit`.
  - Jika `site_brand` terisi, hanya brand terdaftar di `site_brand` yang berlaku efektif.
- Simpan mengganti relasi `site_brand` dan `site_unit` secara transaksional.
- Filter list mendukung `q` (`site_code`/`site_name`), `unitId`, `brandId`, `sitetypeId`, `sitegradeId`, `isActive`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/sites/{id}` via `siteRepository.deleteById` + `flush()`).
- Jika masih direferensikan oleh `terminal`, `salesperson`, atau transaksi (`sales_tx`), ditolak dengan `409 Conflict`.

---

## 6. Pengingat & Catatan Teknis
- Perubahan data site menaikkan `sync_version` untuk sinkronisasi ke `pos-desktop`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** `GET` belum menerapkan filter otomatis berdasarkan `user_site` / `user_unit` pemanggil.
