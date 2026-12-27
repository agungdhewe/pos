# Modul: Promo (`promoitem`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola aturan promo terpusat (`ITEM_DISC`, `TX_DISC`, `BUY_X_GET_Y` / GWP / PWP, dan `BUNDLE`) beserta cakupan Unit, Partner konsinyasi, Multi-Brand, Site, target SKU/Kategori/Unit/Brand, serta Tier Qty/Member.
- **Endpoint API:** `/api/admin/promoitems` (juga `/api/admin/promos`): `GET /`, `GET /{id}/details`, `GET /target-options`, `POST /`, `DELETE /{id}`, serta mutasi item (`/{id}/items`, `/{id}/items/{itemId}`), site (`/{id}/sites`), dan tier (`/{id}/tiers`, `/{id}/tiers/{tierId}`) (`PromoController`).
- **Tampilan UI:** `static/views/menus/promoitem.html` & `static/js/menus/promoitem.js` (dialog 4 tab: *Info & Skema Promo*, *Item Promo*, *Scope Site*, *Tier Qty / Member*).

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `promoitem` (`PromoEntity`, PK `promoitem_id`).
- **Tabel anak (`ON DELETE CASCADE`):**
  - `promoitem_brand` — cakupan multi-brand (jika kosong = semua brand sesuai irisan Unit & Partner).
  - `promoitem_site` — cakupan site spesifik (jika kosong = Nasional / semua site sesuai cakupan Unit & Brand).
  - `promoitem_target` (`target_type`: `UNIT` | `BRAND` | `CATEGORY` | `SKU`, `target_code`, `min_qty`, `item_role`: `TRIGGER` | `REWARD`).
  - `promoitem_tier` (`min_qty`, `customer_tier`: `ALL` | `REGULAR` | `MEMBER` | `VIP`, `discount_type`, `discount_value`).
- **Relasi & Foreign Key:** `promoitem.unit_id -> unit.unit_id` (opsional), `promoitem.partner_id -> partner.partner_id` (opsional).
- **Aturan field & constraint:** `promoitem_code` unik (maks. `30`), `promoitem_name` (maks. `100`), `priority` default `100`, `is_combinable` default `false`, `min_tx_amount` default `0`, `item_match_mode` default `MIX_MATCH`, `trigger_qty` default `1`, `reward_qty` default `0`, `discount_type` default `NONE`, `discount_value` default `0`.

---

## 3. Status & Siklus Hidup
- **`is_active`** (`boolean`, default `true`).
- **`scheduleStatus`** (dihitung dinamis dari `start_at` dan `end_at`):
  1. **`RUNNING`** *(hijau)* — `start_at <= CURRENT_TIMESTAMP <= end_at`
  2. **`PENDING`** *(kuning)* — `start_at > CURRENT_TIMESTAMP`
  3. **`FINISH`** *(abu-abu)* — `end_at < CURRENT_TIMESTAMP` (di grid UI baris dibuat *greyed out* kecuali kolom Aksi)
- **`sync_version`** dinaikkan (`COALESCE(MAX(sync_version), 0) + 1`) setiap simpan promo maupun mutasi item, site, atau tier.

---

## 4. Aturan Bisnis & Validasi

### A. Tipe Promo & Skema Benefit
| Tipe Promo | Kegunaan Utama | Skema Benefit yang Didukung |
| :--- | :--- | :--- |
| **`ITEM_DISC`** | Diskon langsung pada item/SKU/kategori/brand tertentu. | `RATE` (%) + opsional `max_discount_amount` (Cap), `VALUE` (Rp) |
| **`TX_DISC`** | Diskon total transaksi/struk berdasarkan minimum belanja. | `RATE` (%) + opsional `max_discount_amount` (Cap), `VALUE` (Rp) |
| **`BUY_X_GET_Y`** | Beli X dapat Y, **GWP** (*Gift With Purchase*), dan **PWP** (*Purchase With Purchase* / Tebus Murah). Item `TRIGGER` dibayar harga normal; benefit hanya berlaku pada item `REWARD`. | `FREE_ITEM` (GWP 100%), `SPECIAL_PRICE` (PWP Rp), `RATE` (%), `VALUE` (Rp) |
| **`BUNDLE`** | Paket bundling harga gabungan atau diskon kumpulan item member bundling. | `BUNDLE_PRICE` (harga paket tetap Rp), `VALUE` (Rp), `RATE` (%) |

### B. Validasi Backend (`PromoController`)
- `promoCode`, `promoName`, `startAt`, `endAt` wajib diisi; `endAt` tidak boleh sebelum `startAt` (`400`).
- **Validasi Cakupan Brand (`brandIds`):** jika `unitId != null`, setiap brand yang dipilih wajib memiliki `brand.unit_id == unitId`; jika `partnerId != null`, setiap brand wajib memiliki `brand.partner_id == partnerId`.
- **Validasi Bundling:** jika `promoType == "BUNDLE"` dan `discountType == "BUNDLE_PRICE"`, `bundlePrice` wajib `> 0` dan `discountValue` dipaksa `0`.
- **Mode Pencocokan Item (`MIX_MATCH` vs `ALL_REQUIRED`) & Kuota Grup:**
  - `itemMatchMode` harus `"MIX_MATCH"` (bebas pilih dari pool target selama total qty memenuhi `triggerQty`) atau `"ALL_REQUIRED"` (wajib beli seluruh baris `TRIGGER` sesuai qty masing-masing).
  - `triggerQty >= 0` dan `rewardQty >= 0`. Untuk `MIX_MATCH` (non-`TX_DISC`), jika `triggerQty == 0`, maka `minTxAmount` wajib `> 0`.
- **Validasi Item Target (`validateItemAgainstPromoScope`):**
  - `targetType` harus `UNIT | BRAND | CATEGORY | SKU`, `itemRole` harus `TRIGGER | REWARD`, `minQty` default `1` jika `<= 0`.
  - Target wajib selaras dengan `unit_id`, `promoitem_brand`, dan `partner_id` milik promo (untuk target `BRAND`, diizinkan jika `brand.partner_id == promo.partnerId` atau ada `sku` milik `brand_id` & `partner_id` tersebut; untuk target `SKU`, `sku.partner_id` harus persis sama dengan `promo.partnerId`).
- **Validasi Scope Site (`applySitesInternal`):**
  - Site yang dipilih wajib memiliki `promo.unitId` di `site_unit` (jika `site_unit` tidak kosong dan `unitId != null`), serta memiliki irisan dengan `promoitem_brand` di `site_brand` (jika keduanya tidak kosong).

### C. Panduan Skenario Kasus Promo
1. **Diskon Item Reguler (`ITEM_DISC`):** mis. diskon 10% (maks. Rp 500.000) kategori `SEPATU` brand `GEOX` → `RATE`, `10`, Cap `500000`, `MIX_MATCH`, `triggerQty=1`, `rewardQty=0`, target `CATEGORY` `SEPATU` (`TRIGGER`).
2. **Member Bundling Mix & Match Banyak SKU (`BUNDLE`):** mis. beli min. 3 pcs bebas pilih dari `SKU A..G` harga paket Rp 299.000 → `BUNDLE`, `BUNDLE_PRICE=299000`, `MIX_MATCH`, `triggerQty=3`, `rewardQty=0`, checklist multi-SKU `A..G` (`TRIGGER`).
3. **3 Item Trigger Mendapat 2 Item Reward (`BUY_X_GET_Y`):** beli bebas 3 pcs dari `A..D` → dapat bebas 2 pcs dari `X..Z` (`FREE_ITEM` untuk GWP atau `SPECIAL_PRICE` untuk PWP), `MIX_MATCH`, `triggerQty=3`, `rewardQty=2`.
4. **Paket Set Komponen Wajib (`ALL_REQUIRED`):** 1 Sepatu + 1 Tas seharga Rp 3.899.000 → `BUNDLE`, `BUNDLE_PRICE=3899000`, `ALL_REQUIRED`, 2 baris target `TRIGGER` (`minQty=1`).
5. **PWP / GWP Minimum Belanja Struk:** belanja min. Rp 1.500.000 tebus murah Tas Rp 199.000 → `BUY_X_GET_Y`, `SPECIAL_PRICE=199000`, `minTxAmount=1500000`, `MIX_MATCH`, `triggerQty=0`, `rewardQty=1`, target `REWARD`.
6. **Promo Khusus Partner Konsinyasi:** pilih `Unit` → pilih `Partner` → daftar Brand otomatis tersaring milik partner tersebut; sistem memvalidasi seluruh SKU/Brand sesuai kepemilikan partner.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete Promo (`DELETE /api/admin/promoitems/{id}`):** menghapus promo beserta `promoitem_brand`, `promoitem_site`, `promoitem_target`, dan `promoitem_tier` (`ON DELETE CASCADE`). Jika sudah pernah dipakai pada transaksi penjualan, ditolak `409 Conflict` (nonaktifkan lewat `is_active = false`).
- **Hapus Item/Tier (`DELETE /{id}/items/{itemId}`, `DELETE /{id}/tiers/{tierId}`):** Hard delete langsung dan menaikkan `sync_version` promo.

---

## 6. Pengingat & Catatan Teknis
- Di UI grid, promo diurutkan berdasarkan siklus jadwal (`Running` → `Pending` → `Finish`), mendukung filter berjenjang `Unit -> Partner -> Brand`, serta checklist multi-SKU saat `targetType = SKU`.
- Waktu & hari berlaku opsional (`valid_time_from`, `valid_time_to`, `valid_days`) untuk skenario *Happy Hour* atau hari tertentu; `priority` lebih kecil dieksekusi lebih dulu.

---

## 7. Audit Trail
- Belum menulis ke `audit_log`.

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:**
  - Baca (`GET`): seluruh role `/api/admin/**`.
  - Tulis/Hapus (`POST`, `DELETE` promo, item, site, tier): `@PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")`.
- **Cakupan Data (`resolveUserPromoScope`):**
  - `GET /` dan `GET /?page` memfilter `p.partner_id = ?` jika user memiliki `partner_id`, dan `(p.unit_id IN (...) OR p.unit_id IS NULL)` jika memiliki `user_unit`.
  - `GET /{id}/details` memvalidasi `scope.partnerId()` dan `scope.allowedUnitIds()` (`403 Forbidden` jika di luar cakupan).
  - Catatan: `GET /target-options` dan endpoint mutasi tulis belum menerapkan pengecekan `scope.partnerId()` di dalam method controller.
