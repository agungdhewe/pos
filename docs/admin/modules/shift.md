# Modul: Shift Kasir & Rekonsiliasi (`shift`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Memantau daftar shift kasir, status buka/tutup shift, serta rincian rekonsiliasi kas (*expected cash* vs *closing cash* dan *variance*).
- **Endpoint API:** `GET /api/admin/shifts`, `GET /api/admin/shifts/{shiftId}` (`ShiftController`).
- **Tampilan UI:** `static/views/menus/shift.html` & `static/js/menus/shift.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `shift` (PK `shift_id` TSID 64-bit, `opening_cash`, `closing_cash`, `opened_at`, `closed_at`, `shift_status`).
- **Relasi & Foreign Key:** `site`, `terminal`, `"user"` (`cashier_id`), diagregasi dengan `sales_tx` (`txstatus_id = 1`) dan `sales_tx_payment` + `paymentmethod`.

---

## 3. Status & Siklus Hidup
- `shift_status`: `'OPEN'` (shift sedang berjalan) atau `'CLOSED'` (shift sudah ditutup); filter mendukung `UPPER(sh.shift_status) = UPPER(?)`.

---

## 4. Aturan Bisnis & Validasi
- **Identifikasi Penjualan Tunai:** `st.txstatus_id = 1 AND (UPPER(pm.paymentmethod_code) = 'CASH' OR p.paymentmethod_id = 1)`.
- **Formula Rekonsiliasi:**
  - `expectedCash = openingCash + cashSales`
  - `variance = closingCash != null ? closingCash - expectedCash : null`
  - `nonCashSales = totalSales - cashSales` (pada detail `GET /{shiftId}`)
- `GET /api/admin/shifts/{shiftId}` juga mengembalikan `paymentBreakdown` (`txstatus_id = 1`) dan hingga `100` transaksi (`sales_tx`) dalam shift tersebut.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Read-only di `pos-admin` (shift dibuka/ditutup di `pos-desktop` dan disinkronkan via `pos-api`).

---

## 6. Pengingat & Catatan Teknis
- Perhatikan perbedaan kecil dengan `ReportController`: `ShiftController` mencocokkan tunai dengan `paymentmethod_code = 'CASH'` **atau** `paymentmethod_id = 1`, sedangkan `ReportController` hanya memakai `paymentmethod_id = 1`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log` dari `ShiftController`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** Mewarisi aturan `/api/admin/**` (`ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, `CASHIER`).
- **Cakupan Data (`resolveAllowedSiteIds`):** Jika user memiliki entri `user_site`, list/paged memfilter `sh.site_id IN (...)` dan detail `GET /{shiftId}` mengembalikan `403 Forbidden` jika di luar site yang diizinkan. Belum memfilter `cashier_id` atau `partner_id`.
