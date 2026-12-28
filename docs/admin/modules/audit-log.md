# Modul: Audit Log

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Menyediakan pemantauan jejak audit (*audit trail*) operasi sensitif dari sistem POS.
- **Endpoint API:** `GET /api/admin/audit-logs` (opsional `page` & `size`) (`AuditLogController`).
- **Tampilan UI:** `static/views/menus/auditLog.html` & `static/js/menus/auditLog.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `audit_log` (`audit_id` `BIGINT PK`).
- **Relasi & Foreign Key:** `site_id` (`INTEGER`, nullable) dan `terminal_id` (`SMALLINT`, nullable) merujuk ke `site (site_id)` dan `terminal (terminal_id)`, serta `user_id` (`BIGINT NOT NULL`) merujuk ke `"user" (user_id)`. Query pada `AuditLogController` menggunakan `LEFT JOIN` ke `site`, `terminal`, dan `"user"`.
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
- `site_id` dan `terminal_id` bersifat `NULLABLE` (migrasi `V5__user_onboarding_and_password_reset.sql`) dan `AuditLogController` menggunakan `LEFT JOIN` ke `site`, `terminal`, dan `"user"` agar event web back-office (`USER_INVITED`, `USER_INVITE_RESENT`, `USER_INVITE_REVOKED`, `USER_ONBOARDED`, `PASSWORD_RESET`, `PASSWORD_CHANGED`, `MENU_GROUP_SAVED`, `MENU_GROUP_DELETED`, `MENU_ITEM_UPDATED`, `MENU_REORDERED`) tetap tampil di UI Audit Log meskipun tidak terikat ke terminal POS tertentu.

---

## 7. Audit Trail
- Modul ini adalah penampil `audit_log`. Selain data dari seed/sync transaksi POS, `AuditLogService` di `pos-admin` mencatat event web back-office (`USER_INVITED`, `USER_INVITE_RESENT`, `USER_INVITE_REVOKED`, `USER_ONBOARDED`, `PASSWORD_RESET`, `PASSWORD_CHANGED`, serta `MENU_GROUP_SAVED`, `MENU_GROUP_DELETED`, `MENU_ITEM_UPDATED`, `MENU_REORDERED` dari [menusidebar.md](menusidebar.md)) dengan `site_id = NULL` dan `terminal_id = NULL`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** Mewarisi aturan `/api/admin/**` (`ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, `CASHIER`).
- **Cakupan Data:** Belum memfilter otomatis berdasarkan `allowedSiteIds` atau `partnerId` pemanggil kecuali filter `?siteId=` dikirim eksplisit.
