# Modul: Pelanggan (`customer`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola data pelanggan/member beserta ringkasan riwayat transaksi belanja pelanggan.
- **Endpoint API:** `GET /api/admin/customers`, `GET /api/admin/customers/{id}`, `POST /api/admin/customers`, `DELETE /api/admin/customers/{id}` (`CustomerController`).
- **Tampilan UI:** `static/views/menus/customer.html` & `static/js/menus/customer.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `customer` (`customer_id` PK via `customer_id_seq`, `customer_code` maks. 30, `customer_name` maks. 100, `gender`, `phone` maks. 30, `email` maks. 100, `is_active`).
- **Relasi & Foreign Key:** Direferensikan oleh `sales_tx.customer_id` (`NULL` untuk transaksi *walk-in*).

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).

---

## 4. Aturan Bisnis & Validasi
- `customerCode` (maks. 30) dan `customerName` (maks. 100) wajib diisi (`400 Bad Request`).
- `gender` opsional; jika diisi wajib `"M"` atau `"F"` (di-uppercase).
- `email` opsional (maks. 100); jika diisi wajib cocok pola `^[^@\s]+@[^@\s]+\.[^@\s]+$`.
- Duplikasi kode/unique constraint mengembalikan `409 Conflict`.
- List mengagregasi `total_tx_count` dan `total_sales_amount` dari `sales_tx` berstatus `txstatus_id = 1`; detail `GET /{id}` menampilkan hingga 20 transaksi terbaru.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/customers/{id}`).
- `404` jika tidak ditemukan; `409 Conflict` jika sudah memiliki histori `sales_tx` (arahkan untuk menonaktifkan via `is_active = false`).

---

## 6. Pengingat & Catatan Teknis
- Belum ada kolom `sync_version` di tabel `customer` pada controller ini.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** Global (tidak ada filter per site/partner).
