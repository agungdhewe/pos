# QA Checklist: Menu Sidebar Management & Role

- **Acuan Spesifikasi:** [menusidebar.md](../modules/menusidebar.md), [role.md](../modules/role.md)
- **Prasyarat:** Akun `ADMIN` dan minimal 1 akun non-`ADMIN` (mis. `MARKETING` / `SUPERVISOR`).

---

## 1. Menu Sidebar Dinamis (Runtime)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `MNU-01` | Render terkelompok & terurut | `ADMIN` | Muat ulang halaman utama | Menu *pinned* (`Dashboard`) di paling atas; kelompok & item tampil sesuai `sort_order` | ` ` | |
| `MNU-02` | Auto-hide kelompok kosong | Role terbatas (mis. `PARTNER`) | Cek sidebar | Kelompok yang seluruh menunya tidak boleh diakses **tidak tampil** di sidebar | ` ` | |
| `MNU-03` | Pencarian sidebar & auto-expand | `ADMIN` | Ketik `"sku"` pada kolom cari menu | Filter lintas kelompok bekerja; kelompok berisi hasil otomatis terbuka (*expanded*) | ` ` | |
| `MNU-04` | Preferensi collapse tersimpan lokal | `ADMIN` | Tutup 1 kelompok, refresh browser | Status collapse tetap bertahan (`localStorage`) | ` ` | |
| `MNU-05` | Navigasi ke view non-sidebar (`My Profile`) | Semua role web | Klik nama user di header kanan | Pindah ke halaman My Profile tanpa error routing | ` ` | |

---

## 2. Halaman Menu Management (2 Tab)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `MNU-06` | Urutan grid sesuai kelompok & urutan menu | `ADMIN` | Buka menu **Menu Sidebar** → Tab **Menu & Akses Role** | Grid diurutkan: *pinned* dulu, lalu `group.sort_order`, lalu `menu.sort_order` | ` ` | |
| `MNU-07` | Proteksi menu mandatori `ADMIN` | `ADMIN` | Cek checkbox `ADMIN` pada `dashboard`, `user`, `role`, `menusidebar` | *Checked + disabled* dengan indikator **"Wajib"**; upaya cabut lewat API → `400 Bad Request` | ` ` | |
| `MNU-08` | Ubah label, icon, kelompok & urutan | `ADMIN` | Edit 1 menu & pindahkan kelompok, lalu refresh | Perubahan tersimpan, langsung tampak di sidebar setelah refresh, dan tercatat di `audit_log` | ` ` | |
| `MNU-09` | Validasi icon class | `ADMIN` | Kirim `icon_class` tidak valid (mis. `foo bar`) | Ditolak `400 Bad Request` | ` ` | |
| `MNU-10` | Tambah, edit & reorder `menu_group` | `ADMIN` | Buka Tab **Kelompok Menu**, tambah kelompok baru, ubah urutan | Tersimpan & urutan kelompok di sidebar ikut berubah | ` ` | |
| `MNU-11` | Guard hapus `menu_group` berisi menu | `ADMIN` | Coba hapus kelompok yang masih memiliki menu | Ditolak `409 Conflict` | ` ` | |
| `MNU-12` | Hapus `menu_group` kosong | `ADMIN` | Kosongkan/pindahkan semua menu, lalu hapus kelompok | Berhasil terhapus (`200`/`204`) & tercatat di `audit_log` | ` ` | |

---

## 3. Pengaturan Role (`role`)

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `ROL-01` | Pemetaan menu sudah dipindah dari Role | `ADMIN` | Buka menu **Role** | Halaman hanya mengelola flag `allow_web_login` & `allow_view_item_cost` (tidak ada centang `role_menu`) | ` ` | |
| `ROL-02` | Proteksi role `ADMIN` | `ADMIN` | Coba ubah flag role `ADMIN` | Ditolak `400 Bad Request` | ` ` | |
| `ROL-03` | Ubah flag `allow_web_login` & `allow_view_item_cost` | `ADMIN` | Matikan `allow_web_login` pada role test, lalu coba login | Login user dengan role tersebut langsung ditolak | ` ` | |

---

## 4. Catatan Temuan / Defect
| Defect ID | Referensi Test ID | Ringkasan Masalah | Severity | Status |
| :--- | :--- | :--- | :---: | :---: |
| | | | | |
