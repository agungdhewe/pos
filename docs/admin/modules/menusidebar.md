# Modul: Menu Sidebar & Management Menu

> **Status:** Sudah diimplementasikan (`V7__menu_sidebar_and_groups.sql`, `MenuSidebarController`, `AuthController`, dan UI dinamis `menusidebar.html`/`menusidebar.js`).

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Menggantikan daftar menu sidebar yang sebelumnya *hardcoded* di `static/index.html` menjadi menu dinamis yang **terkelompok**, **terurut**, dan **terkendali aksesnya per role**. Pengaturan pemetaan akses menu per role (`role_menu`) dipindahkan dari modul [role.md](role.md) ke modul ini.
- **Endpoint API:**
  - `GET /api/admin/menus` — daftar lengkap menu & kelompok sesuai urutan `group.sort_order`, `menu.sort_order` beserta role yang memiliki akses.
  - `PUT /api/admin/menus/{menuId}` — mengubah `menuLabel`, `iconClass`, `groupId`, `sortOrder`, `isActive`, dan daftar `roleIds` (dengan proteksi menu mandatori `ADMIN`).
  - `PUT /api/admin/menus/reorder` — menyimpan urutan baru & perpindahan kelompok secara *batch* (transaksional).
  - `GET /api/admin/menu-groups` — daftar kelompok menu terurut berdasarkan `sort_order`.
  - `POST /api/admin/menu-groups` — membuat atau memperbarui kelompok menu.
  - `DELETE /api/admin/menu-groups/{groupId}` — menghapus kelompok menu (ditolak `409 Conflict` bila masih memiliki menu).
  - `GET /api/admin/me` — diperluas mengembalikan struktur `menuGroups` / `allowedMenuTree` yang sudah difilter sesuai role user aktif (sambil mempertahankan array `allowedMenus` untuk kompatibilitas).
- **Tampilan UI:**
  - `static/views/menus/menusidebar.html` & `static/js/menus/menusidebar.js` (halaman **Menu Management** dengan tab **Menu & Akses Role** dan **Kelompok Menu**).
  - Sidebar dinamis pada `static/index.html` dirender dari respons `/api/admin/me` menggunakan helper `template.js` (tanpa markup HTML inline).

---

## 2. Entitas, Relasi & Aturan Data
Mengikuti standar `GEMINI.md`: primary key bertipe integer (`SMALLINT`), tanpa string PK, dan setiap tabel/kolom baru wajib disertai `COMMENT ON TABLE` / `COMMENT ON COLUMN`.

### A. Tabel `menu_group` (Kelompok Menu)
| Kolom | Tipe | Keterangan |
| :--- | :--- | :--- |
| `group_id` | `SMALLINT PK` | `DEFAULT nextval('menu_group_id_seq')` |
| `group_code` | `VARCHAR(30) NOT NULL UNIQUE` | Kode unik internal kelompok (mis. `TRANSACTION`, `MASTER_PRODUCT`) |
| `group_name` | `VARCHAR(60) NOT NULL` | Nama kelompok yang tampil di header sidebar |
| `icon_class` | `VARCHAR(50)` | Class ikon Bootstrap Icons (mis. `bi-box-seam`), dipilih dari *whitelist* |
| `sort_order` | `SMALLINT NOT NULL DEFAULT 100` | Urutan tampil kelompok di sidebar (semakin kecil semakin atas) |
| `is_collapsible` | `BOOLEAN NOT NULL DEFAULT TRUE` | Menentukan apakah kelompok dapat di-expand/collapse |
| `default_expanded` | `BOOLEAN NOT NULL DEFAULT FALSE` | Status awal kelompok saat sidebar pertama kali dibuka |
| `is_active` | `BOOLEAN NOT NULL DEFAULT TRUE` | Jika `FALSE`, seluruh kelompok disembunyikan dari sidebar |

### B. Tabel `menu_item` (Master Menu Sidebar)
| Kolom | Tipe | Keterangan |
| :--- | :--- | :--- |
| `menu_id` | `SMALLINT PK` | `DEFAULT nextval('menu_id_seq')` |
| `menu_key` | `VARCHAR(50) NOT NULL UNIQUE` | Key teknis yang terhubung ke file view/JS (`static/views/menus/<key>.html`) |
| `menu_label` | `VARCHAR(80) NOT NULL` | Label yang tampil di sidebar & judul halaman |
| `icon_class` | `VARCHAR(50)` | Class ikon Bootstrap Icons |
| `group_id` | `SMALLINT NULL` | FK -> `menu_group(group_id) ON DELETE RESTRICT`. `NULL` = **Pinned di atas tanpa kelompok** (mis. `Dashboard`) |
| `sort_order` | `SMALLINT NOT NULL DEFAULT 100` | Urutan menu di dalam kelompoknya (atau di area pinned) |
| `is_admin_mandatory` | `BOOLEAN NOT NULL DEFAULT FALSE` | Jika `TRUE`, menu **wajib selalu dimiliki role `ADMIN`** (tidak dapat di-unselect/nonaktifkan dari `ADMIN`) |
| `is_active` | `BOOLEAN NOT NULL DEFAULT TRUE` | Status tampil menu secara global |

### C. Relasi `role_menu` (Dipindahkan pengelolaannya dari modul Role)
- Tetap menggunakan tabel `role_menu (role_id, menu_key)` dengan FK tambahan `menu_key REFERENCES menu_item(menu_key) ON DELETE CASCADE` agar integritas data terjaga.

---

## 3. Status & Siklus Hidup
- **Menu *Pinned* (`group_id IS NULL`):** selalu muncul di bagian paling atas sidebar sebelum kelompok mana pun (diurutkan berdasarkan `menu_item.sort_order`).
- **Kelompok Kosong:** di sidebar, apabila tidak ada satu pun menu aktif di dalam kelompok yang boleh diakses oleh role user, header kelompok **otomatis disembunyikan**.
- **Pencarian Sidebar:** saat user mengetik di `#sidebarMenuSearch`, filter berjalan lintas semua kelompok dan kelompok yang memiliki hasil cocok otomatis di-*expand*.
- **Preferensi Expand/Collapse:** status buka/tutup per kelompok disimpan di `localStorage` browser per user sebagai preferensi tampilan lokal.

---

## 4. Aturan Bisnis & Validasi
- **Urutan Grid & Sidebar:**
  1. Menu tanpa kelompok (`group_id IS NULL`) tampil paling atas, diurutkan berdasarkan `menu_item.sort_order ASC`.
  2. Kelompok aktif diurutkan berdasarkan `menu_group.sort_order ASC, group_id ASC`.
  3. Di dalam tiap kelompok, menu diurutkan berdasarkan `menu_item.sort_order ASC, menu_id ASC`.
- **Proteksi Menu Mandatori Role `ADMIN`:**
  - Daftar awal menu mandatori `ADMIN`: `dashboard`, `user`, `role`, `menusidebar` (dapat dikonfigurasi di migrasi DB).
  - Pada **UI**: checkbox akses `ADMIN` untuk menu dengan `is_admin_mandatory = TRUE` tampil *checked* + *disabled* dengan indikator `"Wajib"`.
  - Pada **Backend**: tolak `400 Bad Request` apabila request mencoba mencabut akses `ADMIN` pada menu mandatori, atau mencoba menonaktifkan (`is_active = FALSE`) menu yang berstatus `is_admin_mandatory = TRUE`.
- **`menu_key` bersifat read-only dari UI:** Admin hanya boleh mengubah label, icon, kelompok, urutan, status aktif, dan role akses. Pembuatan/penghapusan `menu_key` dilakukan melalui migrasi DB karena terikat langsung dengan file frontend & route API.
- **Validasi Icon:** `icon_class` divalidasi terhadap regex/whitelist `^bi-[a-z0-9-]+$` agar aman dari injeksi class CSS sembarangan.
- **Validasi Kelompok:** `group_code` dan `group_name` wajib non-blank dan unik (`409 Conflict` bila duplikat).
- **Dampak ke Modul [role.md](role.md):**
  - Halaman `role` disederhanakan menjadi pengelolaan flag role saja (`allow_web_login`, `allow_view_item_cost`).
  - Pengaturan centang `role_menu` dipindahkan sepenuhnya ke halaman **Menu Management**.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **`menu_item`:** Tidak mendukung *hard delete* dari UI; gunakan `is_active = FALSE` (kecuali menu mandatori `ADMIN`).
- **`menu_group`:** Mendukung *hard delete* **hanya jika tidak ada `menu_item` yang mengacu ke kelompok tersebut**. Jika masih ada menu di dalamnya, tolak dengan `409 Conflict` dan minta admin memindahkan menu terlebih dahulu.

---

## 6. Saran Pengelompokan Awal (25 Menu Saat Ini + `menusidebar` + `promopayment`)

| Urutan | Kelompok (`group_code`) | Icon | Menu |
| :---: | :--- | :--- | :--- |
| 0 | *(Pinned — tanpa kelompok)* | — | `Dashboard` *(Wajib ADMIN)* |
| 1 | **Operasional** (`TRANSACTION`) | `bi-receipt` | `Sales`, `Shift` |
| 2 | **Master Produk** (`MASTER_PRODUCT`) | `bi-box-seam` | `Unit`, `Partner`, `Brand`, `Group`, `Category`, `Season`, `Master SKU` |
| 3 | **Toko & Perangkat** (`STORE_POS`) | `bi-shop` | `Site`, `Site Type`, `Site Grade`, `Terminal`, `Payment Method`, `BIN Set`, `Device` |
| 4 | **Promo & Harga** (`PROMO_PRICE`) | `bi-tags` | `Promo Item`, `Promo Payment`, `Harga per Site` |
| 5 | **Pengguna & Akses** (`PEOPLE_ACCESS`) | `bi-shield-lock` | `User` *(Wajib ADMIN)*, `Role` *(Wajib ADMIN)*, `Menu Sidebar` *(Wajib ADMIN)*, `Salesperson`, `Customer` |
| 6 | **Laporan & Audit** (`REPORT_AUDIT`) | `bi-bar-chart-line` | `Laporan`, `Audit Log` |

---

## 7. Pengingat & Catatan Teknis
- **Single Source of Truth Menu:** Daftar menu di sidebar `index.html` dirender dinamis dari `/api/admin/me`; perubahan urutan/kelompok/akses langsung berlaku setelah refresh atau reload sesi tanpa deploy ulang.
- **Keamanan Backend:** `role_menu` tetap hanya mengatur tampilan/navigasi UI. Otorisasi endpoint API tetap wajib ditegakkan oleh `SecurityConfig` dan `@PreAuthorize` di masing-masing controller.
- **Kemudahan Reordering di UI:** Sediakan tombol naik/turun (`↑`/`↓`) atau input angka `sort_order` (dan opsional drag-and-drop ringan tanpa library eksternal) + endpoint `PUT /api/admin/menus/reorder` yang atomik.
- **Audit Trail:** Rencanakan pencatatan ke `audit_log` untuk aksi `MENU_GROUP_SAVED`, `MENU_GROUP_DELETED`, `MENU_ITEM_UPDATED`, dan `MENU_REORDERED` (`site_id = NULL`, `terminal_id = NULL`).

---

## 8. Dampak ke Modul & Komponen Lain (Checklist Implementasi)
- **Dampak langsung (wajib diubah):**
  - **[role.md](role.md) (`RoleController.java`, `role.html`, `role.js`):** Hapus pengaturan centang `role_menu` dari modul Role (dipindahkan ke Menu Management); sisakan hanya `allow_web_login` dan `allow_view_item_cost`.
  - **[auth.md](auth.md) (`AuthController.java`):** Perluas `GET /api/admin/me` agar mengembalikan `menuGroups` / `allowedMenuTree` terurut & terkelompok, sambil tetap mempertahankan array `allowedMenus`.
  - **Shell & Core Frontend (`index.html`, `cache.js`, `router.js`, `main.js`):**
    - `index.html`: ganti `<ul id="adminTabs">` *hardcoded* dengan container kosong untuk render dinamis.
    - `cache.js`: simpan `menuGroups` / `allowedMenuTree` di samping `state.allowedMenus`.
    - `router.js`: sesuaikan query `#adminTabs .nav-link` agar *active state*, `#tabTitleIcon`, serta navigasi ke view non-sidebar (seperti `profile`) tetap berjalan normal.
    - `main.js`: render kelompok collapsible, *auto-hide* kelompok kosong, simpan state expand/collapse di `localStorage`, dan *auto-expand* saat `#sidebarMenuSearch` aktif.
  - **[audit-log.md](audit-log.md):** Catat event `MENU_GROUP_SAVED`, `MENU_GROUP_DELETED`, `MENU_ITEM_UPDATED`, dan `MENU_REORDERED` (`site_id = NULL`, `terminal_id = NULL`).
  - **Migrasi DB (`shared-db/migrations/`):** Buat tabel `menu_group` & `menu_item`, seed awal 6 kelompok + 26 menu (25 eksisting + `menusidebar`), dan tambahkan FK `role_menu.menu_key -> menu_item.menu_key`.
- **Dampak tidak langsung (perlu dijaga kompatibilitasnya):**
  - **[dashboard.md](dashboard.md) (`dashboard.js`):** Tetap mengandalkan `state.allowedMenus.includes(tabKey)`.
  - **[category.md](category.md), [group.md](group.md), [season.md](season.md):** Pastikan seed `role_menu` hanya memberikan akses `ADMIN` pada kelompok **Master Produk**.
  - **[profile.md](profile.md):** Tidak masuk `menu_item` (dibuka dari header kanan); pastikan `router.js` mendukung view tanpa tombol sidebar.
- **Tidak terpengaruh:** `pos-api` dan `pos-desktop`.

---

## 9. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** Seluruh endpoint tulis (`POST`, `PUT`, `DELETE`) pada `/api/admin/menus/**` dan `/api/admin/menu-groups/**` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`).
- **Cakupan Data:** Global (seluruh menu & kelompok sistem). Saat runtime, setiap user hanya menerima menu yang terpetakan pada `role_menu` miliknya melalui `/api/admin/me`.
