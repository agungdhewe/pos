# Panduan & Indeks QA Test — `pos-admin`

Dokumen di folder ini berisi checklist pengujian manual/regresi untuk tim QA pada aplikasi **`pos-admin`** (Back-Office). Untuk checklist **`pos-desktop`**, gunakan folder terpisah `docs/desktop/qa/` saat Fase 3 berjalan.

---

## 1. Prasyarat Environment Pengujian
- Database PostgreSQL 18 berjalan dan migrasi Flyway sudah diterapkan.
- Redis berjalan (untuk session terdistribusi, *rate limiting*, dan *login lockout*).
- SMTP sandbox / mail catcher (mis. Mailpit/Mailhog) aktif untuk memverifikasi email dari antrean `email_outbox` (`USER_INVITATION`, `PASSWORD_RESET_LINK`, `PASSWORD_CHANGED_NOTIFY`).
- Parameter `.env` pengujian:
  - `APP_LOGIN_MAX_ATTEMPTS=5`
  - `APP_LOGIN_LOCK_DURATION_MINUTES=5`
  - `APP_PUBLIC_BASE_URL` sesuai URL environment QA.

> **Keamanan:** Jangan menuliskan password, token, atau secret asli di dokumen QA ini. Ambil kredensial akun pengujian dari *secret manager* / vault tim QA.

---

## 2. Daftar Akun Pengujian (Seed Dev/QA)
| Role | Contoh Username | Catatan Cakupan |
| :--- | :--- | :--- |
| `ADMIN` | `admin` | Akses penuh sistem, semua menu & konfigurasi |
| `SUPERVISOR` | `spv01` | Pengawasan operasional site tertentu (`user_site`) |
| `CASHIER` | *(kasir seed)* | `allow_web_login = FALSE` (harus ditolak di web admin) |
| `PARTNER` | *(partner A & partner B)* | Uji isolasi lintas partner (wajib punya 2 akun partner berbeda!) |
| `MANAGER` | *(manager seed)* | Akses lintas unit, approver `promoitem` global & `promopayment` |
| `MANAGER-UNIT` | *(manager unit seed)* | Approver `promoitem` sesuai `user_unit` |
| `MERCHANDISER` | *(merchandiser seed)* | Produk, kategori, harga, promo (`allow_view_item_cost = TRUE`) |
| `MARKETING` | *(marketing seed)* | Pembuat/pengaju `promopayment` (`allow_view_item_cost = FALSE`) |

---

## 3. Daftar Checklist QA
| File | Cakupan | Status |
| :--- | :--- | :--- |
| [_template.md](_template.md) | Template baku checklist QA | Tersedia |
| [auth-profile-onboarding.md](auth-profile-onboarding.md) | Login, Logout, Lockout, Invitation/Onboarding, Forgot/Reset Password, My Profile & Email Outbox | Tersedia |
| [security-rbac.md](security-rbac.md) | Matriks RBAC, isolasi `PARTNER`, anti-BOLA/IDOR, `allow_view_item_cost`, Audit Log | Tersedia |
| [master-data.md](master-data.md) | Unit, Partner, Brand, Group, Category, Season, SKU, Site, Site Type, Site Grade, Terminal, Payment Method, BIN Set, Device, Customer, Salesperson | Tersedia |
| [promo.md](promo.md) | `promoitem`, `promopayment`, `sitePrice`, jadwal anti-bentrok, exclude BIN, sharing cost | Tersedia |
| [sales-report-shift.md](sales-report-shift.md) | Sales, Shift, Dashboard, Laporan & Export CSV | Tersedia |
| [menu-sidebar-role.md](menu-sidebar-role.md) | Menu Management (`menu_group`, `menu_item`), reordering, menu mandatori `ADMIN`, Role flags | Tersedia |

---

## 4. Konvensi Status Pengujian
- **`PASS`** — sesuai *Expected Result*.
- **`FAIL`** — tidak sesuai (lampirkan ID tiket bug, screenshot, dan cuplikan response/log bila ada).
- **`BLOCKED`** — tidak bisa diuji karena prasyarat/bug lain.
- **`SKIP`** — tidak relevan untuk siklus rilis ini.
