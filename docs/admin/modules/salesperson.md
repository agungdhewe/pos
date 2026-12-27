# Modul: Salesperson / SPG (`salesperson`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola data SPG / Salesperson per site (`site`), baik SPG internal maupun SPG milik Partner konsinyasi.
- **Endpoint API:** `GET /api/admin/salespersons`, `GET /api/admin/salespersons/{id}`, `POST /api/admin/salespersons`, `DELETE /api/admin/salespersons/{id}` (`SalespersonController`).
- **Tampilan UI:** `static/views/menus/salesperson.html` & `static/js/menus/salesperson.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `salesperson` (`salesperson_id` PK via `salesperson_id_seq`, `salesperson_code`, `salesperson_name`, `site_id`, `partner_id`, `updated_at`, `sync_version`, `is_active`).
- **Relasi & Foreign Key:**
  - `salesperson.site_id -> site.site_id` (wajib)
  - `salesperson.partner_id -> partner.partner_id` (opsional; `null` = SPG internal, terisi = SPG partner konsinyasi)
  - Direferensikan oleh `sales_tx.salesperson_id`.

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).
- `sync_version` dinaikkan (`COALESCE(MAX(sync_version), 0) + 1`) setiap simpan.

---

## 4. Aturan Bisnis & Validasi
- `salespersonCode`, `salespersonName`, dan `siteId` wajib diisi (`400 Bad Request`); `partnerId` opsional.
- Pelanggaran unique/FK mengembalikan `409 Conflict`.
- Response diperkaya dengan daftar `units` dari `site_unit` site terkait serta agregasi penjualan `sales_tx` (`txstatus_id = 1`).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/salespersons/{id}`).
- `404` jika tidak ditemukan; `409 Conflict` jika sudah pernah direferensikan di `sales_tx` (nonaktifkan via `is_active = false`).

---

## 6. Pengingat & Catatan Teknis
- Perubahan `salesperson` menaikkan `sync_version` untuk sinkronisasi ke mesin kasir.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data (`resolveUserSalespersonScope`):**
  - `GET /` dan `GET /?page` memfilter `sp.partner_id = ?` (`partner_id`), `sp.site_id IN (...)` (`user_site`), dan `site_unit` (`user_unit`).
  - Catatan: `GET /{id}` belum menerapkan filter scope tersebut.
