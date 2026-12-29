# QA Checklist: Sales, Shift, Dashboard & Laporan

- **Acuan Spesifikasi:** [sales.md](../modules/sales.md), [shift.md](../modules/shift.md), [dashboard.md](../modules/dashboard.md), [report.md](../modules/report.md)
- **Prasyarat:** Tersedia data transaksi `COMPLETED`, `VOID`, `RETURN`, shift `OPEN`/`CLOSED`, dan minimal 1 transaksi menggunakan `promopayment` (memiliki `bin_prefix`, `promopayment_id`, `payment_discount_amount`).

---

## 1. Transaksi Penjualan (`sales`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `SLS-01` | Filter & paginasi sales | `ADMIN` / `SUPERVISOR` | Filter berdasarkan `siteId`, `txstatusId`, rentang tanggal, & keyword | Hasil sesuai filter dan batas halaman akurat | ` ` | |
| `SLS-02` | Detail struk & snapshot payment | `ADMIN` | Buka detail transaksi dengan `promopayment` | Header, `items` (harga/diskon asli vs final), dan `payments` (termasuk `bin_prefix`, `promopayment`, `payment_discount_amount`) tampil benar | ` ` | |
| `SLS-03` | Cakupan `user_site` | `SUPERVISOR` dengan `user_site` terbatas | Akses list & detail `txId` di luar sitenya | List terfilter; akses detail luar site → `403 Forbidden` | ` ` | |
| `SLS-04` | Immutability transaksi | `ADMIN` | Verifikasi tidak ada aksi edit/hapus di UI/API | Hanya read-only | ` ` | |

---

## 2. Shift Kasir (`shift`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `SHF-01` | List & filter shift | `ADMIN` / `SUPERVISOR` | Filter per `siteId`, `terminalId`, status, & tanggal | Menampilkan data shift sesuai filter | ` ` | |
| `SHF-02` | Kalkulasi selisih kas (*variance*) | `ADMIN` | Buka detail shift yang sudah `CLOSED` | `variance = closingCash - (openingCash + cashSales)` akurat | ` ` | |
| `SHF-03` | Cakupan `user_site` | `SUPERVISOR` dengan `user_site` terbatas | Akses detail `shiftId` di luar sitenya | Ditolak `403 Forbidden` | ` ` | |

---

## 3. Laporan & Export CSV (`report`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `RPT-01` | Summary hanya menghitung `COMPLETED` | `ADMIN` | Bandingkan `GET /api/admin/reports/summary` dengan data `VOID`/`RETURN` | `bySite`, `byCashier`, `byPaymentMethod`, dan total shift hanya menghitung `txstatus_id = 1` | ` ` | |
| `RPT-02` | Export CSV menyertakan semua status | `ADMIN` | Download `sales-report.csv` pada rentang yang memiliki `VOID`/`RETURN` | File UTF-8 RFC-4180 valid; memuat status `COMPLETED`, `VOID`, dan `RETURN` | ` ` | |
| `RPT-03` | Data isolasi `PARTNER` | `PARTNER A` | Lihat `security-rbac.md` (`SEC-12`, `SEC-13`) | Tervalidasi tidak membocorkan data toko/partner lain | ` ` | |

---

## 4. Dashboard (`dashboard`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `DSH-01` | Tampilan sesuai role | `ADMIN`, `MANAGER`, `SUPERVISOR`, `PARTNER` | Login tiap role & cek halaman Dashboard | KPI/widget menyesuaikan role & cakupan data user | ` ` | |
| `DSH-02` | Shortcut sesuai `allowedMenus` | Role dengan menu terbatas | Cek tombol/link pintasan pada Dashboard | Tidak menampilkan tautan ke menu yang tidak diizinkan pada `role_menu` | ` ` | |

---

## 5. Catatan Temuan / Defect
| Defect ID | Referensi Test ID | Ringkasan Masalah | Severity | Status |
| :--- | :--- | :--- | :---: | :---: |
| | | | | |
