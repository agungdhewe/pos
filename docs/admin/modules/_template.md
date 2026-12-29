# Modul: <Nama Modul>

> **Catatan:** Salin template ini ke `docs/admin/modules/<nama-modul>.md` dan hapus catatan placeholder sebelum digunakan.

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** *(jelaskan peran modul di `pos-admin`)*
- **Endpoint API:** *(`/api/admin/...`)*
- **Tampilan UI:** *(`static/views/menus/<nama>.html` & `static/js/menus/<nama>.js`)*

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** *(nama tabel, primary key, sequence/generator)*
- **Relasi & Foreign Key:** *(tabel induk, tabel anak, join table)*
- **Aturan field & constraint:** *(unique constraint, panjang karakter, default value, tipe khusus)*

---

## 3. Status & Siklus Hidup
- *(Daftar field status seperti `is_active`, `txstatus_id`, `shift_status`, `scheduleStatus`, atau status komputasi seperti Online/Warning/Offline serta transisinya)*

---

## 4. Aturan Bisnis & Validasi
- *(Validasi input backend & UI, aturan kalkulasi, auto-filtering, dan kondisi error HTTP `400`/`404`/`409`)*

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- *(Apakah mendukung delete, soft delete via `is_active`, atau hard delete dengan guard FK `409 Conflict` / read-only)*

---

## 6. Pengingat & Catatan Teknis
- **Aksi Dialog View:** *(mis. `Edit`, `Approve`, `Return`, `Reject`, atau *read-only* tanpa footer; ikuti standar di `docs/admin/business-rules.md` bagian 6)*
- *(Catatan sinkronisasi `sync_version` / `pos-api` / `pos-desktop`, perilaku UI khusus, dan hal-hal yang perlu diwaspadai saat pengembangan)*

---

## 7. Audit Trail
- *(Operasi apa yang dicatat ke `audit_log`, atau catatan jika modul belum/tidak menulis ke `audit_log`)*

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint (`@PreAuthorize` / `SecurityConfig`):** *(role yang boleh read/write/delete)*
- **Cakupan Data (*Data Scope*):** *(apakah dibatasi oleh `unit_id`, `site_id`, `partner_id`, atau `user_id`, dan akses menu `role_menu`)*
