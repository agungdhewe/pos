# Modul: Metode Pembayaran (`paymentmethod`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master metode pembayaran yang didukung sistem (Tunai/CASH, EDC/Kartu, QRIS, Voucher, dll.).
- **Endpoint API:** `GET /api/admin/payment-methods`, `GET /api/admin/payment-methods/{id}`, `POST /api/admin/payment-methods`, `DELETE /api/admin/payment-methods/{id}` (`PaymentMethodController`).
- **Tampilan UI:** `static/views/menus/paymentmethod.html` & `static/js/menus/paymentmethod.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `paymentmethod` (`paymentmethod_id` `SMALLINT` PK via `GREATEST(nextval('paymentmethod_id_seq')::smallint, MAX(paymentmethod_id)+1)`, `paymentmethod_code` unique maks. 20, `paymentmethod_name` maks. 100, `is_active`).
- **Relasi & Foreign Key:** Direferensikan oleh `device.paymentmethod_id` dan `sales_tx_payment.paymentmethod_id`.

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).

---

## 4. Aturan Bisnis & Validasi
- `paymentmethodCode` (di-trim dan di-uppercase, maks. 20) dan `paymentmethodName` (maks. 100) wajib diisi (`400 Bad Request`).
- Update membutuhkan `paymentmethodId` yang valid (`404`).
- Duplikasi `paymentmethod_code` mengembalikan `409 Conflict`.
- `GET /api/admin/payment-methods/{id}` menampilkan daftar `device` terkait beserta sitenya serta agregasi transaksi (`txstatus_id = 1`).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/payment-methods/{id}`).
- `404` jika tidak ada; `409 Conflict` jika sudah dipakai oleh `device` atau `sales_tx_payment`.

---

## 6. Pengingat & Catatan Teknis
- Pembayaran Tunai diidentifikasi dengan `paymentmethod_id = 1` atau `UPPER(paymentmethod_code) = 'CASH'` pada perhitungan rekonsiliasi shift.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** Global.
