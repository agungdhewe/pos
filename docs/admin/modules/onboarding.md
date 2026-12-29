# Modul: User Onboarding & Password Reset

> **Status:** Sudah diimplementasikan (`V5__user_onboarding_and_password_reset.sql`, `UserInvitationController`, `PublicOnboardingController`, `PublicPasswordResetController`).

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola proses undangan (*invitation*) calon pengguna baru oleh `ADMIN`, penerimaan undangan & aktivasi akun mandiri (*self-onboarding*), serta alur lupa/reset password dari halaman login.
- **Endpoint API (Admin — wajib `ROLE_ADMIN`):**
  - `POST /api/admin/users/invitations` — membuat dan mengirim undangan ke email calon user.
  - `GET /api/admin/users/invitations` — melihat daftar undangan (filter opsional `status`, `email`, `roleId`, `partnerId`).
  - `POST /api/admin/users/invitations/{id}/resend` — menerbitkan ulang token baru & mengirim ulang email undangan (token lama otomatis tidak berlaku).
  - `POST /api/admin/users/invitations/{id}/revoke` — membatalkan undangan yang masih `PENDING`.
- **Endpoint API (Publik — diizinkan di `SecurityConfig`, wajib *rate limiting*):**
  - `GET /api/public/onboarding?token=...` — mengambil ringkasan undangan (`roleName`, `partnerName` bila ada, `maskedEmail`, `expiresAt`).
  - `GET /api/public/onboarding/check-username?token=...&username=...` — mengecek ketersediaan username.
  - `POST /api/public/onboarding/complete` — menyelesaikan onboarding, membuat akun di `"user"`, menyalin cakupan `user_unit` & `user_site`, dan menandai undangan `ACCEPTED`.
  - `POST /api/public/password-reset/lookup` — menerima `username` dan mengembalikan email yang di-*masking* bila user aktif & memiliki email.
  - `POST /api/public/password-reset/request` — memverifikasi email lengkap terhadap `username`, lalu mengirim link reset password.
  - `GET /api/public/password-reset/validate?token=...` — memvalidasi status & masa berlaku token reset.
  - `POST /api/public/password-reset/confirm` — menyimpan password baru, menandai token terpakai, dan mencatat ke `audit_log`.
- **Tampilan UI:**
  - `static/onboarding.html` & `static/js/onboarding.js` (halaman penerimaan undangan).
  - `static/forgot-password.html` & `static/js/forgotPassword.js` (request reset password).
  - `static/reset-password.html` & `static/js/resetPassword.js` (form reset password baru).
  - Tab/section **Undangan User** pada `static/views/menus/user.html` & `static/js/menus/user.js`.
  - Tautan `"Lupa password?"` pada `static/login.html`.

---

## 2. Entitas, Relasi & Aturan Data
Mengikuti standar `GEMINI.md`: primary key wajib bertipe integer (`BIGINT`), token acak **tidak boleh disimpan plaintext** (hanya disimpan hash `SHA-256`), dan setiap tabel/kolom baru wajib memiliki `COMMENT ON TABLE` / `COMMENT ON COLUMN`.

- **Tabel `user_invitation`** (`invitation_id BIGINT PK`, `DEFAULT nextval('user_invitation_id_seq')`):
  - `email VARCHAR(100) NOT NULL`
  - `role_id SMALLINT NOT NULL REFERENCES role(role_id)`
  - `partner_id INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT` (wajib untuk role `PARTNER`, wajib `NULL` untuk role selain `PARTNER`)
  - `token_hash CHAR(64) NOT NULL UNIQUE` (SHA-256 hex dari token `SecureRandom` 32 byte Base64URL)
  - `status VARCHAR(20) NOT NULL DEFAULT 'PENDING'` (`PENDING`, `ACCEPTED`, `EXPIRED`, `REVOKED`)
  - `expires_at TIMESTAMP NOT NULL` (default 24–72 jam, configurable)
  - `invited_by BIGINT NOT NULL REFERENCES "user"(user_id)`
  - `accepted_user_id BIGINT REFERENCES "user"(user_id)`
  - `accepted_at TIMESTAMP`
  - `created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
  - `updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
  - Unique partial index: `(LOWER(email)) WHERE status = 'PENDING'` (mencegah duplikasi undangan aktif untuk email yang sama).
- **Tabel `user_invitation_unit`** (cakupan unit saat invite):
  - `invitation_id BIGINT NOT NULL REFERENCES user_invitation(invitation_id) ON DELETE CASCADE`
  - `unit_id INTEGER NOT NULL REFERENCES unit(unit_id) ON DELETE CASCADE`
  - `PRIMARY KEY (invitation_id, unit_id)`
- **Tabel `user_invitation_site`** (cakupan site saat invite):
  - `invitation_id BIGINT NOT NULL REFERENCES user_invitation(invitation_id) ON DELETE CASCADE`
  - `site_id INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE`
  - `PRIMARY KEY (invitation_id, site_id)`
- **Tabel `password_reset_token`** (`reset_id BIGINT PK`, `DEFAULT nextval('password_reset_id_seq')`):
  - `user_id BIGINT NOT NULL REFERENCES "user"(user_id) ON DELETE CASCADE`
  - `token_hash CHAR(64) NOT NULL UNIQUE` (SHA-256 hex dari token `SecureRandom` 32 byte Base64URL)
  - `expires_at TIMESTAMP NOT NULL` (default 30–60 menit, configurable)
  - `used_at TIMESTAMP` (single-use; terisi saat token dipakai)
  - `request_ip VARCHAR(45)` (IP pemohon untuk keperluan audit/keamanan)
  - `created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
- **Penyesuaian `audit_log` (diperlukan untuk event web back-office):**
  - `audit_log.site_id` dan `audit_log.terminal_id` diubah menjadi `NULLABLE` karena aksi undangan, onboarding, dan reset password dari `pos-admin` tidak terikat ke site/terminal POS tertentu.
  - Query pada `AuditLogController` disesuaikan menggunakan `LEFT JOIN` ke `site` dan `terminal` agar event non-POS tetap tampil di UI Audit Log.

---

## 3. Status & Siklus Hidup
- **Status `user_invitation.status`:**
  - `PENDING` → dibuat oleh `ADMIN` dan email terkirim; dapat di-*resend* (token diperbarui) atau di-*revoke*.
  - `ACCEPTED` → user berhasil menyelesaikan onboarding; akun `"user"` terbuat dan token tidak dapat dipakai ulang.
  - `EXPIRED` → melewati `expires_at` saat divalidasi/dipakai.
  - `REVOKED` → dibatalkan oleh `ADMIN` (atau digantikan oleh undangan baru/resend).
- **Status `password_reset_token`:**
  - Aktif bila `used_at IS NULL` dan `expires_at > CURRENT_TIMESTAMP`.
  - Setelah digunakan (`used_at` terisi) atau melewati `expires_at`, token tidak berlaku lagi.
  - Saat user meminta link reset baru yang valid, seluruh token reset aktif sebelumnya milik user tersebut wajib dinonaktifkan/dihapus agar hanya token terbaru yang valid.

---

## 4. Aturan Bisnis & Validasi

### A. Undangan oleh Admin (*Invite*)
- `email` wajib diisi, dinormalisasi (`trim`), dan cocok pola `^[^@\s]+@[^@\s]+\.[^@\s]+$` (`400 Bad Request`).
- Jika `email` sudah terdaftar pada `"user"` (`LOWER(email)`), tolak dengan `409 Conflict`.
- `roleId` wajib dipilih dan harus ada di tabel `role`.
- **Aturan Role `PARTNER` (dipertahankan dari modul User):**
  - Jika role adalah `PARTNER` (`role_code = 'PARTNER'`), `partnerId` **wajib diisi** (`400 Bad Request`).
  - Jika role selain `PARTNER`, `partnerId` **wajib `null`** dan dinonaktifkan di UI (`400 Bad Request`).
- **Aturan Cakupan Unit & Site (`unitIds` & `siteIds`) saat Invite:**
  - Admin dapat memilih `unitIds` dan `siteIds` opsional saat membuat undangan.
  - Jika role yang diundang adalah `MANAGER`, `unitIds` dinonaktifkan di UI dan dikosongkan di backend (mengelola semua unit).
  - Jika `unitIds` dan `siteIds` keduanya diisi, backend wajib memvalidasi bahwa seluruh `siteId` berada dalam `site_unit` untuk salah satu `unitIds` yang dipilih (`400 Bad Request` bila tidak cocok).
- **Email Undangan:**
  - Konten email (HTML + teks biasa) memuat informasi role (dan partner bila ada), tombol CTA link ke `/onboarding.html?token=<rawToken>`, **URL lengkap untuk copy-paste manual** jika tombol tidak berfungsi, serta informasi masa berlaku link.
  - **Wajib via `email_outbox` (async worker):** `UserInvitationController.invite` dan `resend` **dilarang** memanggil SMTP sinkron di dalam `@Transactional`. Simpan token `user_invitation` dan entri antrean `email_outbox` (`template_type = 'USER_INVITATION'`) dalam transaksi DB yang sama agar koneksi HikariCP tidak tertahan, *retry* otomatis aktif, dan aman multi-instance (lihat [profile.md](profile.md)).
  - Daftar `GET /api/admin/users/invitations` menyertakan status pengiriman email terakhir dari `email_outbox` (`PENDING` / `PROCESSING` / `SENT` / `FAILED`) agar admin tetap mendapat visibilitas status di UI.

### B. Halaman Onboarding User
- Menampilkan informasi undangan: diundang sebagai **Role** tertentu, dan untuk **Partner** tertentu (apabila ada).
- Input wajib:
  - **Nama Lengkap:** non-blank, maksimal 100 karakter.
  - **Username:** non-blank, maksimal **30 karakter**, tanpa spasi (pola disarankan: `^[A-Za-z0-9._-]{3,30}$`), unik *case-insensitive* di tabel `"user"`. UI melakukan pengecekan ketersediaan *real-time* (debounced) ke `/api/public/onboarding/check-username`, dan backend wajib memvalidasi ulang secara atomik saat submit (`409 Conflict` bila sudah dipakai).
  - **Password:** wajib memenuhi kebijakan *strong password* (lihat poin D di bawah).
- **Setelah berhasil:**
  - Buat record baru di `"user"` (`is_active = TRUE`, `role_id`, `partner_id`, `email`, `full_name`, `username`, `password_hash` dengan `BCryptPasswordEncoder`, `password_changed_at = CURRENT_TIMESTAMP`, naikkan `sync_version`).
  - Salin `user_invitation_unit` → `user_unit` dan `user_invitation_site` → `user_site` dalam satu transaksi DB.
  - Ubah status `user_invitation` menjadi `ACCEPTED`, isi `accepted_user_id` & `accepted_at`.
  - Catat ke `audit_log` (`action = 'USER_ONBOARDED'`).
  - **Navigasi akhir:**
    - Bila `role.allow_web_login = TRUE`: buat sesi Spring Security dan arahkan user langsung ke Dashboard (`/`).
    - Bila `role.allow_web_login = FALSE` (mis. `CASHIER`): tampilkan halaman sukses bahwa akun sudah aktif dan dapat digunakan untuk login di `pos-desktop`.

### C. Lupa & Reset Password
- Dari `login.html`, user mengklik **"Lupa password?"** menuju `/forgot-password.html`.
- **Langkah 1 (Username → Masked Email):**
  - User memasukkan `username`.
  - Backend mencari user aktif yang memiliki email terdaftar (case-insensitive) dan mengembalikan email yang sudah di-*masking* (contoh: `budi.santoso@company.co.id` → `b***o@c***.co.id`).
- **Langkah 2 (Verifikasi Email → Kirim Link):**
  - User memasukkan alamat email lengkap dan menekan **Reset Password**.
  - Bila email cocok secara *case-insensitive*, server membuat `password_reset_token`, menonaktifkan token lama milik user tersebut, dan **mengantrekan email ke `email_outbox`** (`template_type = 'PASSWORD_RESET_LINK'`, **bukan** SMTP sinkron di dalam `@Transactional`) berisi tombol link ke `/reset-password.html?token=<rawToken>` serta **URL lengkap untuk copy-paste manual** jika tombol tidak berfungsi.
  - Bila email tidak cocok, tolak tanpa mengirim email dan wajib dilindungi *rate limiting* agar tidak disalahgunakan untuk menebak email.
- **Langkah 3 (Reset Password Baru):**
  - User membuka link `/reset-password.html?token=...`; frontend memvalidasi token terlebih dahulu.
  - User mengisi **Password Baru** dan **Konfirmasi Password** (harus sama dan memenuhi kebijakan *strong password*).
  - **Setelah berhasil:**
    - Update `"user".password_hash` (BCrypt), `password_changed_at = CURRENT_TIMESTAMP`, `updated_at`, dan naikkan `sync_version`.
    - Isi `password_reset_token.used_at = CURRENT_TIMESTAMP`.
    - Catat ke `audit_log` (`action = 'PASSWORD_RESET'`, `entity_name = 'user'`, `entity_id = user_id`, `user_id = user_id`).
    - Tampilkan pesan bahwa password telah berhasil direset dan tombol kembali ke **`/login.html?reset=success`** (**user wajib login ulang** dengan password baru; sesi tidak dibuat otomatis).

### D. Kebijakan Strong Password (Onboarding & Reset Password)
- Panjang **minimal 8 karakter** (configurable via `app.security.password.min-length`, default `8`).
- Wajib mengandung kombinasi:
  - Minimal 1 huruf kecil (`a-z`)
  - Minimal 1 huruf besar (`A-Z`)
  - Minimal 1 angka (`0-9`)
  - Minimal 1 tanda baca / simbol (`!@#$%^&*()_+-=[]{}|;:'",.<>?/` dll.)
- **Tidak boleh mengandung spasi** atau whitespace (`\s`).
- Divalidasi di frontend (indikator checklist real-time) **dan** wajib divalidasi ulang di backend (`400 Bad Request` bila tidak memenuhi).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **`user_invitation`:** Tidak dihapus secara fisik (*no hard delete*) untuk menjaga jejak siapa mengundang siapa. Pembatalan dilakukan dengan mengubah `status = 'REVOKED'`.
- **`password_reset_token`:** Bersifat historis/audit; token lama cukup ditandai terpakai/dihapus saat kedaluwarsa oleh job pembersihan berkala (jika diperlukan di masa depan).

---

## 6. Pengingat & Catatan Teknis
- **Dependensi Email:** `pos-admin/build.gradle` perlu menambahkan `org.springframework.boot:spring-boot-starter-mail`. Konfigurasi SMTP (`SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, alamat pengirim, dan `APP_PUBLIC_BASE_URL`) wajib diambil dari environment variable / `.env`, tidak boleh hardcoded di repo.
- **Keamanan Token:** Token mentah hanya dikirim lewat email; database hanya menyimpan `SHA-256(rawToken)` dalam kolom `token_hash`. Gunakan perbandingan aman & query parameterized.
- **Anti Brute-Force & Enumerasi:** Terapkan *rate limiting* pada endpoint `/api/public/onboarding/**` dan `/api/public/password-reset/**` (idealnya berbasis Redis agar siap *horizontal scaling*). Karena alur lupa password menampilkan email yang di-*masking* dari `username`, pembatasan request per IP/username sangat penting untuk mencegah *user enumeration*.
- **Anti XSS & Frontend Modular:** Ikuti standar `GEMINI.md` — Vanilla HTML/CSS/ES6+ Modules tanpa framework eksternal, jangan gunakan `innerHTML` untuk data dari API/input user (gunakan `textContent` / `template.js`).
- **Sinkronisasi ke `pos-desktop`:** Pembuatan user baru (onboarding) dan reset password wajib menaikkan `"user".sync_version` agar delta sync ke `pos-api`/`pos-desktop` tetap akurat.
- **Dokumentasi Terkait:** `docs/admin/modules/user.md`, `docs/admin/modules/auth.md`, `docs/admin/modules/audit-log.md`, dan [profile.md](profile.md) (penggunaan bersama `PasswordPolicyValidator`, `passwordPolicy.js`, serta pembaruan `"user".password_changed_at` saat onboarding dan reset password).

---

## 7. Audit Trail
Operasi berikut wajib dicatat ke `audit_log` (dengan `site_id = NULL`, `terminal_id = NULL` bila berasal dari web `pos-admin`):
- `USER_INVITED` — saat `ADMIN` membuat/mengirim undangan user (`user_id` = admin pengundang, `entity_name = 'user_invitation'`, `entity_id = invitation_id`).
- `USER_INVITE_RESENT` — saat `ADMIN` mengirim ulang undangan.
- `USER_INVITE_REVOKED` — saat `ADMIN` membatalkan undangan.
- `USER_ONBOARDED` — saat calon user berhasil mengaktifkan akun (`user_id` = user baru, `entity_name = 'user'`, `entity_id = user_id`).
- `PASSWORD_RESET` — saat user berhasil mereset password melalui link email (`user_id` = user pemilik akun, `entity_name = 'user'`, `entity_id = user_id`).

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Manajemen Undangan (`/api/admin/users/invitations/**`):** Wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`).
- **Endpoint Publik (`/api/public/onboarding/**`, `/api/public/password-reset/**`):** Diizinkan tanpa autentikasi di `SecurityConfig`, dilindungi oleh validasi token acak (`token_hash`), masa berlaku token, single-use flag, dan *rate limiting*.
- **Cakupan Data (`user_unit`, `user_site`, `partner_id`):** Ditentukan oleh `ADMIN` saat membuat undangan dan divalidasi penuh di server saat invite maupun saat penyelesaian onboarding (bukan hanya di UI).
