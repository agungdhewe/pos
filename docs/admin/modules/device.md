# Modul: Perangkat Pembayaran (`device`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola master perangkat pembayaran non-tunai (terminal EDC, QRIS terminal, dll.) per site dan metode pembayarannya.
- **Endpoint API:** `GET /api/admin/devices`, `GET /api/admin/devices/{id}`, `POST /api/admin/devices`, `DELETE /api/admin/devices/{id}` (`DeviceController`).
- **Tampilan UI:** `static/views/menus/device.html` & `static/js/menus/device.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `device` (`device_id` PK via `GREATEST(nextval('device_id_seq')::integer, MAX(device_id)+1)`, `device_code` unique maks. 30, `device_name` maks. 100, `site_id`, `paymentmethod_id`, `is_active`).
- **Relasi & Foreign Key:**
  - `device.site_id -> site.site_id`
  - `device.paymentmethod_id -> paymentmethod.paymentmethod_id`
  - Direferensikan oleh `sales_tx_payment.device_id`.

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` bila `null`).

---

## 4. Aturan Bisnis & Validasi
- `deviceCode` (maks. 30), `deviceName` (maks. 100), `siteId`, dan `paymentmethodId` wajib diisi (`400 Bad Request`).
- Update membutuhkan `deviceId` yang valid (`404 Not Found` bila tidak ditemukan).
- Duplikasi `device_code` atau FK tidak valid mengembalikan `409 Conflict`.
- `GET /api/admin/devices/{id}` menampilkan agregasi pembayaran berhasil (`txstatus_id = 1`) dan hingga 20 baris `sales_tx_payment` terbaru.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/devices/{id}`).
- `404` jika tidak ada; `409 Conflict` jika sudah pernah direferensikan oleh `sales_tx_payment`.

---

## 6. Pengingat & Catatan Teknis
- Filter list mendukung `q` (`device_code`/`device_name`), `siteId`, `paymentmethodId`, `isActive`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data (`resolveAllowedSiteIds`):** Jika user memiliki entri `user_site`, `GET` list, paged, dan `findById` otomatis memfilter `d.site_id IN (...)` (`403 Forbidden` pada `findById` jika di luar site yang diizinkan).
