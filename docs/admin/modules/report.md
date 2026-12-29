# Modul: Laporan & Export (`report`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Menyajikan ringkasan laporan penjualan (per site, per kasir, per metode pembayaran, rekap shift) dan fitur export CSV transaksi penjualan.
- **Endpoint API:** `GET /api/admin/reports/summary`, `GET /api/admin/reports/sales/export` (`ReportController`).
- **Tampilan UI:** `static/views/menus/report.html` & `static/js/menus/report.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel yang diagregasi:** `sales_tx`, `site`, `"user"`, `sales_tx_payment`, `paymentmethod`, `terminal`, `txstatus`, `shift`.

---

## 3. Status & Siklus Hidup
- `GET /summary`: seluruh agregasi `bySite`, `byCashier`, `byPaymentMethod`, dan agregasi penjualan/tunai pada rekap shift hanya menghitung transaksi berstatus `st.txstatus_id = 1` (`COMPLETED/PAID`).
- `GET /sales/export`: mengekspor seluruh transaksi pada rentang tanggal beserta kolom `status` (`txstatus_code`), termasuk `VOID` dan `RETURN`.

---

## 4. Aturan Bisnis & Validasi
- Rekap shift pada `GET /summary` dibatasi maksimal `50` baris dengan formula `variance = closingCash - (openingCash + cashSales)`, di mana `cashSales` dihitung dari `st.txstatus_id = 1 AND p.paymentmethod_id = 1`.
- `GET /sales/export` menghasilkan file UTF-8 `sales-report.csv` dengan format *quoting* standar RFC-4180.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Read-only (`GET` saja).

---

## 6. Pengingat & Catatan Teknis
- Target Fase 2 yang masih tersisa: laporan lanjutan (mis. laporan konsinyasi/partner, margin, export PDF/Excel bila diperlukan) dan penerapan data scope per role/site/partner di backend laporan.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** Mewarisi aturan `/api/admin/**` (`ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, `CASHIER`).
- **Cakupan Data (`resolveUserScope` — `partner_id` & `user_site`):**
  - **Aturan Wajib Role `PARTNER` (`partner_id IS NOT NULL`):**
    - `GET /summary`: seluruh agregasi penjualan (`bySite`, dll.) **wajib dihitung dari `sales_tx_item` dengan `WHERE i.partner_id = ?`** (dan `st.txstatus_id = 1`). Seksi internal toko (**`byCashier`**, **`byPaymentMethod`**, dan **`shifts`**) wajib dikosongkan / disembunyikan untuk role `PARTNER`.
    - `GET /sales/export`: hanya mengekspor baris/agregasi milik `partner_id` pemanggil (subtotal item miliknya, bukan omzet global struk campur).
  - Untuk role internal non-`PARTNER`, filter `user_site` / `user_unit` tetap diterapkan sesuai cakupan user pemanggil.
