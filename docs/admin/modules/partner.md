# Modul: Partner Konsinyasi (`partner`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola data principal / supplier konsinyasi yang memiliki brand, SKU konsinyasi, SPG partner, dan akun portal partner.
- **Endpoint API:** `GET /api/admin/partners`, `GET /api/admin/partners/options`, `GET /api/admin/partners/{id}`, `POST /api/admin/partners`, `DELETE /api/admin/partners/{id}` (`PartnerController`).
- **Tampilan UI:** `static/views/menus/partner.html` & `static/js/menus/partner.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `partner` (`partner_id` PK via `GREATEST(nextval('partner_id_seq')::integer, MAX(partner_id)+1)`, `partner_name`, `is_active`).
- **Relasi & Foreign Key:** Direferensikan oleh `brand.partner_id`, `sku.partner_id`, `promoitem.partner_id`, `salesperson.partner_id`, dan `"user".partner_id`.
- **Aturan field & constraint:** `partnerName` wajib diisi (di-trim, maksimal `255` karakter), unik (`partner_name`).

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).

---

## 4. Aturan Bisnis & Validasi
- Update membutuhkan `partnerId` yang valid (`404 Not Found` bila tidak ditemukan).
- Duplikasi `partner_name` mengembalikan `409 Conflict`.
- Filter list mendukung pencarian `q` (`partner_name`) dan `isActive`.
- `GET /api/admin/partners/{id}` mengagregasi jumlah `activeSkus` (`NOT sku_isdisabled`) serta daftar `brands`, `users`, dan `salespersons` terkait.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/partners/{id}`).
- `404 Not Found` jika tidak ada; `409 Conflict` jika masih direferensikan oleh `brand`, `sku`, `promoitem`, `salesperson`, atau `"user"`.

---

## 6. Pengingat & Catatan Teknis
- Endpoint `/api/admin/partners/options` digunakan untuk dropdown pilihan partner di modul `brand`, `sku`, `promoitem`, `user`, dan `salesperson`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** `GET` belum menerapkan filter otomatis berdasarkan `partner_id` pemanggil.
