# Modul: Binset & BIN Kartu (`binset`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola pengelompokan BIN (*Bank Identification Number*) kartu debit/kredit untuk identifikasi bank/penerbit pada transaksi EDC atau promo.
- **Endpoint API:** `GET /api/admin/binsets`, `GET /api/admin/binsets/{id}`, `POST /api/admin/binsets`, `DELETE /api/admin/binsets/{id}` (`BinsetController`).
- **Tampilan UI:** `static/views/menus/binset.html` & `static/js/menus/binset.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `binset` (`binset_id` `SMALLINT` PK via `GREATEST(nextval('binset_id_seq')::smallint, MAX(binset_id)+1)`, `binset_name` unique maks. 60, `is_active`).
- **Tabel anak:** `bin (binset_id, bin_number)` dengan FK `bin.binset_id -> binset.binset_id ON DELETE CASCADE`.
  - **Satu `bin_number` dapat masuk ke lebih dari satu `binset`** (PK komposit `(binset_id, bin_number)`).
- **Direferensikan oleh:** `paymentmethod_binset.binset_id` (`V9`, lihat [paymentmethod.md](paymentmethod.md)).

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).

---

## 4. Aturan Bisnis & Validasi
- `binsetName` wajib diisi (di-trim, maks. `60` karakter).
- Aturan daftar `bins`:
  - Entri kosong/null diabaikan; setiap BIN di-trim dan **wajib cocok pola `^[0-9]{4,8}$`** (4–8 digit angka).
  - Duplikasi BIN dalam satu request ditolak (`400 Bad Request`).
  - **Minimal 1 BIN valid wajib ada** (`400`).
- Simpan mengganti penuh seluruh baris `bin` milik `binset_id` secara transaksional (`DELETE` lalu `INSERT` terurut).
- Duplikasi `binset_name` mengembalikan `409 Conflict`.
- Filter pencarian `q` mencocokkan `binset_name` **atau** `bin.bin_number` (*search by BIN*).
- **Informasi lintas binset:** saat menampilkan daftar/detail `binset`, backend mengembalikan `binDetails` yang memuat **`binsetCount`** (jumlah total `binset` yang memuat `bin_number` tersebut, termasuk dirinya sendiri) dan `otherBinsetNames` sehingga user mengetahui jika BIN terdaftar di lebih dari satu `binset`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/binsets/{id}`); baris anak di `bin` otomatis ikut terhapus (`ON DELETE CASCADE`).
- `404` jika tidak ada; `409 Conflict` jika masih direferensikan oleh tabel lain (termasuk `paymentmethod_binset` atau `bin_number` yang sedang dirujuk oleh `promopayment_exclude_bin` pada `promopayment` aktif).

---

## 6. Pengingat & Catatan Teknis
- Perubahan `binset` belum memiliki kolom `sync_version` tersendiri di migrasi `V18`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** Global.
