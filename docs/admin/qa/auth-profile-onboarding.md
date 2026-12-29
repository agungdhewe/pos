# QA Checklist: Auth, Lockout, Onboarding & My Profile

- **Acuan Spesifikasi:** [auth.md](../modules/auth.md), [onboarding.md](../modules/onboarding.md), [profile.md](../modules/profile.md)
- **Prasyarat:** Redis & SMTP sandbox (Mailpit/Mailhog) aktif, `APP_LOGIN_MAX_ATTEMPTS=5`, `APP_LOGIN_LOCK_DURATION_MINUTES=5`.

---

## 1. Login & Login Lockout

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `AUTH-01` | Login valid | Akun `ADMIN` aktif | Masukkan username & password benar | Berhasil masuk Dashboard; `last_login_at` terbarui | ` ` | |
| `AUTH-02` | Login salah di bawah batas (`< n`) | Akun aktif | Salah password 4 kali berturut-turut | Tetap tampil `?error` (username/password salah), belum terkunci | ` ` | |
| `AUTH-03` | Login salah mencapai batas (`n`) | Lanjutan `AUTH-02` | Salah password ke-5 kalinya | Akun terkunci 5 menit, redirect `/login.html?locked&retryAfter=...`, event `LOGIN_LOCKED` tercatat di `audit_log` | ` ` | |
| `AUTH-04` | Percobaan login saat terkunci | Akun sedang terkunci | Masukkan password yang **benar** saat masih masa lockout | Tetap ditolak dengan alert terkunci & sisa waktu tunggu | ` ` | |
| `AUTH-05` | Reset counter setelah sukses | Akun tidak terkunci | Salah 2 kali, lalu login dengan password benar, logout, salah 1 kali | Tidak langsung terkunci (counter sudah di-reset saat sukses) | ` ` | |
| `AUTH-06` | Lockout terbuka setelah reset password | Akun sedang terkunci | Selesaikan alur *Forgot Password* | Status lockout ter-reset; user bisa langsung login dengan password baru | ` ` | |

---

## 2. Invitation & Self-Onboarding User

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `ONB-01` | Invite role `PARTNER` tanpa partner | `ADMIN` | Pilih role `PARTNER`, kosongkan Partner, klik Kirim Undangan | Ditolak `400 Bad Request` | ` ` | |
| `ONB-02` | Invite role non-`PARTNER` dengan unit & site | `ADMIN` | Masukkan email baru, pilih role + `unitIds` + `siteIds` valid, kirim | HTTP `200` cepat (tidak menunggu SMTP), token `PENDING` tersimpan, job `USER_INVITATION` masuk `email_outbox`, email berisi tombol link + URL manual | ` ` | |
| `ONB-03` | Invite email sudah terdaftar | `ADMIN` | Masukkan email milik user aktif | Ditolak `409 Conflict` | ` ` | |
| `ONB-04` | Resend invitation | `ADMIN` | Klik Resend pada undangan `PENDING` | Token lama tidak berlaku lagi; email baru terkirim via `email_outbox`; status email tampil di list | ` ` | |
| `ONB-05` | Revoke invitation | `ADMIN` | Klik Revoke pada undangan `PENDING`, lalu buka link email | Status jadi `REVOKED`; halaman onboarding menolak token | ` ` | |
| `ONB-06` | Validasi username & strong password | Calon user di `/onboarding.html?token=...` | 1. Coba username yang sudah ada<br>2. Coba username > 30 char<br>3. Coba password < 8 char / tanpa huruf besar / angka / simbol / ada spasi | Check username menampilkan tidak tersedia; validasi password menolak input lemah | ` ` | |
| `ONB-07` | Onboarding sukses (role web login `TRUE`) | Calon user dengan token valid | Isi nama lengkap, username unik, strong password → Submit | Akun aktif, `user_unit`/`user_site` tersalin, `password_changed_at` terisi, `USER_ONBOARDED` tercatat di `audit_log`, otomatis masuk Dashboard | ` ` | |
| `ONB-08` | Onboarding sukses (role `CASHIER`) | Token undangan `CASHIER` | Selesaikan form onboarding | Akun aktif untuk `pos-desktop` (tampil info sukses tanpa masuk dashboard web) | ` ` | |
| `ONB-09` | Token dipakai ulang | Lanjutan `ONB-07` | Buka kembali link onboarding yang sama | Ditolak (token sudah `ACCEPTED`) | ` ` | |

---

## 3. Forgot Password & Reset Password

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `PWD-01` | Lookup username → masked email | Guest di `/forgot-password.html` | Klik "Lupa password?" di login, masukkan username valid | Muncul email yang di-*masking* (mis. `b***o@c***.co.id`) | ` ` | |
| `PWD-02` | Email tidak cocok | Lanjutan `PWD-01` | Masukkan email salah → klik Reset Password | Ditolak, tidak ada email yang dikirim | ` ` | |
| `PWD-03` | Request reset email valid | Lanjutan `PWD-01` | Masukkan email benar → klik Reset Password | Token tersimpan, email masuk `email_outbox` (berisi tombol link + URL copy-paste manual) | ` ` | |
| `PWD-04` | Token lama hangus saat request baru | User request reset 2x | Coba buka link email pertama | Link pertama tidak valid; hanya link terbaru yang valid | ` ` | |
| `PWD-05` | Konfirmasi reset password | User di `/reset-password.html?token=...` | Isi password baru sesuai kebijakan *strong password* & konfirmasi cocok | Berhasil, `password_changed_at` terbarui, `PASSWORD_RESET` tercatat di `audit_log`, tampil info sukses & tombol ke `/login.html?reset=success` (wajib login ulang) | ` ` | |

---

## 4. My Profile & Ubah Password Mandiri

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `PRF-01` | Trigger header kanan | User sudah login | Hover & klik nama user (dengan ikon user di kiri) di header kanan | Tidak bergaris bawah saat normal, *underline* saat hover, membuka halaman My Profile (*read-only*) | ` ` | |
| `PRF-02` | Informasi profil lengkap | Halaman My Profile | Periksa field | Nama lengkap, role, partner (bila ada), site, unit, `last_login_at`, dan `password_changed_at` tampil benar & tidak bisa diedit | ` ` | |
| `PRF-03` | Password lama salah | Modal Reset Password | Isi password lama salah + password baru valid | Ditolak `400 Bad Request` | ` ` | |
| `PRF-04` | Password baru sama dengan lama | Modal Reset Password | Isi password baru = password lama | Ditolak `400 Bad Request` | ` ` | |
| `PRF-05` | Ubah password berhasil | Modal Reset Password | Isi password lama benar + password baru kuat berbeda | `password_changed_at` terbarui, `PASSWORD_CHANGED` tercatat di `audit_log`, notifikasi masuk `email_outbox` (tanpa password plaintext!), sesi otomatis **logout** ke `/login.html?passwordChanged=success` | ` ` | |
| `PRF-06` | Status antrean `email_outbox` | Cek DB / Mailpit | Tunggu worker memproses | Baris `email_outbox` berubah ke `SENT` dan email notifikasi diterima user | ` ` | |
