# QA Checklist: Promo Item, Promo Payment & Harga per Site

- **Acuan Spesifikasi:** [promoitem.md](../modules/promoitem.md), [promopayment.md](../modules/promopayment.md), [site-price.md](../modules/site-price.md)
- **Prasyarat:** Akun `ADMIN`, `PARTNER`, `MARKETING`, `MANAGER`, `MANAGER-UNIT`; minimal 2 `unit`, 2 `brand`, 1 `paymentmethod` dengan 2 `binset` terpasang (memiliki BIN yang sama & berbeda).

---

## 1. Promo Item (`promoitem`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `PRM-01` | Validasi tanggal & `H-n` lead time | `ADMIN` / `PARTNER` | Buat promo dengan `end_at < start_at`, lalu coba `start_at` lebih dekat dari `H-n` tanpa `is_urgent` | Keduanya ditolak `400 Bad Request` | ` ` | |
| `PRM-02` | Target satu pintu `promoitem_target` | `ADMIN` | Tambah target `BRAND`, `GROUP`, `CATEGORY`, `SEASON`, `PRODUCT`, `SKU` dengan role `TRIGGER` / `REWARD` / `EXCLUDE` | Semua tersimpan & terfilter sesuai scope `unit`/`partner` | ` ` | |
| `PRM-03` | Scope pembayaran tanpa `BIN Set` | `ADMIN` / `PARTNER` | Buka tab **Pembayaran & Channel** pada edit `promoitem` | Tidak ada input/kolom `BIN Set` lagi; hanya pemilihan `paymentmethod` & `channel` | ` ` | |
| `PRM-04` | Validasi cost sharing | `ADMIN` | Set `SHARED` dengan total persentase != `100%` | Ditolak `400 Bad Request` | ` ` | |
| `PRM-05` | Workflow Request → Approve (`MANAGER-UNIT` & `MANAGER`) | `PARTNER`, `MANAGER-UNIT`, `MANAGER` | 1. Ajukan promo 1 unit (`REQUESTED`), coba edit saat `REQUESTED`<br>2. Approve dengan `MANAGER-UNIT` unit lain<br>3. Approve dengan `MANAGER-UNIT` unit sesuai<br>4. Promo `unit_id = NULL` di-approve `MANAGER` | 1 terkunci (`409`/`403`); 2 ditolak `403`; 3 & 4 berubah ke `APPROVED` dan `sync_version` naik | ` ` | |
| `PRM-06` | Return / Reject wajib catatan | `MANAGER` | Klik Return atau Reject tanpa `approval_note` | Ditolak `400 Bad Request` | ` ` | |
| `PRM-07` | Clone promo | `ADMIN` / `PARTNER` | Klik Clone pada promo `APPROVED` | Promo baru berstatus `DRAFT` beserta seluruh tabel anaknya | ` ` | |
| `PRM-08` | Hapus promo hanya saat `DRAFT`/`RETURNED` | `ADMIN` | Coba hapus promo `REQUESTED` atau `APPROVED` | Ditolak `409 Conflict` | ` ` | |

---

## 2. Promo Payment (`promopayment`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `PPY-01` | Hanya 1 `is_always = TRUE` aktif per `paymentmethod` | `MARKETING` | Buat promo `ALWAYS` kedua pada `paymentmethod` yang sama | Ditolak `409 Conflict` | ` ` | |
| `PPY-02` | Override `ALWAYS` & anti-bentrok tanggal | `MARKETING` | 1. Buat promo `override` (`is_always = FALSE`) tgl 1–5 di `paymentmethod` yang punya `ALWAYS`<br>2. Buat promo `override` kedua tgl 3–7 pada `paymentmethod` sama (24 jam) | 1 berhasil; 2 ditolak `409 Conflict` | ` ` | |
| `PPY-03` | Tanggal sama, jam tidak beririsan | `MARKETING` | Buat promo tgl 1–5 jam `09:00–12:00` dan `19:00–21:00` pada `paymentmethod` sama | Keduanya **berhasil** tersimpan | ` ` | |
| `PPY-04` | Jam lintas hari dilarang | `MARKETING` | Isi `valid_time_from = 22:00`, `valid_time_to = 02:00` | Ditolak `400 Bad Request` | ` ` | |
| `PPY-05` | Exclude BIN berbasis `bin_number` | `MARKETING` | 1. Pilih BIN dari `available-bins` untuk di-exclude<br>2. Coba kirim `bin_number` yang tidak ada di `paymentmethod_binset` | 1 berhasil; 2 ditolak `400 Bad Request` | ` ` | |
| `PPY-06` | Sharing cost default header & override per brand | `MARKETING` | 1. Set header `SHARED` (Company 30, Partner 20, Bank 50)<br>2. Tambah Brand A → cek nilai default terisi<br>3. Ubah Brand A jadi Bank 100%, tambah Brand B biarkan default | Nilai default terisi otomatis; override Brand A tersimpan independen; total tiap baris wajib `100%` | ` ` | |
| `PPY-07` | Kosongkan brand = semua brand | `MARKETING` | Simpan `promopayment` tanpa baris `promopayment_brand` | Tersimpan; berlaku semua brand dengan sharing cost dari header | ` ` | |
| `PPY-08` | `max_item_discount_pct` (*Maks. Diskon PromoItem Sebelumnya (%)*) | `MARKETING` | Isi nilai `0`–`100` (uji nilai `< 0` atau `> 100`) | Nilai valid tersimpan; nilai di luar rentang ditolak `400` | ` ` | |
| `PPY-09` | Workflow Approval `MARKETING` → `MANAGER` | `MARKETING` & `MANAGER` | 1. `MARKETING` submit request<br>2. `MARKETING` coba approve sendiri<br>3. `MANAGER` approve | 2 ditolak `403`; 3 menjadi `APPROVED`, `sync_version` naik, tercatat di `audit_log` | ` ` | |

---

## 3. Harga per Site (`sitePrice`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `PRC-01` | CRUD harga khusus per site | `ADMIN` | Tambah, ubah, dan hapus harga site untuk 1 SKU | Data tersimpan, `sync_version` naik; non-`ADMIN` ditolak `403` saat tulis | ` ` | |
| `PRC-02` | Validasi diskon harga site | `ADMIN` | Set `disctype = RATE`, `discvalue > 100` atau `sellprice < 0` | Ditolak `400 Bad Request` | ` ` | |

---

## 4. Catatan Temuan / Defect
| Defect ID | Referensi Test ID | Ringkasan Masalah | Severity | Status |
| :--- | :--- | :--- | :---: | :---: |
| | | | | |
