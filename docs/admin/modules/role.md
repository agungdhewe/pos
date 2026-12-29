# Modul: Role & Menu Access

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola daftar role RBAC, izin login web (`allow_web_login`), dan izin melihat harga pokok (`allow_view_item_cost`). Pemetaan akses menu sidebar per role (`role_menu`) dikelola melalui modul [Menu Sidebar](menusidebar.md).
- **Endpoint API:** `GET /api/admin/roles`, `PUT /api/admin/roles/{id}/permissions` (`RoleController`).
- **Tampilan UI:** `static/views/menus/role.html` & `static/js/menus/role.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `role` (`RoleEntity`, PK `role_id` `SMALLINT`), `role_menu (role_id, menu_key)` (`ON DELETE CASCADE`).
- **Role bawaan:**
  - `1=ADMIN` (akses penuh sistem)
  - `2=SUPERVISOR` (pengawasan operasional site)
  - `3=CASHIER` (kasir POS desktop)
  - `4=PARTNER` (principal konsinyasi)
  - `5=MANAGER` (manajer lintas unit / pusat; berwenang melakukan **approval `promoitem` yang berlaku untuk semua unit** `unit_id IS NULL`)
  - `6=MANAGER-UNIT` *(Rancangan Baru)* (manajer per unit bisnis; berwenang melakukan **approval `promoitem` khusus untuk `unit_id` yang terdaftar pada `user_unit`-nya**)
  - `8=MARKETING` (`allow_web_login = TRUE`, `allow_view_item_cost = FALSE`; pembuat/requestor `promopayment` — lihat [promopayment.md](promopayment.md))
  - `7=MERCHANDISER` *(Rancangan Baru)* (tim merchandising / pengelolaan produk, kategori, harga, dan promo; detail cakupan akses & menu mengikuti pengaturan `role_menu` / `user_unit` / `user_site`)
  - `8=MARKETING` *(Rancangan Baru)* (tim marketing; berwenang **membuat, mengedit draft, dan mengajukan `promopayment`** yang kemudian disetujui oleh `MANAGER`, lihat [promopayment.md](promopayment.md))
- **Aturan field & constraint:**
  - `role_code` unik (maks. 20 karakter), `role_name` maks. 50 karakter.
  - `role_menu` ber-PK komposit `(role_id, menu_key)`.

---

## 3. Status & Siklus Hidup
- Tidak ada status aktif/nonaktif per role.
- `allow_web_login`: `TRUE` untuk `ADMIN`, `SUPERVISOR`, `PARTNER`, `MANAGER`, `MANAGER-UNIT` *(rancangan)*, `MERCHANDISER` *(rancangan)*, `MARKETING` *(rancangan)*; `FALSE` untuk `CASHIER` (default `V16`).
- `allow_view_item_cost`: `TRUE` untuk `ADMIN`, `MANAGER`, `MANAGER-UNIT` *(rancangan)*, dan `MERCHANDISER` *(rancangan)*; `FALSE` untuk `SUPERVISOR`, `CASHIER`, `PARTNER`, `MARKETING` *(rancangan)*.

---

## 4. Aturan Bisnis & Validasi
- `PUT /api/admin/roles/{id}/permissions` bersifat transaksional (`@Transactional`):
  - Jika `id` tidak ditemukan → `404 Not Found`.
  - Jika `role_code` adalah `ADMIN` → ditolak `400 Bad Request` (*hak akses role `ADMIN` bersifat permanen*).
  - Memperbarui `allowWebLogin` dan `allowViewItemCost` (pengaturan `role_menu` dikelola oleh `MenuSidebarController` di [menusidebar.md](menusidebar.md)).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Tidak ada endpoint create atau delete role; role bersifat tetap dari migrasi database.

---

## 6. Pengingat & Catatan Teknis
- `role_menu` dikembalikan melalui `/api/admin/me` (`allowedMenus`) untuk memfilter tampilan menu di frontend (`cache.js`, `main.js`, `dashboard.js`).
- Penegakan otorisasi backend tetap bertumpu pada `SecurityConfig` dan `@PreAuthorize` per controller, bukan dari `role_menu`.

---

## 7. Audit Trail
- Belum ada pencatatan otomatis ke `audit_log` saat mengubah izin role.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `PUT /{id}/permissions` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET /api/admin/roles` dapat diakses role yang terautentikasi di `/api/admin/**` (termasuk `MANAGER-UNIT`, `MERCHANDISER`, dan `MARKETING` setelah ditambahkan ke `SecurityConfig`).
- **Cakupan Data:** Global (seluruh role). Untuk `MANAGER-UNIT`, pembatasan unit dilakukan melalui `user_unit` dan divalidasi di modul terkait (seperti `promoitem`).

