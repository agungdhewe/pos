# Modul: My Profile

> **Status:** Sudah diimplementasikan (`V6__profile_and_email_outbox.sql`, `ProfileController`, `EmailOutboxService`, `EmailOutboxWorker`).

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Menyediakan halaman profil mandiri (*read-only*) bagi pengguna `pos-admin` yang sedang login serta fitur **Reset Password** mandiri dengan verifikasi password lama, pencatatan audit log, notifikasi email latar belakang (*background queue*), dan logout otomatis.
- **Endpoint API (terautentikasi — semua role yang diizinkan login web):**
  - `GET /api/admin/profile` — mengambil data profil lengkap user yang sedang login (termasuk daftar `units`, `sites`, `lastLoginAt`, dan `passwordChangedAt`).
  - `POST /api/admin/profile/reset-password` — memverifikasi password lama, memvalidasi kebijakan *strong password*, memperbarui password, mencatat ke `audit_log`, memasukkan notifikasi email ke antrean `email_outbox`, dan mengakhiri sesi aktif (*logout*).
- **Tampilan UI:**
  - Trigger pada header kanan `static/index.html`: ikon user (`bi-person-circle`) di sebelah kiri nama user; teks tanpa dekorasi (`text-decoration: none`) dan menampilkan garis bawah (`text-decoration: underline`) saat *hover*.
  - View modular di dalam shell `pos-admin` (tanpa menambah item di sidebar): `static/views/menus/profile.html` & `static/js/menus/profile.js`.
  - Notifikasi sukses di `static/login.html` untuk parameter `?passwordChanged=success`.

---

## 2. Entitas, Relasi & Aturan Data

### A. Penambahan Kolom pada Tabel `"user"`
- `password_changed_at TIMESTAMP NULL` — mencatat waktu terakhir password di-set / diubah / direset (baik melalui My Profile, Forgot Password, Onboarding, maupun Admin).
  - Wajib disertai `COMMENT ON COLUMN "user".password_changed_at IS '...'`.

### B. Tabel Antrean Email Latar Belakang (`email_outbox`)
Sesuai aturan *horizontal scaling* pada `GEMINI.md`, antrean email **dilarang hanya disimpan di memori instance (*in-memory*)**. Gunakan tabel outbox di PostgreSQL (*transactional outbox pattern*) agar aman berjalan multi-instance dan atomik dengan transaksi perubahan password.

- **Primary key:** `outbox_id BIGINT PRIMARY KEY DEFAULT nextval('email_outbox_id_seq')` (wajib integer).
- **Kolom:**
  - `recipient_email VARCHAR(100) NOT NULL`
  - `template_type VARCHAR(40) NOT NULL` (`PASSWORD_CHANGED_NOTIFY`, `USER_INVITATION`, `PASSWORD_RESET_LINK`)
  - `subject VARCHAR(200) NOT NULL`
  - `payload_json TEXT NOT NULL` *(atau `JSONB`)* — parameter dinamis untuk render template email (tanpa menyimpan password plaintext)
  - `status VARCHAR(20) NOT NULL DEFAULT 'PENDING'` (`PENDING`, `PROCESSING`, `SENT`, `FAILED`)
  - `attempt_count SMALLINT NOT NULL DEFAULT 0`
  - `max_attempts SMALLINT NOT NULL DEFAULT 5`
  - `next_attempt_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
  - `last_error VARCHAR(500)`
  - `created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
  - `sent_at TIMESTAMP`
- **Index:** `(status, next_attempt_at)` untuk pengambilan antrean yang efisien oleh worker.
- Wajib disertai `COMMENT ON TABLE email_outbox` dan `COMMENT ON COLUMN`.

### C. Relasi Profil yang Ditampilkan (*Read-Only*)
- `"user"` (`full_name`, `username`, `email`, `last_login_at`, `password_changed_at`)
- `role` (`role_code`, `role_name`)
- `partner` (`partner_name` — ditampilkan bila ada)
- `user_unit` -> `unit` (`unit_code`, `unit_name` — tampilkan *"Semua Unit"* bila kosong / role `MANAGER`)
- `user_site` -> `site` (`site_code`, `site_name` — tampilkan *"Semua Site"* bila kosong)

---

## 3. Status & Siklus Hidup

### A. Status `email_outbox.status`
- `PENDING` → baru dimasukkan dalam transaksi DB yang sama dengan reset password.
- `PROCESSING` → sedang diklaim oleh worker background menggunakan `SELECT ... FOR UPDATE SKIP LOCKED` (aman untuk multi-instance tanpa pengiriman ganda).
- `SENT` → email berhasil dikirim via SMTP (`sent_at` terisi).
- `FAILED` → gagal sementara (dijadwalkan ulang dengan *exponential backoff* lewat `next_attempt_at` selama `attempt_count < max_attempts`) atau gagal permanen bila mencapai `max_attempts`.

### B. Alur Reset Password di My Profile
1. User klik nama user di header kanan → halaman My Profile terbuka (read-only).
2. User klik tombol **Reset Password** → modal/form konfirmasi terbuka.
3. User mengisi **Password Lama**, **Password Baru**, dan **Konfirmasi Password Baru**.
4. Backend memvalidasi password lama & kebijakan password baru, lalu dalam satu transaksi:
   - Memperbarui `"user".password_hash`, `password_changed_at`, `updated_at`, dan menaikkan `sync_version`.
   - Mencatat `PASSWORD_CHANGED` ke `audit_log`.
   - Menambahkan baris ke `email_outbox` (`template_type = 'PASSWORD_CHANGED_NOTIFY'`) bila user memiliki `email`.
5. Setelah transaksi *commit*, backend menginvalidasi sesi aktif (logout) di Redis/Spring Session.
6. Frontend mengarahkan user ke `/login.html?passwordChanged=success` agar login kembali menggunakan password baru.

---

## 4. Aturan Bisnis & Validasi
- **Otorisasi pemilik akun:** Endpoint selalu mengambil identitas user dari `Authentication` (sesi server), **tidak pernah** menerima `userId` atau `username` dari request body (anti BOLA/IDOR).
- **Verifikasi Password Lama:** `oldPassword` wajib diisi dan cocok dengan `"user".password_hash` menggunakan `PasswordEncoder.matches(...)` (`400 Bad Request` bila salah).
- **Kebijakan Strong Password (selaras dengan [onboarding.md](onboarding.md)):**
  - Minimal **8 karakter** (configurable via `app.security.password.min-length`).
  - Wajib kombinasi huruf kecil (`a-z`), huruf besar (`A-Z`), angka (`0-9`), dan tanda baca/simbol.
  - Tidak boleh mengandung spasi / whitespace (`\s`).
  - `confirmPassword` wajib sama dengan `newPassword`.
  - `newPassword` **tidak boleh sama** dengan `oldPassword` (`400 Bad Request`).
- **Tampilan *Read-Only*:** Seluruh informasi profil hanya baca; user tidak dapat mengubah `fullName`, `role`, `partner`, `unit`, atau `site` dari halaman ini.
- **Background Worker Email:** Memproses `email_outbox` secara periodik (polling interval configurable) dengan klaim baris atomik (`FOR UPDATE SKIP LOCKED`) sehingga response HTTP reset password tidak terblokir oleh latensi SMTP.
- **Keamanan Email Notifikasi:** Email hanya berisi informasi bahwa password akun telah diubah, waktu perubahan, dan imbauan menghubungi Admin bila bukan user yang melakukan. **Dilarang** menyertakan password lama maupun baru di email maupun payload `email_outbox`.
- **Rate Limiting:** Terapkan pembatasan percobaan `POST /api/admin/profile/reset-password` per user/IP untuk mencegah *brute-force* password lama dari sesi yang ditinggalkan.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Tidak berlaku untuk halaman profil (read-only + ubah password).
- Data `email_outbox` yang sudah `SENT` dapat dibersihkan secara berkala oleh job retensi (bila diperlukan di masa depan) untuk menjaga ukuran tabel tetap ramping.

---

## 6. Pengingat & Catatan Teknis
- **Perubahan Header `static/index.html`:** Ganti `#navbarUserName` statis menjadi elemen interaktif (button/link) dengan ikon `<i class="bi bi-person-circle"></i>` di sebelah kiri nama user, class CSS `text-decoration-none` saat normal dan `text-decoration-underline` saat `:hover`.
- **Kompatibilitas dengan [onboarding.md](onboarding.md):**
  - Gunakan helper validasi *strong password* yang sama di backend & frontend.
  - Gunakan tabel `email_outbox` dan worker yang sama untuk seluruh pengiriman email (`PASSWORD_CHANGED_NOTIFY`, `USER_INVITATION`, `PASSWORD_RESET_LINK`).
- **Logout & Multi-Session:** Pastikan `SecurityContextLogoutHandler` / invalidasi Redis Session dipanggil setelah reset password berhasil.
- **Sinkronisasi ke `pos-desktop`:** Reset password wajib menaikkan `"user".sync_version` agar perubahan `password_hash` ikut ter-sync ke kasir.
- **Anti XSS & CSRF:** Ikuti standar `GEMINI.md` — Vanilla HTML/CSS/ES6+ Modules, tanpa `innerHTML` untuk data API, dan gunakan `template.js` / `textContent`.

---

## 7. Audit Trail
- Wajib mencatat ke `audit_log` saat reset password berhasil:
  - `action = 'PASSWORD_CHANGED'`
  - `entity_name = 'user'`
  - `entity_id = <user_id>`
  - `user_id = <user_id>`
  - `site_id = NULL`, `terminal_id = NULL` (memerlukan penyesuaian `audit_log` menjadi `NULLABLE` + `LEFT JOIN` di `AuditLogController`, lihat [audit-log.md](audit-log.md)).
  - `reason = 'Self reset password via My Profile'`

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** Dapat diakses oleh seluruh role yang diizinkan login ke Web Admin (`allow_web_login = TRUE` / `/api/admin/**`).
- **Cakupan Data:** Ketat hanya pada akun milik user yang sedang terautentikasi (`Authentication.getName()`). Tidak ada akses ke profil atau reset password milik user lain dari endpoint ini.
