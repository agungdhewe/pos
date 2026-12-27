# Modul: Harga Khusus Site (`site-price` / `sku_branch_price`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola harga jual dan diskon khusus per site (`site`) serta periode berlaku tertentu yang menimpa (*override*) harga default pada `sku`.
- **Endpoint API:** `GET /api/admin/site-prices`, `POST /api/admin/site-prices`, `PUT /api/admin/site-prices/{siteId}/{skuId}`, `DELETE /api/admin/site-prices/{siteId}/{skuId}` (juga tersedia pada `/api/admin/branch-prices`) (`BranchPriceController`).
- **Tampilan UI:** `static/views/menus/sitePrice.html` & `static/js/menus/sitePrice.js`.

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `sku_branch_price` (kunci komposit pada `PUT`/`DELETE`: `(site_id, sku_id, effective_from)`).
- **Relasi & Foreign Key:** `site_id -> site.site_id`, `sku_id -> sku.sku_id`.

---

## 3. Status & Siklus Hidup
- `effective_from` (timestamp mulai berlaku; saat create otomatis diset ke `LocalDateTime.now().withNano(0)` jika tidak dikirim).
- `effective_to` (timestamp selesai berlaku, nullable).
- `sync_version` dinaikkan via `nextval('sku_sync_version_seq')` pada setiap perubahan.

---

## 4. Aturan Bisnis & Validasi
- `disctype` default `"NONE"` dan `discvalue` default `0` bila `null`.
- Saat ini controller belum memvalidasi nilai `disctype`, nilai negatif, maupun `effectiveTo < effectiveFrom` secara eksplisit.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete** (`DELETE /api/admin/site-prices/{siteId}/{skuId}?effectiveFrom=...`); mengembalikan `404 Not Found` jika baris tidak ditemukan.

---

## 6. Pengingat & Catatan Teknis
- Untuk `pos-desktop` (Firebird), harga yang sudah di-resolve untuk site & periode aktif disinkronkan langsung ke tabel `sku` lokal melalui `pos-api`.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:** `POST`, `PUT`, `DELETE` wajib `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`); `GET` dapat diakses role `/api/admin/**`.
- **Cakupan Data:** `GET` belum memfilter berdasarkan `allowedSiteIds`, `partnerId`, atau `allowedUnitIds`.
