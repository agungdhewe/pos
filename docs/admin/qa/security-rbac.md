# QA Checklist: Security, RBAC & Isolasi Data `PARTNER`

- **Acuan Spesifikasi:** [auth.md](../modules/auth.md), [role.md](../modules/role.md), [sales.md](../modules/sales.md), [report.md](../modules/report.md), [audit-log.md](../modules/audit-log.md)
- **Prasyarat:** Minimal 2 akun `PARTNER` berbeda (**Partner A** & **Partner B**), 1 transaksi **struk campur** (berisi item Partner A + Partner B / owned), serta akun `ADMIN`, `MANAGER`, `MARKETING`, `MERCHANDISER`, `CASHIER`.

---

## 1. Akses Endpoint Internal oleh Role `PARTNER` (Anti BOLA/IDOR)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `SEC-01` | Blokir daftar user | Login sebagai `PARTNER A` | Akses `GET /api/admin/users` & `GET /api/admin/users/1` | HTTP `403 Forbidden` | ` ` | |
| `SEC-02` | Blokir undangan user | Login sebagai `PARTNER A` | Akses `GET /api/admin/users/invitations` | HTTP `403 Forbidden` | ` ` | |
| `SEC-03` | Blokir audit log | Login sebagai `PARTNER A` | Akses `GET /api/admin/audit-logs` | HTTP `403 Forbidden` | ` ` | |
| `SEC-04` | Blokir data PII customer | Login sebagai `PARTNER A` | Akses `GET /api/admin/customers` | HTTP `403 Forbidden` | ` ` | |
| `SEC-05` | Blokir shift, device & terminal | Login sebagai `PARTNER A` | Akses `GET /api/admin/shifts`, `/devices`, `/terminals` | HTTP `403 Forbidden` | ` ` | |
| `SEC-06` | Blokir manajemen menu & role | Login sebagai `PARTNER A` | Akses `GET /api/admin/menus`, `/menu-groups`, `/roles` | HTTP `403 Forbidden` | ` ` | |
| `SEC-07` | Blokir `promopayments` | Login sebagai `PARTNER A` | Akses `GET /api/admin/promopayments` | HTTP `403 Forbidden` | ` ` | |
| `SEC-08` | Isolasi master `partner` | Login sebagai `PARTNER A` | Akses `GET /api/admin/partners` & `GET /api/admin/partners/{idPartnerB}` | List hanya memuat Partner A; akses ID Partner B → `403 Forbidden` | ` ` | |

---

## 2. Isolasi Data `PARTNER` pada Sales & Report

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `SEC-09` | List transaksi hanya milik partner | Login sebagai `PARTNER A` | Buka menu Sales / `GET /api/admin/sales?page=0` | Hanya tampil transaksi yang memiliki item `partner_id = Partner A` | ` ` | |
| `SEC-10` | Detail transaksi milik partner lain | Login sebagai `PARTNER A` | Akses `GET /api/admin/sales/{txHanyaPartnerB}` | HTTP `403 Forbidden` | ` ` | |
| `SEC-11` | **Struk campur** (Partner A + Partner B/owned) | Login sebagai `PARTNER A` | Akses `GET /api/admin/sales/{txCampur}` | Hanya tampil baris `items` milik Partner A & subtotal miliknya; item Partner B/owned & `net_amount` global **tidak muncul** | ` ` | |
| `SEC-12` | Summary laporan untuk partner | Login sebagai `PARTNER A` | Akses `GET /api/admin/reports/summary` | `bySite` dihitung dari `sales_tx_item` milik Partner A saja; `byCashier`, `byPaymentMethod`, dan `shifts` kosong/disembunyikan | ` ` | |
| `SEC-13` | Export CSV laporan untuk partner | Login sebagai `PARTNER A` | Download `GET /api/admin/reports/sales/export` | File CSV hanya memuat data/subtotal item milik Partner A | ` ` | |
| `SEC-14` | Isolasi master `sku`, `brand`, `promoitem` | Login sebagai `PARTNER A` | Akses list & detail SKU/Brand/Promo milik Partner B | Tidak muncul di list; akses langsung ID milik Partner B → `403 Forbidden` | ` ` | |

---

## 3. Otorisasi Role Khusus & Web Security

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `SEC-15` | `CASHIER` tidak bisa login web | Akun `CASHIER` aktif | Login di `/login.html` | Ditolak login (pesan error akses web tidak diizinkan) | ` ` | |
| `SEC-16` | Separation of Duties approval promo | `MARKETING` / `PARTNER` | Ajukan `promopayment`/`promoitem`, lalu coba approve dengan akun pengaju yang sama | Ditolak `403 Forbidden` | ` ` | |
| `SEC-17` | `allow_view_item_cost` | `MARKETING` (`FALSE`) vs `MERCHANDISER` (`TRUE`) | Cek response `/api/admin/me` dan tampilan data SKU | `MARKETING` mendapat `allowViewItemCost=false` (harga pokok disembunyikan); `MERCHANDISER` `true` | ` ` | |
| `SEC-18` | Anti-XSS pada parameter URL login | Guest | Buka `/login.html?locked&retryAfter=<script>alert(1)</script>` | Tidak ada alert/eksekusi script | ` ` | |
| `SEC-19` | Header keamanan HTTP | Guest / Login | Cek response header `/login.html` dan `/api/admin/me` | Ada `X-Content-Type-Options: nosniff` dan `X-Frame-Options: DENY` | ` ` | |
| `SEC-20` | Audit log event non-POS | `ADMIN` | Buka menu Audit Log setelah invite, onboarding, reset password, dan lockout | Event `USER_INVITED`, `USER_ONBOARDED`, `PASSWORD_RESET`, `PASSWORD_CHANGED`, `LOGIN_LOCKED` tampil meski `site_id`/`terminal_id` kosong | ` ` | |
