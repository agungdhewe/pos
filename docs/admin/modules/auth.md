# Modul: Auth & Session

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola autentikasi web admin (`pos-admin`), pemeriksaan dependensi startup (PostgreSQL & Redis), manajemen session, dan penyediaan konteks profil/izin user aktif.
- **Endpoint API:** `POST /login` (Spring Security), `GET /api/admin/me` (`AuthController`), `GET /api/admin/profile` & `POST /api/admin/profile/reset-password` (`ProfileController`), serta endpoint publik onboarding & reset password (`/api/public/onboarding/**`, `/api/public/password-reset/**`).
- **Tampilan UI:** `static/login.html` (termasuk tautan `"Lupa password?"` & notifikasi `?reset=success`, `?passwordChanged=success`), `static/forgot-password.html`, `static/reset-password.html`, `static/onboarding.html`, `static/views/menus/profile.html`, `static/index.html`, `static/js/core/cache.js`, `static/js/main.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `"user"` (`UserEntity`), `role` (`RoleEntity`).
- **Relasi & Foreign Key:** `"user".role_id -> role.role_id`, `"user".partner_id -> partner.partner_id`, `user_site`, `user_unit`, `role_menu`.
- **Aturan field & constraint:**
  - Password di-hash menggunakan `BCryptPasswordEncoder`.
  - `GET /api/admin/me` mencari user secara *case-insensitive* (`LOWER(u.username) = LOWER(?)`).

---

## 3. Status & Siklus Hidup
- **User aktif:** `"user".is_active` wajib `TRUE` agar dapat login; jika `FALSE` atau tidak ditemukan, Spring Security melempar `UsernameNotFoundException`.
- **Izin login web:** `role.allow_web_login` wajib `TRUE`; jika `FALSE` (mis. `CASHIER`), login ditolak dengan `DisabledException`.
- **Session:** Timeout `30m` (`spring.session.timeout: 30m`); penyimpanan dikendalikan `SPRING_SESSION_STORE_TYPE` (`redis` default, atau `none` untuk in-memory).

---

## 4. Aturan Bisnis & Validasi
- `StartupDependencyCheck` (`ApplicationRunner`) memverifikasi koneksi PostgreSQL (`conn.isValid(5)`) dan Redis (`PING == PONG` bila aktif) saat startup; jika gagal, aplikasi langsung berhenti (*fail-fast* dengan `IllegalStateException`).
- `csrf` dinonaktifkan pada `SecurityFilterChain`; header keamanan `X-Frame-Options: DENY` dan `X-Content-Type-Options: nosniff` diaktifkan. Endpoint publik yang diizinkan tanpa autentikasi: `/login.html`, `/onboarding.html`, `/forgot-password.html`, `/reset-password.html`, `/js/onboarding.js`, `/js/forgotPassword.js`, `/js/resetPassword.js`, `/js/core/passwordPolicy.js`, `/api/public/onboarding/**`, `/api/public/password-reset/**`, `/styles.css`, `/favicon.ico`, dan `/login` (lihat [onboarding.md](onboarding.md)).
- Listener `AuthenticationSuccessEvent` memperbarui `"user".last_login_at = CURRENT_TIMESTAMP` setiap login berhasil.
- **Rancangan Pembatasan Kesalahan Login (*Login Lockout* / Anti Brute-Force):**
  - **Konfigurasi via `.env` (tanpa *hardcode*):**
    - `APP_LOGIN_MAX_ATTEMPTS` (default `5`) — batas maksimum percobaan login gagal beruntun (`n`).
    - `APP_LOGIN_LOCK_DURATION_MINUTES` (default `5`) — durasi penundaan/penguncian sementara dalam menit.
  - **Penyimpanan *Horizontal-Scaling Safe*:** status percobaan gagal dan waktu kunci **dilarang hanya disimpan di memori instance (*in-memory*)**. Gunakan **Redis** dengan TTL otomatis (key per `LOWER(username)` dan opsional per `client IP` untuk mencegah *password spraying*). Bila profil `none` (tanpa Redis) dipakai saat development lokal, gunakan fallback kolom DB atau *store* terkonfigurasi.
  - **Mekanisme:**
    1. Saat `POST /login`, periksa terlebih dahulu apakah kombinasi `username` (dan/atau IP) sedang terkunci. Jika masih terkunci, tolak autentikasi dan arahkan ke `/login.html?locked&retryAfter=<detik>` (tanpa memproses `BCrypt` agar hemat CPU).
    2. Setiap kegagalan kredensial menaikkan counter gagal (`TTL = APP_LOGIN_LOCK_DURATION_MINUTES` menit). Saat mencapai `APP_LOGIN_MAX_ATTEMPTS`, akun/IP dikunci selama `APP_LOGIN_LOCK_DURATION_MINUTES` menit dan catat `LOGIN_LOCKED` ke `audit_log` (`site_id = NULL`, `terminal_id = NULL`).
    3. Saat login berhasil (`AuthenticationSuccessEvent`), counter gagal & status lockout langsung di-reset.
    4. Saat user berhasil mereset password melalui *Forgot Password*, counter gagal & status lockout user tersebut ikut di-reset agar bisa langsung login kembali.
  - **Tampilan UI (`login.html`):** menampilkan alert khusus untuk `?locked` beserta informasi waktu tunggu tersisa (berbeda dari pesan `?error` biasa).
- `GET /api/admin/me` mengembalikan profil user (`username`, `fullName`, `roleCode`, `roleName`, `partnerName`, `partnerId`), `roles`, `allowedSiteIds`, `allowedUnitIds`, `allowedMenus`, `menuGroups` (struktur menu terkelompok & terurut dari `menu_group`/`menu_item`), `allowViewItemCost`, `footerCopyright`, dan `buildTime`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Tidak berlaku (modul autentikasi & baca konteks sesi saja).

---

## 6. Pengingat & Catatan Teknis
- `pos-admin` menggunakan autentikasi terpisah dari `pos-api` dan `pos-desktop`.
- `login.html` menyimpan preferensi tema (`posadmin_theme`) dan *remember username* (`posadmin_remembered_user`) di `localStorage` browser.

---

## 7. Audit Trail
- Login/logout mencatat timestamp pada `"user".last_login_at` (dan saat user baru dengan `allow_web_login = TRUE` menyelesaikan onboarding, sesi dibuat otomatis dan `last_login_at` terisi).
- Alur lupa & reset password (`PublicPasswordResetController`) mencatat `PASSWORD_RESET` ke `audit_log` dan mewajibkan login ulang melalui `/login.html?reset=success` (lihat [onboarding.md](onboarding.md)).
- Rancangan *Login Lockout* mencatat `LOGIN_LOCKED` ke `audit_log` (`site_id = NULL`, `terminal_id = NULL`, `reason` berisi informasi percobaan gagal/durasi kunci & IP) ketika batas `APP_LOGIN_MAX_ATTEMPTS` tercapai.
- Alur ubah password mandiri di My Profile (`ProfileController`) mencatat `PASSWORD_CHANGED` ke `audit_log`, mengantrekan notifikasi ke `email_outbox`, dan mengakhiri sesi aktif menuju `/login.html?passwordChanged=success` (lihat [profile.md](profile.md)).
- Rencana halaman My Profile dan ganti password mandiri (termasuk pencatatan `PASSWORD_CHANGED`, notifikasi email via antrean `email_outbox`, logout otomatis, dan redirect ke `/login.html?passwordChanged=success`) didokumentasikan di [profile.md](profile.md).

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `/api/admin/**` mensyaratkan role `ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, atau `CASHIER`.
- **Cakupan Data:** `AuthController` mengembalikan `allowedSiteIds`, `allowedUnitIds`, `partnerId`, `allowedMenus`, dan `allowViewItemCost` milik user yang sedang login sebagai acuan UI dan modul lain.
