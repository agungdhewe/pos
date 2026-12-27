# Modul: Terminal Kasir (`terminal`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola registrasi terminal/mesin kasir per site dan memantau status sinkronisasi serta ringkasan penjualan harian per terminal.
- **Endpoint API:** `GET /api/admin/terminals`, `POST /api/admin/terminals`, `DELETE /api/admin/terminals/{id}` (`TerminalController`).
- **Tampilan UI:** `static/views/menus/terminal.html` & `static/js/menus/terminal.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `terminal` (`TerminalEntity`, PK `terminal_id` `SMALLINT`, `terminal_code` unique maks. 20, `site_id`, `terminal_name` maks. 100, `is_active`).
- **Relasi & Foreign Key:**
  - `terminal.site_id -> site.site_id`
  - `LEFT JOIN terminal_status` (`last_seen_at`, `last_sync_at`, `pos_version`)
  - Agregasi `sales_tx` + `sales_tx_item` hari ini (`tx_date >= CURRENT_DATE AND txstatus_id = 1`).
- **Aturan field & constraint:**
  - `terminal_id` dibatasi `CHECK (terminal_id BETWEEN 0 AND 4095)` pada migrasi DB `V1__init_schema.sql` karena dipakai sebagai `nodeId` TSID 64-bit.

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true`).
- `online` (komputasi SQL): `TRUE` jika `terminal_status.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'`, selain itu `FALSE`.
- Indikator umur sinkronisasi (`lastSyncAt`) di UI (`static/js/core/format.js`): hijau (`< 15 menit`), warning (`<= 60 menit`), danger (`> 60 menit`).

---

## 4. Aturan Bisnis & Validasi
- `POST /api/admin/terminals` langsung memanggil `terminalRepository.save(...)` tanpa validasi field eksplisit di controller.
- Tidak ada endpoint `GET /api/admin/terminals/{id}`; filter list mendukung `siteId` dan `isActive`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/terminals/{id}` via `terminalRepository.deleteById` + `flush()`).
- Jika sudah direferensikan oleh `shift`, `sales_tx`, atau `audit_log`, mengembalikan `409 Conflict`.

---

## 6. Pengingat & Catatan Teknis
- Validasi rentang `terminal_id` (`0`–`4095`) saat ini ditangani di level PostgreSQL (`CHECK` constraint), bukan di `TerminalController`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** `GET` belum menerapkan filter otomatis berdasarkan `user_site` pemanggil (hanya filter opsional `?siteId=`).
