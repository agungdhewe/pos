# Modul: Promo Payment (`promopayment`)

> **Status:** Sudah diimplementasikan (`V9__promopayment_and_relations.sql`, `PromoPaymentController`, `promopayment.html`, `promopayment.js`).

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola aturan diskon/benefit berbasis **metode pembayaran** (EDC/kartu bank, QRIS, e-wallet, voucher, dll.) yang dieksekusi di **prioritas terakhir** di `pos-desktop` setelah seluruh perhitungan [promoitem.md](promoitem.md) selesai.
- **Endpoint API (Rancangan):** `/api/admin/promopayments`:
  - `GET /`, `GET /?page`, `GET /{id}/details`
  - `POST /` (create/update saat `DRAFT`/`RETURNED`)
  - `DELETE /{id}` (hanya saat `DRAFT`/`RETURNED`)
  - `POST /{id}/request` (oleh `MARKETING` / `ADMIN`)
  - `POST /{id}/approve`, `POST /{id}/return`, `POST /{id}/reject` (oleh `MANAGER` / eskalasi `ADMIN`)
  - `POST /{id}/clone`
  - `GET /available-bins?paymentmethodId=...` (mengambil daftar unik `bin_number` dari seluruh `binset` yang terhubung ke `paymentmethod_id` untuk pilihan *exclude BIN*)
- **Tampilan UI:** `static/views/menus/promopayment.html` & `static/js/menus/promopayment.js` (dialog bertab: *Info, Jadwal & Skema*, *Scope Brand & Sharing Cost*, *Exclude BIN*, *Scope Site*).

---

## 2. Entitas, Relasi & Aturan Data
Mengikuti standar `GEMINI.md`: primary key wajib integer (`BIGINT` / `SMALLINT` / `INTEGER`) dan setiap tabel/kolom baru wajib disertai `COMMENT ON TABLE` / `COMMENT ON COLUMN`.

### A. Tabel Utama: `promopayment`
| Kolom | Tipe | Keterangan |
| :--- | :--- | :--- |
| `promopayment_id` | `BIGINT PK` | `DEFAULT nextval('promopayment_id_seq')` |
| `promopayment_code` | `VARCHAR(30) NOT NULL UNIQUE` | Kode unik promo payment |
| `promopayment_name` | `VARCHAR(100) NOT NULL` | Nama promo payment |
| `paymentmethod_id` | `SMALLINT NOT NULL` | FK -> `paymentmethod(paymentmethod_id)` (**1 promo payment untuk 1 payment method**) |
| `is_always` | `BOOLEAN NOT NULL DEFAULT FALSE` | `TRUE` = berlaku terus sebagai fallback/default; `FALSE` = *override* periode tertentu |
| `start_date` | `DATE NULL` | Wajib `NOT NULL` bila `is_always = FALSE`; wajib `NULL` bila `is_always = TRUE` |
| `end_date` | `DATE NULL` | Wajib `NOT NULL` dan `>= start_date` bila `is_always = FALSE`; wajib `NULL` bila `is_always = TRUE` |
| `valid_days` | `VARCHAR(20) NULL` | Opsional daftar hari berlaku (mis. `MON,TUE,WED` atau kode 1–7); `NULL` = semua hari |
| `valid_time_from` | `TIME NULL` | Opsional jam mulai (terpisah dari range tanggal, mis. `19:00`); `NULL` = 24 jam |
| `valid_time_to` | `TIME NULL` | Opsional jam selesai (mis. `21:00`). **Wajib `> valid_time_from`** (tidak lintas hari) |
| `allow_split_payment` | `BOOLEAN NOT NULL DEFAULT FALSE` | Menentukan apakah transaksi boleh memakai *multiple payment method* saat promo ini berlaku |
| `discount_type` | `VARCHAR(15) NOT NULL DEFAULT 'RATE'` | `'RATE'` (%) atau `'VALUE'` (nominal Rp) |
| `discount_value` | `DECIMAL(15,2) NOT NULL DEFAULT 0` | Nilai diskon sesuai `discount_type` |
| `max_discount_amount` | `DECIMAL(15,2) NULL` | Cap nominal potongan per transaksi (opsional) |
| `min_payment_amount` | `DECIMAL(15,2) NOT NULL DEFAULT 0` | Minimal nominal yang dibayar menggunakan `paymentmethod_id` ini |
| `max_item_discount_pct` | `DECIMAL(5,2) NULL` | **Maks. Diskon PromoItem Sebelumnya (%)** — batas maksimal persentase diskon `promoitem` efektif **per barang (line item)** (`0.00`–`100.00`; `NULL` = tanpa batas). Barang yang total diskonnya melebihi nilai ini **tidak mendapatkan** `promopayment` |
| `cost_bearer` | `VARCHAR(20) NOT NULL DEFAULT 'COMPANY'` | Default sharing cost di header: `'COMPANY'`, `'PARTNER'` *(Brand/Partner)*, `'BANK'`, `'SHARED'` |
| `company_share_pct` | `DECIMAL(5,2) NOT NULL DEFAULT 100.00` | Default porsi Company (%) |
| `partner_share_pct` | `DECIMAL(5,2) NOT NULL DEFAULT 0.00` | Default porsi Brand/Partner (%) |
| `bank_share_pct` | `DECIMAL(5,2) NOT NULL DEFAULT 0.00` | Default porsi Bank (%) |
| `funding_bank_note` | `VARCHAR(100) NULL` | Nama/kode bank sponsor & nomor perjanjian kerja sama |
| `approval_status` | `VARCHAR(20) NOT NULL DEFAULT 'DRAFT'` | `'DRAFT'`, `'REQUESTED'`, `'RETURNED'`, `'APPROVED'`, `'REJECTED'` |
| `created_by` | `BIGINT NOT NULL` | FK -> `"user"(user_id)` |
| `requested_by` | `BIGINT NULL` | FK -> `"user"(user_id)` |
| `requested_at` | `TIMESTAMP NULL` | Waktu submit request |
| `approved_by` | `BIGINT NULL` | FK -> `"user"(user_id)` |
| `approved_at` | `TIMESTAMP NULL` | Waktu approve/return/reject |
| `approval_note` | `VARCHAR(255) NULL` | Wajib diisi saat `RETURN` / `REJECT` |
| `sync_version` | `BIGINT NOT NULL DEFAULT 1` | Dinaikkan saat `APPROVED` atau perubahan `is_active` pada promo `APPROVED` |
| `is_active` | `BOOLEAN NOT NULL DEFAULT TRUE` | Status aktif promo |
| `created_at` | `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` | Waktu dibuat |
| `updated_at` | `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` | Waktu terakhir diubah |

**Partial Unique Index:**
```sql
CREATE UNIQUE INDEX uq_promopayment_always_active
    ON promopayment (paymentmethod_id)
    WHERE is_always = TRUE AND is_active = TRUE AND approval_status <> 'REJECTED';
```
*(Maksimal 1 promo `ALWAYS` aktif per `paymentmethod_id`.)*

### B. Tabel Anak (`ON DELETE CASCADE`)
1. **`promopayment_exclude_bin`** — mengecualikan nomor BIN tertentu dari cakupan `paymentmethod_binset`:
   - `(promopayment_id BIGINT, bin_number VARCHAR(8))`, `PRIMARY KEY (promopayment_id, bin_number)`
   - **Berbasis `bin_number` (bukan `binset_id`)** agar jika satu BIN muncul di lebih dari satu `binset` pada payment method yang sama, pengecualian tetap berlaku konsisten di POS.
2. **`promopayment_brand`** — pembatasan brand & *override* sharing cost per brand:
   - `promopayment_brand_id BIGINT PRIMARY KEY`
   - `promopayment_id BIGINT NOT NULL REFERENCES promopayment(promopayment_id) ON DELETE CASCADE`
   - `brand_id INTEGER NOT NULL REFERENCES brand(brand_id) ON DELETE RESTRICT`
   - `cost_bearer VARCHAR(20) NOT NULL` (`COMPANY` | `PARTNER` | `BANK` | `SHARED`)
   - `company_share_pct DECIMAL(5,2) NOT NULL`
   - `partner_share_pct DECIMAL(5,2) NOT NULL`
   - `bank_share_pct DECIMAL(5,2) NOT NULL`
   - `UNIQUE (promopayment_id, brand_id)`
   - **Arti kosong:** jika tidak ada baris di `promopayment_brand`, promo berlaku untuk **semua brand** menggunakan sharing cost dari **header** `promopayment`.
   - Saat user menambahkan brand baru di UI, nilai `cost_bearer` dan `*_share_pct` otomatis diisi *default* dari header `promopayment` dan boleh diubah per brand.
3. **`promopayment_site`** *(opsional)* — cakupan site spesifik:
   - `(promopayment_id BIGINT, site_id INTEGER)`, `PRIMARY KEY (promopayment_id, site_id)`
   - Kosong = berlaku nasional (semua site).

---

## 3. Status & Siklus Hidup
- **`approval_status`:**
  1. `DRAFT` — dibuat oleh `MARKETING` / `ADMIN`; bebas diedit/dihapus.
  2. `REQUESTED` — diajukan ke `MANAGER`; terkunci dari edit/hapus requestor.
  3. `RETURNED` — dikembalikan oleh `MANAGER` dengan `approval_note`; dapat direvisi & diajukan ulang.
  4. `APPROVED` — disetujui oleh `MANAGER` / `ADMIN`; terkunci, `sync_version` dinaikkan, dan **hanya `APPROVED` + `is_active = TRUE` yang disinkronkan ke `pos-api` / `pos-desktop`**.
  5. `REJECTED` — ditolak final dengan `approval_note`; tidak disinkronkan.
- **`scheduleStatus` (komputasi UI):**
  - `ALWAYS` *(biru)* — `is_always = TRUE`, `approval_status = 'APPROVED'`, `is_active = TRUE`.
  - `RUNNING` *(hijau)* — `is_always = FALSE`, hari ini dalam `[start_date, end_date]`, `APPROVED`, `is_active = TRUE`.
  - `NOT_RUNNING` *(merah)* — sedang dalam periode (atau `ALWAYS`) tetapi belum `APPROVED` atau `is_active = FALSE`.
  - `PENDING` *(kuning)* — `start_date > CURRENT_DATE`.
  - `FINISH` *(abu-abu)* — `end_date < CURRENT_DATE`.

---

## 4. Aturan Bisnis & Validasi

### A. Validasi Jadwal & Anti-Bentrok (Multi-Instance Safe)
- Range tanggal (`start_date`, `end_date`) dan range jam (`valid_time_from`, `valid_time_to`) **terpisah**:
  - Contoh: `start_date = 2026-12-01`, `end_date = 2026-12-05`, `valid_time_from = 19:00`, `valid_time_to = 21:00` berarti berlaku setiap tanggal 1 s.d. 5 pada pukul 19:00–21:00.
  - Jika jam diisi, keduanya (`valid_time_from`, `valid_time_to`) wajib diisi dan **`valid_time_to > valid_time_from`** (`400 Bad Request` bila lintas hari).
- Saat `POST /` (simpan) maupun `POST /{id}/approve`:
  - Ambil lock transaksi PostgreSQL: `SELECT pg_advisory_xact_lock(?)` dengan key `paymentmethod_id` agar aman untuk *horizontal scaling* multi-instance.
  - **Jika `is_always = TRUE`:** tolak `409 Conflict` bila sudah ada promo `is_always = TRUE` lain yang aktif (`is_active = TRUE`, `approval_status <> 'REJECTED'`) pada `paymentmethod_id` yang sama.
  - **Jika `is_always = FALSE` (*override*):** boleh menimpa promo `ALWAYS`, tetapi **tidak boleh bentrok** dengan promo `is_always = FALSE` aktif lain pada `paymentmethod_id` yang sama (`409 Conflict`). Dua promo *override* dianggap bentrok **hanya jika ketiga syarat beririsan bersamaan**:
    1. Rentang tanggal `[start_date, end_date]` beririsan.
    2. `valid_days` beririsan (jika salah satu `NULL`, dianggap semua hari → beririsan).
    3. Rentang jam `[valid_time_from, valid_time_to)` beririsan (jika salah satu `NULL`, dianggap 24 jam → beririsan).
    *(Tanggal yang sama dengan jam yang tidak beririsan diperbolehkan.)*
- **Resolusi di POS:** *override* (`is_always = FALSE`) yang cocok tanggal/hari/jam **selalu mengalahkan** `is_always = TRUE`. Jika tidak ada *override* yang cocok, fallback ke `is_always = TRUE`.

### B. Validasi Exclude BIN
- Setiap `bin_number` di `promopayment_exclude_bin` wajib cocok pola `^[0-9]{4,8}$` dan **wajib terdaftar** pada salah satu `binset` yang terhubung ke `paymentmethod_id` melalui `paymentmethod_binset` (`400 Bad Request` jika tidak ada).

### C. Validasi Cost Sharing (Header & Per Brand)
- Baik di header `promopayment` maupun di setiap baris `promopayment_brand`:
  - `company_share_pct + partner_share_pct + bank_share_pct = 100.00` (masing-masing `0`–`100`).
  - `COMPANY` → `(100, 0, 0)`; `PARTNER` → `(0, 100, 0)`; `BANK` → `(0, 0, 100)`; `SHARED` → minimal 2 pihak `> 0` dan total `= 100.00`.

### D. Aturan Perhitungan di `pos-desktop` (`pos.desktop.promo.jar`)
1. **Prioritas terakhir:** seluruh `promoitem` dievaluasi terlebih dahulu; `promopayment` dihitung dari *net subtotal* item setelah `promoitem`.
2. **Pembatasan `max_item_discount_pct` (*Maks. Diskon PromoItem Sebelumnya (%)* — evaluasi per barang):** sebelum menghitung `promopayment`, setiap baris item dihitung dulu persentase total diskon efektif `promoitem`-nya terhadap harga normal (`orisellprice * qty`):
   - `RATE` tunggal: `discount_value`.
   - `RATE` bertingkat (*cascading* `d1% + d2%`): $100\% - (1 - d_1/100)(1 - d_2/100)$.
   - `VALUE` (nominal): `(total_promoitem_discount / (orisellprice * qty)) * 100`.
   - `SPECIAL_PRICE` / `BUNDLE_PRICE`: `((orisellprice * qty - harga_akhir_promoitem) / (orisellprice * qty)) * 100`.
   - `orisellprice = 0` / `FREE_ITEM` (GWP): dianggap diskon **100%** (otomatis tidak *eligible* bila `max_item_discount_pct < 100`).
   - **Barang dengan total diskon `> max_item_discount_pct` dikeluarkan dari basis hitung `promopayment`** (tidak mendapat promo payment ini). Barang lain dalam transaksi yang sama dengan total diskon `<= max_item_discount_pct` (dan termasuk cakupan `promopayment_brand`) **tetap mendapatkan** `promopayment`.
3. **Split payment:**
   - Jika promo aktif memiliki `allow_split_payment = FALSE`, transaksi wajib dibayar penuh 1 metode pembayaran tersebut.
   - Jika `allow_split_payment = TRUE`, basis diskon dibatasi oleh `min(nominal_pembayaran_metode_ini, subtotal_net_item_eligible)`.
4. **Cap:** potongan akhir dibatasi `max_discount_amount` (bila diisi).

### E. Workflow Approval
- **Separation of Duties:** `requested_by` tidak boleh sama dengan user approver (`403 Forbidden`).
- `approval_note` wajib diisi saat `RETURN` / `REJECT` (`400 Bad Request`).
- Saat `REQUESTED` / `APPROVED` / `REJECTED`, requestor tidak dapat mengubah atau menghapus promo (`409 Conflict`).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/promopayments/{id}`) hanya diizinkan saat `approval_status IN ('DRAFT', 'RETURNED')`; anak tabel ikut terhapus (`ON DELETE CASCADE`).
- Promo yang sudah `APPROVED` atau direferensikan oleh `sales_tx_payment` tidak dapat dihapus (`409 Conflict`); gunakan `is_active = FALSE` untuk menonaktifkan.

---

## 6. Pengingat & Catatan Teknis
- Selaraskan kontrak delta sync di `shared-contracts/openapi.yaml` (`paymentmethod_binset`, `promopayment`, `promopayment_brand`, `promopayment_exclude_bin`, `promopayment_site`).
- Snapshot rekonsiliasi klaim Bank/Partner disimpan pada `sales_tx_payment` (`bin_prefix`, `promopayment_id`, `payment_discount_amount`) tanpa pernah menyimpan nomor kartu penuh (PAN).

---

## 7. Audit Trail
Wajib mencatat ke `audit_log` (`site_id = NULL`, `terminal_id = NULL`):
- `PROMOPAYMENT_REQUEST`
- `PROMOPAYMENT_APPROVE`
- `PROMOPAYMENT_RETURN`
- `PROMOPAYMENT_REJECT`
- `PROMOPAYMENT_DEACTIVATE` (saat penonaktifan promo `APPROVED`)

---

## 8. Dampak ke Modul & Komponen Lain (Checklist Implementasi)
- **[paymentmethod.md](paymentmethod.md):** tambah relasi `paymentmethod_binset`, flag `is_cash`, `allow_split_default`, `requires_bin`; hapus relasi/tampilan `device`.
- **[binset.md](binset.md):** tampilkan jumlah kemunculan BIN (`binsetCount`) lintas binset & guard `409 Conflict` bila dipakai `paymentmethod_binset` / `promopayment_exclude_bin`.
- **[device.md](device.md):** hapus kolom/relasi `paymentmethod_id`.
- **[promoitem.md](promoitem.md):** hapus `binset_id` dari rancangan `promoitem_payment` (urusan BIN dipindah ke `paymentmethod` & `promopayment`).
- **[sales.md](sales.md):** tambahkan snapshot `bin_prefix`, `promopayment_id`, dan `payment_discount_amount` pada `sales_tx_payment`.
- **[role.md](role.md) & `seed_dev.sql` & `SecurityConfig`:** tambahkan role **`8=MARKETING`** (`allow_web_login = TRUE`, `allow_view_item_cost = FALSE`).
- **[menusidebar.md](menusidebar.md):** tambahkan `promopayment` di kelompok **Promo & Harga**.

---

## 9. Hak Akses (*RBAC* & Cakupan Data)
- **Baca (`GET`):** seluruh role `/api/admin/**`.
- **Buat/Edit Draft, Submit Request, Clone, Hapus Draft:** `MARKETING` (utama) dan `ADMIN`.
- **Approve / Return / Reject:** `MANAGER` (utama) dan `ADMIN` (eskalasi).
- **Cakupan Data:** Global (lintas unit/site, atau terbatas pada `promopayment_site` bila diisi).
