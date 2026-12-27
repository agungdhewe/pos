# Modul: Grade Site (`sitegrade`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master peringkat/grade site (mis. Grade A, Grade B).
- **Endpoint API:** `GET /api/admin/sitegrades`, `GET /api/admin/sitegrades/{id}`, `POST /api/admin/sitegrades`, `DELETE /api/admin/sitegrades/{id}` (`SitegradeController`).
- **Tampilan UI:** `static/views/menus/sitegrade.html` & `static/js/menus/sitegrade.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `sitegrade` (`sitegrade_id` `SMALLINT` PK via `GREATEST(nextval('sitegrade_id_seq')::smallint, MAX(sitegrade_id)+1)`, `sitegrade_name`).
- **Relasi & Foreign Key:** Direferensikan oleh `site.sitegrade_id`.
- **Aturan field & constraint:** `sitegradeName` wajib diisi (di-trim, maks. `30` karakter), unik (`sitegrade_name`).

---

## 3. Status & Siklus Hidup
- Tidak memiliki kolom status (`is_active`).

---

## 4. Aturan Bisnis & Validasi
- Update membutuhkan `sitegradeId` yang valid (`404 Not Found` bila tidak ada).
- Duplikasi `sitegrade_name` mengembalikan `409 Conflict`.
- `GET /api/admin/sitegrades/{id}` menampilkan daftar site (`site`) yang menggunakan grade ini beserta tipe site dan jumlah terminalnya.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/sitegrades/{id}`).
- `404` jika tidak ditemukan; `409 Conflict` jika masih dipakai oleh `site`.

---

## 6. Pengingat & Catatan Teknis
- ID bertipe `SMALLINT`; pastikan tidak melebihi batas tipe `Short`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** Global.
