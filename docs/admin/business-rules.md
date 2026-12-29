# Business Rules — `pos-admin` (Back-Office Enterprise POS)

Dokumen ini adalah *business rules* lintas modul pada **`pos-admin`**. Untuk detail per modul, lihat masing-masing dokumen di `docs/admin/modules/<nama-modul>.md`.

---

## 1. Arsitektur Keamanan, Autentikasi & RBAC

1. **Autentikasi & Session Web:**
   - Menggunakan Spring Security `formLogin` (`/login.html` -> `POST /login`) dengan `BCryptPasswordEncoder` dan `csrf` dinonaktifkan.
   - Hanya user dengan `is_active = TRUE` dan role dengan `allow_web_login = TRUE` yang dapat login ke web admin.
   - Saat login berhasil, `"user".last_login_at` diperbarui otomatis ke `CURRENT_TIMESTAMP`.
   - Session timeout adalah **30 menit**; backend penyimpanan session dikendalikan oleh `SPRING_SESSION_STORE_TYPE` (`redis` default, atau `none` untuk in-memory).
   - `StartupDependencyCheck` menerapkan prinsip *fail-fast* saat startup: aplikasi berhenti jika koneksi PostgreSQL atau Redis (saat aktif) gagal.
2. **Role & Otorisasi Endpoint:**
   - Seluruh endpoint `/api/admin/**` mensyaratkan salah satu role: `ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, `MANAGER-UNIT` *(rancangan)*, `CASHIER`.
   - Role bawaan di tabel `role`: `1=ADMIN`, `2=SUPERVISOR`, `3=CASHIER` (`allow_web_login=FALSE`), `4=PARTNER`, `5=MANAGER` (analitik & approval promo lintas/semua unit `unit_id IS NULL`), `6=MANAGER-UNIT` *(rancangan)* (approval promo per unit sesuai `user_unit`, `allow_web_login=TRUE`, `allow_view_item_cost=TRUE`).
   - Operasi tulis (`POST`, `PUT`, `DELETE`) pada hampir semua modul dibatasi `@PreAuthorize("hasRole('ADMIN')")`, kecuali **`SkuController`** dan **`PromoController`** yang mengizinkan `ADMIN` dan `PARTNER` (serta `MANAGER` / `MANAGER-UNIT` untuk aksi approval promo pada rancangan workflow `promoitem`).
   - Hak akses menu sidebar (`role_menu`) dan visibilitas harga pokok (`allow_view_item_cost`) dikembalikan oleh `GET /api/admin/me` untuk filtering UI; hak akses `ADMIN` bersifat permanen dan tidak dapat diubah via API.
3. **Cakupan Data (*Data Scope*) per User:**
   - Data scope pengguna ditentukan oleh `"user".partner_id`, tabel `user_unit`, dan tabel `user_site`.
   - **Pembatasan aktual di controller:**
     - `DashboardController`: memfilter metrik untuk `PARTNER` (`partner_id`), `SUPERVISOR` & `MANAGER` (`user_site`, *fallback* ke semua jika kosong), `CASHIER` (`user_id`).
     - `BrandController`, `SkuController`, `PromoController`: memfilter `partner_id` dan `user_unit` pada pembacaan (`GET`); `SkuController` juga memeriksa `partner_id` pada mutasi barcode.
     - `SalespersonController`: memfilter `partner_id`, `user_site`, dan `user_unit` pada list/paged `GET`.
     - `DeviceController`, `SalesController`, `ShiftController`: memfilter `user_site` pada pembacaan `GET`.
     - Modul master lainnya & `ReportController`: belum menerapkan filter scope otomatis di backend `GET`.

---

## 2. Hierarki Organisasi, Site & Konsinyasi

1. **Hierarki Bisnis:**
   - `Unit` (Unit Bisnis) → `Brand` (`brand.unit_id` wajib merujuk ke 1 `unit`).
   - `Site` (Site) wajib memiliki minimal **1 Unit** di `site_unit`, serta `sitetype_id` dan `sitegrade_id`.
2. **Aturan Cakupan Brand di Site (`site_unit` & `site_brand`):**
   - **Mode Otomatis (`site_brand` kosong):** site otomatis menjual seluruh brand milik unit-unit yang terdaftar pada `site_unit`.
   - **Mode Spesifik (`site_brand` terisi):** site hanya menjual brand yang didaftarkan di `site_brand`, dan setiap brand di `site_brand` **wajib** berasal dari unit yang ada di `site_unit` site tersebut.
3. **Aturan Barang Konsinyasi (`is_consignment` & `partner_id`):**
   - Berlaku konsisten di `brand`, `sku`, dan `"user"` (role `PARTNER`):
     - Jika `is_consignment = TRUE` (atau role `PARTNER`), **`partner_id` wajib diisi**.
     - Jika `is_consignment = FALSE` (atau role bukan `PARTNER`), **`partner_id` wajib `NULL`**.
   - Pada `sales_tx_item`, `partner_id` disimpan sebagai **snapshot** saat transaksi untuk memisahkan omzet reguler vs konsinyasi meskipun master `sku` berubah di kemudian hari.

---

## 3. Master Produk, Harga, Diskon & Promo

1. **SKU & Barcode:**
   - `sku_code` unik per `brand_id` (`UNIQUE (brand_id, sku_code)`).
   - Satu `sku` dapat memiliki banyak `sku_barcode`; menandai satu barcode sebagai `is_primary = TRUE` otomatis mereset barcode lain pada SKU yang sama menjadi `FALSE`.
2. **Harga Pusat vs Harga Site:**
   - `sku.sellprice`, `sku.disctype`, dan `sku.discvalue` adalah harga/diskon default pusat.
   - `sku_branch_price` menyimpan override harga per `(site_id, sku_id, effective_from)` untuk periode site tertentu.
3. **Validasi Diskon (`NONE` / `VALUE` / `RATE`):**
   - Nilai `disctype` yang valid untuk SKU adalah `'NONE'`, `'VALUE'` (nominal Rp), atau `'RATE'` (%).
   - Jika `'NONE'`, `discvalue` dipaksa `0`; `discvalue` tidak boleh `< 0`; jika `'RATE'`, `discvalue` maksimal `100`.
4. **Promo (`promoitem`):**
   - Mendukung `ITEM_DISC`, `TX_DISC`, `BUY_X_GET_Y` (GWP/PWP), dan `BUNDLE` (`BUNDLE_PRICE` / `VALUE` / `RATE`).
   - Siklus jadwal dihitung dinamis: `RUNNING` (`start_at <= now <= end_at`), `PENDING` (`start_at > now`), `FINISH` (`end_at < now`).
   - Target item (`promoitem_target`) adalah **satu pintu** untuk seluruh aturan item (`BRAND`, `GROUP`, `CATEGORY`, `SEASON`, `PRODUCT`, `SKU` dengan role `TRIGGER` / `REWARD` / `EXCLUDE`), tanpa tabel duplikat `promoitem_brand` maupun `target_type = 'UNIT'`; `unit_id` dan `partner_id` di header `promoitem` digunakan untuk kepemilikan & routing approval.
   - **Rancangan Workflow Request & Approval:** menggunakan status `DRAFT` → `REQUESTED` (`is_requested = TRUE`, requestor terkunci) → `APPROVED` (`is_approved = TRUE`, layak sinkronisasi) / `RETURNED` / `REJECTED`, validasi lead time `H-n` (`promo.min_lead_days`), serta approval oleh `MANAGER-UNIT` (`unit_id IS NOT NULL`) atau `MANAGER` (`unit_id IS NULL`).

---

## 4. Transaksi, Shift, Perangkat & Pembayaran

1. **Immutability Transaksi:**
   - `sales_tx`, `sales_tx_item`, `sales_tx_payment`, dan `shift` bersifat **read-only** di `pos-admin` (dibuat di `pos-desktop` dan masuk melalui `pos-api`).
   - `txstatus_id = 1` (`COMPLETED` / `PAID`) digunakan sebagai dasar perhitungan omzet di Dashboard, Shift, Report, dan agregasi master.
2. **Rekonsiliasi Shift:**
   - `expectedCash = openingCash + cashSales` (penjualan tunai berstatus `txstatus_id = 1`).
   - `variance = closingCash - expectedCash` (bernilai `null` jika shift masih `OPEN`).
3. **Terminal & Perangkat:**
   - `terminal_id` dibatasi `0`–`4095` di level skema DB (dipakai sebagai `nodeId` TSID 64-bit).
   - Status koneksi terminal dihitung dari `terminal_status.last_seen_at` (`Online` jika `<= 5 menit`, selain itu `Offline`).
   - `device` terhubung ke 1 `site` dan 1 `paymentmethod`; `binset` menyimpan daftar nomor BIN kartu (4–8 digit angka, minimal 1 BIN per binset).

---

## 5. Kebijakan Penghapusan, `sync_version` & Audit Trail

1. **Kebijakan Penghapusan:**
   - Mayoritas master menggunakan **Hard Delete** yang dilindungi oleh pengecekan dependensi / constraint FK PostgreSQL (`409 Conflict` jika sudah dipakai di transaksi atau tabel anak, disertai saran menonaktifkan lewat `is_active = false` atau `sku_isdisabled = true`).
   - Penghapusan dengan cascade otomatis ke tabel anak berlaku pada: `user` (`user_unit`, `user_site`), `sku` (`sku_barcode`, `sku_branch_price` jika belum pernah ditransaksikan), `binset` (`bin`), dan `promoitem` (`promoitem_site`, `promoitem_target`, `promoitem_tier`, `promoitem_payment`, `promoitem_channel` jika belum dipakai di transaksi).
2. **Propagasi `sync_version`:**
   - Setiap mutasi pada `unit`, `site`, `user`, `salesperson`, `sku`, `sku_barcode`, `sku_branch_price`, dan `promoitem` menaikkan `sync_version` agar `pos-api` dapat melakukan *delta sync* ke `pos-desktop`.
3. **Audit Trail (`audit_log`):**
   - Saat ini `pos-admin` hanya menyediakan pembacaan `audit_log` (`AuditLogController` & `DashboardController`) dan **belum** menulis log audit dari endpoint mutasi admin (masih menjadi target implementasi Fase 2).

---

## 6. Standar Visual & Interaksi UI (`pos-admin`)

Berlaku lintas modul untuk seluruh halaman daftar (*grid*) dan modal di `pos-admin`:

1. **Grid (Tabel Data):**
   - **Tanpa kolom aksi:** tombol Edit/Hapus/aksi workflow tidak ditampilkan di dalam baris grid.
   - Pembukaan detail dilakukan lewat hyperlink `grid-view-link` pada kolom nama/judul utama (warna aksen jelas, tanpa garis bawah saat normal dan bergaris bawah saat *hover*); opsional dukung klik baris (*row click*).
2. **Dialog View (Detail):**
   - Tombol **Edit** dan seluruh aksi workflow (mis. **Approve**, **Return**, **Reject**) ditempatkan di **bawah tengah** footer dialog dengan `gap` dan `flex-wrap`.
   - Visibilitas tombol mengikuti **status data** dan **hak akses (RBAC)** user; jika tidak ada tombol aksi sama sekali (mis. modul *read-only* seperti `sales`, `shift`, `audit_log`), **footer disembunyikan**.
   - **Hierarki visual tombol:** **Approve** (*success*), **Edit** (*primary/secondary*), **Return** (*warning / outline*), **Reject** (*danger / outline*).
   - Aksi **Return** dan **Reject** wajib menyediakan input alasan/catatan (konfirmasi) untuk kebutuhan *audit trail*.
   - **Tidak ada tombol Close di bawah kanan** — penutupan menggunakan **ikon silang (`×`) kanan atas**, tombol keyboard **`Esc`**, atau klik area luar (*backdrop*).
3. **Dialog Edit (Tambah / Ubah Data):**
   - Menekan **Edit** dari dialog View **mengganti** modal aktif (tidak menumpuk dua modal).
   - **Tombol Hapus** (`#crudDeleteBtn`) berada di **kiri bawah** footer dialog dengan gaya *danger*, wajib melalui dialog konfirmasi sebelum eksekusi, dan **disembunyikan** pada mode **Tambah Baru (*Create*)** maupun saat user tidak memiliki hak akses hapus.
   - Tombol **Batal** dan **Simpan** tetap berada di **kanan bawah** footer dialog.
   - **Alur Simpan:** nonaktifkan tombol Simpan (dengan indikator proses `"Menyimpan..."`) → eksekusi simpan → tunggu **refresh grid** selesai → tutup dialog dan kembali ke grid. Jika simpan gagal (`400`/`409`/error jaringan), dialog **tetap terbuka**, tombol Simpan diaktifkan kembali, dan pesan error ditampilkan.
   - **Alur Batal / Tutup:** tombol **Batal** dan **`Esc`** kembali ke **dialog View** (pada mode *Create* yang belum memiliki View, langsung kembali ke grid), sedangkan ikon silang (**`×`**) langsung menutup dialog dan kembali ke **grid**.
   - Klik *backdrop* **tidak** boleh menutup dialog Edit secara otomatis jika form sedang diubah (*dirty*). Saat form *dirty*, tampilkan konfirmasi ringan (*"Buang perubahan?"*) sebelum meninggalkan Edit lewat **Batal**, **`Esc`**, maupun **`×`**.
4. **Ukuran & Transisi Dialog View ↔ Edit** *(diimplementasikan 2026-12-29)*:
   - Dialog View (`#skuDetailModal`) dan Dialog Edit (`#crudModal`, `#rolePermModal`) menggunakan ukuran seragam mengikuti ukuran terbesar: lebar `min(1320px, 95vw)` dan tinggi `min(88dvh, 930px)` saat tidak di-*resize* manual atau di-*maximize*.
   - Perpindahan dari Dialog View ke Dialog Edit mengganti modal aktif **tanpa kedipan *backdrop***, menggunakan animasi *expand-from-trigger* (dialog Edit membesar dari posisi tombol Edit; menghormati `prefers-reduced-motion`).
5. **Panel Filter *Collapsible* (Desktop & Mobile)** *(diimplementasikan 2026-12-29)*:
   - Panel filter menu (`#filterBarCollapse`) bersifat *collapsible* di seluruh ukuran layar dengan kondisi awal **terlipat (*collapsed*)**, dibuka melalui tombol **Filter** di header (hanya tampil pada menu yang memiliki filter) beserta *badge* jumlah filter yang aktif.
   - Pada layar mobile (`< 768px`), panel filter otomatis terlipat kembali setelah aksi **Cari** atau **Reset** (tanpa mengganggu interaksi *searchable combobox*), sedangkan di desktop (`>= 768px`) tetap terbuka hingga ditutup manual.
6. **Paginasi Responsif Mobile (1 Baris)** *(diimplementasikan 2026-12-29)*:
   - Pada layar mobile (`< 768px`), footer paginasi grid ditampilkan ringkas dalam **1 baris** berisi: *dropdown* jumlah baris per halaman, ringkasan rentang & total data format kompak (mis. `1-25 / 200` atau `1-25 / 3 rb`), serta hanya tombol Prev (`<`) dan Next (`>`) tanpa deretan nomor halaman maupun tombol pertama/terakhir (`<<` / `>>`).
   - Pada layar desktop (`>= 768px`), paginasi lengkap tetap ditampilkan.

---

## 7. Daftar Dokumentasi Modul (`docs/admin/modules/`)

| Kategori | Modul | Dokumen |
| :--- | :--- | :--- |
| **Keamanan & Akses** | Auth & Session | [auth.md](modules/auth.md) |
| | User Management | [user.md](modules/user.md) |
| | Role & Menu Access | [role.md](modules/role.md) |
| | Dashboard | [dashboard.md](modules/dashboard.md) |
| | Audit Log | [audit-log.md](modules/audit-log.md) |
| **Organisasi & Site** | Unit Bisnis | [unit.md](modules/unit.md) |
| | Partner Konsinyasi | [partner.md](modules/partner.md) |
| | Brand | [brand.md](modules/brand.md) |
| | Site | [site.md](modules/site.md) |
| | Tipe Site | [sitetype.md](modules/sitetype.md) |
| | Grade Site | [sitegrade.md](modules/sitegrade.md) |
| **Perangkat & Pembayaran** | Terminal Kasir | [terminal.md](modules/terminal.md) |
| | Perangkat (EDC/QRIS) | [device.md](modules/device.md) |
| | Metode Pembayaran | [paymentmethod.md](modules/paymentmethod.md) |
| | Binset & BIN | [binset.md](modules/binset.md) |
| **Produk, Promo & Pihak** | Master SKU & Barcode | [sku.md](modules/sku.md) |
| | Group Produk *(rancangan)* | [group.md](modules/group.md) |
| | Category Produk *(rancangan)* | [category.md](modules/category.md) |
| | Season Koleksi *(rancangan)* | [season.md](modules/season.md) |
| | Harga Khusus Site | [site-price.md](modules/site-price.md) |
| | Promo | [promoitem.md](modules/promoitem.md) |
| | Pelanggan (Customer) | [customer.md](modules/customer.md) |
| | Salesperson (SPG) | [salesperson.md](modules/salesperson.md) |
| **Transaksi & Laporan** | Transaksi Penjualan | [sales.md](modules/sales.md) |
| | Shift Kasir | [shift.md](modules/shift.md) |
| | Laporan & Export | [report.md](modules/report.md) |
