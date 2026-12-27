# Modul: Audit Log

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Menyediakan pemantauan jejak audit (*audit trail*) operasi sensitif dari sistem POS.
- **Endpoint API:** `GET /api/admin/audit-logs` (opsional `page` & `size`) (`AuditLogController`).
- **Tampilan UI:** `static/views/menus/auditLog.html` & `static/js/menus/auditLog.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `audit_log` (`audit_id` `BIGINT PK`).
- **Relasi & Foreign Key:** `INNER JOIN` ke `site (site_id)`, `terminal (terminal_id)`, dan `"user" (user_id)`.
- **Aturan field & constraint:** `action` (`VARCHAR(50)`), `entity_name` (`VARCHAR(50)`), `entity_id` (`VARCHAR(50)`), `reason` (`VARCHAR(255)` nullable), `created_at` (`TIMESTAMP`).

---

## 3. Status & Siklus Hidup
- Bersifat *append-only* / log historis; tidak memiliki status aktif/nonaktif.

---

## 4. Aturan Bisnis & Validasi
- Filter opsional: `siteId` (`a.site_id = ?`) dan `action` (`LOWER(a.action) LIKE LOWER(?)`).
- Diurutkan terbaru lebih dulu (`a.created_at DESC`); endpoint list non-paginasi dibatasi maksimal `200` baris.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Read-only di `pos-admin` (tidak ada endpoint create/update/delete).

---

## 6. Pengingat & Catatan Teknis
- Karena query menggunakan `INNER JOIN` ke `site`, `terminal`, dan `"user"`, baris audit harus memiliki ketiga referensi tersebut agar tampil.

---

## 7. Audit Trail
- Modul ini adalah penampil `audit_log`. Saat ini belum ada controller di `pos-admin` yang melakukan `INSERT` ke `audit_log` (data berasal dari seed/sync transaksi atau target pengembangan Fase 2).

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** Mewarisi aturan `/api/admin/**` (`ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, `CASHIER`).
- **Cakupan Data:** Belum memfilter otomatis berdasarkan `allowedSiteIds` atau `partnerId` pemanggil kecuali filter `?siteId=` dikirim eksplisit.
