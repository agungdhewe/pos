# Modul: Metode Pembayaran (`paymentmethod`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master metode pembayaran yang didukung sistem (Tunai/CASH, EDC/Kartu, QRIS, Voucher, dll.).
- **Endpoint API:** `GET /api/admin/payment-methods`, `GET /api/admin/payment-methods/{id}`, `POST /api/admin/payment-methods`, `DELETE /api/admin/payment-methods/{id}` (`PaymentMethodController`).
- **Tampilan UI:** `static/views/menus/paymentmethod.html` & `static/js/menus/paymentmethod.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `paymentmethod` (`paymentmethod_id` `SMALLINT` PK via `GREATEST(nextval('paymentmethod_id_seq')::smallint, MAX(paymentmethod_id)+1)`, `paymentmethod_code` unique maks. 20, `paymentmethod_name` maks. 100, `is_active`).
  - **Kolom baru (`V9`):**
    - `is_cash` (`BOOLEAN NOT NULL DEFAULT FALSE`) — penanda resmi pembayaran Tunai (menggantikan *hardcode* `paymentmethod_id = 1` / `UPPER(paymentmethod_code) = 'CASH'`).
    - `allow_split_default` (`BOOLEAN NOT NULL DEFAULT TRUE`) — izin default *split payment* saat tidak ada `promopayment` yang aktif.
    - `requires_bin` (`BOOLEAN NOT NULL DEFAULT FALSE`) — penanda bagi kasir untuk meminta input 4–8 digit BIN kartu (dapat diaktifkan bila memiliki relasi `paymentmethod_binset`).
- **Relasi & Foreign Key:**
  - **Tabel relasi `paymentmethod_binset` (`V9`):** `(paymentmethod_id SMALLINT, binset_id SMALLINT)`, `PRIMARY KEY (paymentmethod_id, binset_id)` — **1 payment method dapat memiliki lebih dari 1 `binset`**.
  - Direferensikan oleh `promopayment.paymentmethod_id` dan `sales_tx_payment.paymentmethod_id`.
  - Relasi `device.paymentmethod_id` sudah **dihapus** (`V9`, lihat [device.md](device.md)).

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).

---

## 4. Aturan Bisnis & Validasi
- `paymentmethodCode` (di-trim dan di-uppercase, maks. 20) dan `paymentmethodName` (maks. 100) wajib diisi (`400 Bad Request`).
- Update membutuhkan `paymentmethodId` yang valid (`404`).
- Duplikasi `paymentmethod_code` mengembalikan `409 Conflict`.
- `GET /api/admin/payment-methods/{id}` menampilkan daftar **`binset` yang terpasang** (`paymentmethod_binset`), **`promopayment` terkait**, serta agregasi transaksi (`txstatus_id = 1`).
- **Guard pelepasan `binset`:** saat melepas `binset_id` dari `paymentmethod_binset`, ditolak `409 Conflict` bila ada `bin_number` di dalamnya yang sedang dirujuk oleh `promopayment_exclude_bin` pada `promopayment` aktif milik `paymentmethod_id` tersebut.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/payment-methods/{id}`).
- `404` jika tidak ada; `409 Conflict` jika sudah dipakai oleh `sales_tx_payment` atau `promopayment` *(rancangan baru)*.

---

## 6. Pengingat & Catatan Teknis
- Pembayaran Tunai saat ini masih diidentifikasi dengan `paymentmethod_id = 1` atau `UPPER(paymentmethod_code) = 'CASH'` pada perhitungan rekonsiliasi shift; rancangan ke depan menggunakan flag `is_cash`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** Global.
