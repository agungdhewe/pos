# Modul: Auth & Session

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola autentikasi web admin (`pos-admin`), pemeriksaan dependensi startup (PostgreSQL & Redis), manajemen session, dan penyediaan konteks profil/izin user aktif.
- **Endpoint API:** `POST /login` (Spring Security), `GET /api/admin/me` (`AuthController`).
- **Tampilan UI:** `static/login.html`, `static/index.html`, `static/js/core/cache.js`, `static/js/main.js`.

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
- `csrf` dinonaktifkan pada `SecurityFilterChain`; endpoint publik hanya `/login.html`, `/styles.css`, `/favicon.ico`, dan `/login`.
- Listener `AuthenticationSuccessEvent` memperbarui `"user".last_login_at = CURRENT_TIMESTAMP` setiap login berhasil.
- `GET /api/admin/me` mengembalikan profil user (`username`, `fullName`, `roleCode`, `roleName`, `partnerName`, `partnerId`), `roles`, `allowedSiteIds`, `allowedUnitIds`, `allowedMenus`, `allowViewItemCost`, `footerCopyright`, dan `buildTime`.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Tidak berlaku (modul autentikasi & baca konteks sesi saja).

---

## 6. Pengingat & Catatan Teknis
- `pos-admin` menggunakan autentikasi terpisah dari `pos-api` dan `pos-desktop`.
- `login.html` menyimpan preferensi tema (`posadmin_theme`) dan *remember username* (`posadmin_remembered_user`) di `localStorage` browser.

---

## 7. Audit Trail
- Belum menulis ke `audit_log` saat login/logout; hanya mencatat timestamp pada `"user".last_login_at`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `/api/admin/**` mensyaratkan role `ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, atau `CASHIER`.
- **Cakupan Data:** `AuthController` mengembalikan `allowedSiteIds`, `allowedUnitIds`, `partnerId`, `allowedMenus`, dan `allowViewItemCost` milik user yang sedang login sebagai acuan UI dan modul lain.
