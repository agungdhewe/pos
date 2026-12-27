# Modul: Tipe Site (`sitetype`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master klasifikasi tipe site (mis. Mall, Flagship, Outlet).
- **Endpoint API:** `GET /api/admin/sitetypes`, `GET /api/admin/sitetypes/{id}`, `POST /api/admin/sitetypes`, `DELETE /api/admin/sitetypes/{id}` (`SitetypeController`).
- **Tampilan UI:** `static/views/menus/sitetype.html` & `static/js/menus/sitetype.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `sitetype` (`sitetype_id` `SMALLINT` PK via `GREATEST(nextval('sitetype_id_seq')::smallint, MAX(sitetype_id)+1)`, `sitetype_name`).
- **Relasi & Foreign Key:** Direferensikan oleh `site.sitetype_id`.
- **Aturan field & constraint:** `sitetypeName` wajib diisi (di-trim, maks. `30` karakter), unik (`sitetype_name`).

---

## 3. Status & Siklus Hidup
- Tidak memiliki kolom status (`is_active`).

---

## 4. Aturan Bisnis & Validasi
- Update membutuhkan `sitetypeId` yang valid (`404 Not Found` bila tidak ada).
- Duplikasi `sitetype_name` mengembalikan `409 Conflict`.
- `GET /api/admin/sitetypes/{id}` menampilkan daftar site (`site`) yang menggunakan tipe ini beserta grade dan jumlah terminalnya.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/sitetypes/{id}`).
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
