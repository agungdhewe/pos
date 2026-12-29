# Modul: Transaksi Penjualan (`sales`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Menampilkan daftar dan detail struk transaksi penjualan yang masuk dari mesin kasir (`pos-desktop` → `pos-api` → PostgreSQL).
- **Endpoint API:** `GET /api/admin/sales`, `GET /api/admin/sales/{txId}` (`SalesController`).
- **Tampilan UI:** `static/views/menus/sales.html` & `static/js/menus/sales.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `sales_tx` (header, PK `tx_id` TSID 64-bit), `sales_tx_item` (detail item snapshot), `sales_tx_payment` (detail pembayaran / split payment).
  - **Kolom snapshot pada `sales_tx_payment` (`V9`, terkait [promopayment.md](promopayment.md)):** `bin_prefix VARCHAR(8) NULL` (tanpa pernah menyimpan nomor kartu penuh / PAN), `promopayment_id BIGINT NULL` (FK -> `promopayment`), `payment_discount_amount DECIMAL(15,2) NOT NULL DEFAULT 0` untuk rekonsiliasi klaim Bank/Brand/Partner.
- **Relasi & Foreign Key:** `site`, `terminal`, `txstatus`, `"user"` (`cashier_id`), `partner` (snapshot di `sales_tx_item.partner_id`), `paymentmethod`, `device` (independen dari `paymentmethod`, lihat [device.md](device.md)), dan `promopayment`.

---

## 3. Status & Siklus Hidup
- `txstatus_id` / `txstatus_code`: mis. `1 = COMPLETED/PAID`, `2 = VOID`, `3 = RETURN`.
- Data transaksi bersifat **immutable** di `pos-admin` (hanya baca).

---

## 4. Aturan Bisnis & Validasi
- Filter pencarian: `siteId`, `txstatusId`, `dateFrom`, `dateTo` (rentang `[dateFrom 00:00, dateTo+1 00:00)`), dan kata kunci.
- `GET /api/admin/sales` (non-paginasi) dibatasi maksimal `200` baris.
- `GET /api/admin/sales/{txId}` mengembalikan header transaksi, daftar `items` (lengkap dengan snapshot harga/diskon asli vs final dan `partner`), serta daftar `payments`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Tidak ada endpoint delete/edit (transaksi bersifat *immutable*; pembatalan dilakukan lewat transaksi `VOID`/`RETURN` di `pos-desktop`).

---

## 6. Pengingat & Catatan Teknis
- Snapshot `orisellprice`, `oridisctype`, `oridiscvalue`, `partner_id`, dan `is_taxable` pada `sales_tx_item` menjaga histori struk tidak berubah meski master `sku` diedit.

---

## 7. Audit Trail
- Belum menulis ke `audit_log` dari `SalesController` (audit void/retur dicatat saat transaksi dibuat di kasir).

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** Mewarisi aturan `/api/admin/**` (`ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, `CASHIER`).
- **Cakupan Data (`resolveAllowedSiteIds` & `partner_id`):**
  - Jika user memiliki entri `user_site`, `GET /` dan `GET /?page` memfilter `st.site_id IN (...)`, dan `GET /{txId}` menolak dengan `403 Forbidden` jika `sales_tx.site_id` di luar site yang diizinkan.
  - **Aturan Wajib Role `PARTNER` (`partner_id IS NOT NULL`):**
    - `GET /` dan `GET /?page` wajib memfilter `EXISTS (SELECT 1 FROM sales_tx_item i WHERE i.tx_id = st.tx_id AND i.partner_id = ?)`.
    - `GET /{txId}` wajib menolak `403 Forbidden` bila transaksi tidak memuat item milik `partner_id` pemanggil.
    - Pada **struk campur** (berisi item milik beberapa partner / *owned*), response detail untuk `PARTNER` **hanya menampilkan baris `items` milik `partner_id`-nya sendiri** beserta **subtotal item miliknya** — tidak boleh membocorkan item partner lain maupun `net_amount` global struk.
