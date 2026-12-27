# Modul: Dashboard

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Menyajikan ringkasan KPI operasional, penjualan, shift aktif, status terminal, promo berjalan, dan aktivitas audit terbaru sesuai role pengguna.
- **Endpoint API:** `GET /api/admin/dashboard` (`DashboardController`).
- **Tampilan UI:** `static/views/menus/dashboard.html`, `static/views/menus/dashboard/*.html`, `static/js/menus/dashboard.js`, `static/js/menus/dashboard/*.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas yang diagregasi:** `"user"`, `role`, `partner`, `user_site`, `user_unit`, `sales_tx`, `sales_tx_item`, `sales_tx_payment`, `shift`, `terminal`, `terminal_status`, `site`, `paymentmethod`, `brand`, `sku`, `promoitem`, `salesperson`, `txstatus`, `audit_log`, `unit`, `device`, `binset`, `customer`.

---

## 3. Status & Siklus Hidup
- **Transaksi terhitung omzet:** `sales_tx.txstatus_id = 1` (`COMPLETED` / `PAID`).
- **Void / Retur:** `txstatus_id = 2` (`VOID`), `txstatus_id = 3` (`RETURN`).
- **Shift aktif:** `shift_status = 'OPEN'`.
- **Terminal online:** `terminal.is_active = TRUE` dan `terminal_status.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'`.
- **Promo:** `Running` (`is_active = TRUE` dan `start_at <= now <= end_at`), `Pending` (`is_active = TRUE` dan `start_at > now`).

---

## 4. Aturan Bisnis & Validasi
- `resolveContext(Authentication)` membaca profil user (`LOWER(u.username) = LOWER(?)`), `allowedSiteIds` (`user_site`), dan `allowedUnitIds` (`user_unit`).
- Jika `authentication` kosong/blank, fallback ke `ADMIN`; jika row user tidak ditemukan, fallback ke authority pertama dengan scope kosong.
- Perhitungan metrik didispatch berdasarkan `roleCode` (`PARTNER`, `SUPERVISOR`, `MANAGER`, `CASHIER`, atau `default` / `ADMIN`).

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- Read-only (`GET` saja).

---

## 6. Pengingat & Catatan Teknis
- Pada `SUPERVISOR` dan `MANAGER`, jika `user_site` kosong, helper `buildInClause` mengembalikan klausa kosong sehingga menampilkan data seluruh site.
- Pada `PARTNER` jika `partnerId == null`, dan pada `CASHIER` jika `userId == null`, dashboard mengembalikan nilai nol/kosong.

---

## 7. Audit Trail
- Tidak menulis ke `audit_log`; dashboard `ADMIN` menampilkan 6 baris `audit_log` terbaru (`recentAudits`).

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** Dapat diakses oleh seluruh role web-admin (`/api/admin/**`).
- **Cakupan Data (*Data Scope*):**
  - `PARTNER`: dibatasi oleh `partner_id` pada `sales_tx_item`, `brand`, `sku`, `promoitem`, `salesperson`.
  - `SUPERVISOR`: dibatasi oleh `allowedSiteIds` (`user_site`) pada `sales_tx`, `terminal`, `shift`, `site`.
  - `MANAGER`: dibatasi oleh `allowedSiteIds` pada `sales_tx` & `site` (`runningPromosCount`/`pendingPromosCount` bersifat global).
  - `CASHIER`: dibatasi oleh `user_id` (`cashier_id`) pada `sales_tx` & `shift`.
  - `ADMIN` (default): agregasi global seluruh site beserta jumlah master & `attentionTerminals` (maks. 6).
