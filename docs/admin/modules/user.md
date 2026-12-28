# Modul: User Management

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola akun pengguna (`pos-admin` dan `pos-desktop`), role, password/PIN, serta cakupan akses Unit Bisnis dan Site per pengguna.
- **Endpoint API:** `GET /api/admin/users`, `GET /api/admin/users/{id}`, `POST /api/admin/users`, `DELETE /api/admin/users/{id}` (`UserController`).
- **Tampilan UI:** `static/views/menus/user.html` & `static/js/menus/user.js` (termasuk tab/section **Undangan User** & modal **Undang User** — lihat [onboarding.md](onboarding.md)).

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `"user"` (`UserEntity`, PK `user_id` via `GREATEST(nextval('user_id_seq'), MAX(user_id)+1)`).
- **Relasi & Foreign Key:**
  - `"user".role_id -> role.role_id`
  - `"user".partner_id -> partner.partner_id` (`ON DELETE RESTRICT`)
  - Join table `user_unit (user_id, unit_id)` (`ON DELETE CASCADE`)
  - Join table `user_site (user_id, site_id)` (`ON DELETE CASCADE`)
  - Direferensikan oleh `shift.cashier_id`, `sales_tx.cashier_id`, `sales_tx.approved_by`, dan `audit_log.user_id`.
- **Aturan field & constraint:**
  - `username` unik (`UNIQUE`); `email` unik *case-insensitive* bila tidak kosong (`uq_user_email_lower`).
  - `passwordHash` dan `pinHash` bersifat `@JsonProperty(WRITE_ONLY)`; output API hanya mengembalikan boolean `hasPassword` dan `hasPin`.
  - `password_changed_at` otomatis diperbarui setiap kali password di-set atau diubah melalui `UserController`, onboarding, forgot password, maupun [My Profile](profile.md).
  - **Rencana penambahan kolom (terkait [profile.md](profile.md) & [onboarding.md](onboarding.md)):** `password_changed_at` (`TIMESTAMP NULL`) untuk mencatat waktu terakhir password di-set/diubah/direset (ditampilkan pada halaman My Profile dan opsional pada detail pengguna).

---

## 3. Status & Siklus Hidup
- `is_active` (`boolean`, default `true` saat create bila `null`).
- `sync_version` otomatis dinaikkan (`COALESCE(MAX(sync_version), 0) + 1`) setiap kali `POST /api/admin/users` menyimpan perubahan.

---

## 4. Aturan Bisnis & Validasi
- `username` dan `fullName` wajib non-blank; `roleId` wajib diisi (`400 Bad Request`).
- **Aturan Role Partner** (divalidasi di `UserController` dan trigger DB `trg_user_partner_role_check`):
  - Jika role adalah `PARTNER` (`role_code = 'PARTNER'`, fallback `roleId == 4`), `partnerId` **wajib diisi** (`400`).
  - Jika role selain `PARTNER`, `partnerId` **wajib `null`** (`400`).
- **Aturan Role `MANAGER`:**
  - Apabila role yang dipilih adalah `MANAGER`, pemilihan **Unit (`user_unit`) dinonaktifkan (*disabled*) dan dikosongkan** di UI (serta tidak disimpan/dikosongkan di backend), karena otomatis akan mengelola **semua unit**.
- `email` opsional (string kosong diubah ke `null`); jika diisi wajib cocok pola `^[^@\s]+@[^@\s]+\.[^@\s]+$` (`400`).
- **Password & PIN:** jika diisi dan belum diawali `"$2a$"`, di-hash dengan `BCryptPasswordEncoder`; jika kosong/null saat update, hash lama dipertahankan. Tidak ada validasi panjang minimum di controller.
- **Relasi `user_unit` & `user_site`:** diganti penuh secara transaksional (`DELETE` lalu `INSERT` ID unik non-null).
- **Aturan Keselarasan `user_site` terhadap `user_unit`:**
  - Pemilihan site yang dikelola (`siteIds`) **wajib berdasarkan unit yang dipilih (`unitIds`)** — user tidak boleh memilih/menyimpan site yang tidak termasuk dalam cakupan unitnya (tidak memiliki irisan di `site_unit`).
  - Jika `unitIds` diisi, backend wajib memvalidasi setiap `siteId` berada pada `site_unit` untuk salah satu `unitIds` terpilih (`400 Bad Request` jika tidak cocok); jika `unitIds` diubah/dikurangi di UI, pilihan site yang tidak lagi masuk cakupan unit harus otomatis tersaring/direset.
- Duplikasi `username` atau `email` mengembalikan `409 Conflict`; update `userId` tidak ditemukan mengembalikan `404 Not Found`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/users/{id}`) yang otomatis menghapus `user_unit` dan `user_site` (`ON DELETE CASCADE`).
- Jika user sudah pernah direferensikan di `shift`, `sales_tx`, atau `audit_log`, penghapusan ditolak dengan `409 Conflict` (gunakan `is_active = false` untuk menonaktifkan).

---

## 6. Pengingat & Catatan Teknis
- Pencarian `username` pada `GET /api/admin/users` mencocokkan kolom `username` **atau** `email` (*case-insensitive* `LIKE`).
- `GET /api/admin/users/{id}` menyertakan ringkasan `totalShifts`, `totalSalesTx`, serta daftar `units` dan `sites`.

---

## 7. Audit Trail
- Perubahan CRUD langsung di `UserController` belum mencatat otomatis ke `audit_log`.
- Alur undangan user (`USER_INVITED`, `USER_INVITE_RESENT`, `USER_INVITE_REVOKED`) pada `UserInvitationController` dan aktivasi akun mandiri (`USER_ONBOARDED`) pada `PublicOnboardingController` sudah tercatat otomatis ke `audit_log` melalui `AuditLogService` (lihat [onboarding.md](onboarding.md)).
- Rencana fitur ganti password mandiri user login (`PASSWORD_CHANGED`) didokumentasikan di [profile.md](profile.md).

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST` dan `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses oleh 5 role yang diizinkan `/api/admin/**`.
- **Cakupan Data:** Endpoint `GET` belum menerapkan filter otomatis berdasarkan `partnerId` / `allowedSiteIds` / `allowedUnitIds` pemanggil (hanya filter opsional via query parameter).
