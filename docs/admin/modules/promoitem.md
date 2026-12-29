# Modul: Promo (`promoitem`)

---

## 1. Tujuan & Ruang Lingkup
- **Fungsi utama:** Mengelola aturan promo terpusat untuk kebutuhan **Department Store (owned & consignment)**, **Fashion**, dan **Swalayan / Mart** — mencakup tipe `ITEM_DISC`, `TX_DISC`, `BUY_X_GET_Y` (GWP / PWP), dan `BUNDLE` dengan kepemilikan Unit/Partner, cakupan Site, Pembayaran/BIN, Channel, target item satu pintu di `promoitem_target` (`BRAND`, `GROUP`, `CATEGORY`, `SEASON`, `PRODUCT`, `SKU`, termasuk `EXCLUDE`), Tier Qty/Nominal/Member, Cost Sharing (`COMPANY` / `PARTNER` / `BANK` / `SHARED`), serta workflow **Request & Approval**.
- **Endpoint API:** `/api/admin/promoitems` (juga `/api/admin/promos`):
  - **Eksisting:** `GET /`, `GET /{id}/details`, `GET /target-options`, `POST /`, `DELETE /{id}`, mutasi item (`/{id}/items`, `/{id}/items/{itemId}`), site (`/{id}/sites`), dan tier (`/{id}/tiers`, `/{id}/tiers/{tierId}`) (`PromoController`).
  - **Rancangan Baru:** `POST /{id}/request`, `POST /{id}/approve`, `POST /{id}/return`, `POST /{id}/reject`, `POST /{id}/clone`.
- **Tampilan UI:** `static/views/menus/promoitem.html` & `static/js/menus/promoitem.js` (dialog 4 tab: *Info & Skema Promo*, *Item Promo*, *Scope Site*, *Tier Qty / Member*; dapat diperluas untuk *Scope Pembayaran/BIN* & *Channel*).

---

## 2. Entitas, Relasi & Aturan Data
- **Tabel / Entitas utama:** `promoitem` (`PromoEntity`, PK `promoitem_id` `BIGINT`).
- **Tabel anak (`ON DELETE CASCADE`, PK integer `int2`/`int4`/`int8`):**
  - `promoitem_site` — cakupan site spesifik (kosong = Nasional / semua site sesuai cakupan Unit & Target).
  - `promoitem_target` — **satu pintu** seluruh aturan item promo *(Opsi B — tabel `promoitem_brand` dan `target_type = 'UNIT'` dihapus)*:
    - `target_type`: `BRAND | GROUP | CATEGORY | SEASON | PRODUCT | SKU` (nilai `'UNIT'` dihapus karena kepemilikan/cakupan unit sudah diwakili `promoitem.unit_id`).
    - Referensi master: `BRAND` → `brand.brand_code` (`brand.brand_id`), `GROUP` → `gro.gro_id` (`sku.gro_id`, lihat [group.md](group.md)), `CATEGORY` → `ctg.ctg_id` (`sku.ctg_id`, lihat [category.md](category.md)), `SEASON` → `sea.sea_id` 3 digit (`sku.sea_id`, lihat [season.md](season.md)), dan `PRODUCT` → `sku.product_code`.
    - `item_role`: `TRIGGER | REWARD | EXCLUDE` (`EXCLUDE` untuk pengecualian koleksi/SKU tertentu dari promo).
    - `target_code`, `min_qty`.
  - `promoitem_tier` — tier diskon bertingkat: `min_qty`, `min_amount` *(P1, default `0`)*, `customer_tier` (`ALL` | `REGULAR` | `MEMBER` | `VIP`), `discount_type`, `discount_value`.
  - `promoitem_payment` *(rancangan P1 — disederhanakan)* — `(promoitem_payment_id PK, promoitem_id, paymentmethod_id)`; **tidak menyimpan `binset_id`** karena relasi `binset` sudah dikelola di [paymentmethod.md](paymentmethod.md) (`paymentmethod_binset`) dan aturan promo berbasis pembayaran/BIN dikelola terpisah di [promopayment.md](promopayment.md). Kosong = berlaku semua metode pembayaran.
  - `promoitem_channel` *(rancangan P2)* — `(promoitem_channel_id PK, promoitem_id, channel_id)`; kosong = berlaku semua channel.
- **Relasi & Foreign Key:**
  - `promoitem.unit_id -> unit.unit_id` (opsional; `NULL` = berlaku untuk semua unit)
  - `promoitem.partner_id -> partner.partner_id` (opsional)
  - `promoitem.created_by -> "user".user_id`, `promoitem.requested_by -> "user".user_id`, `promoitem.approved_by -> "user".user_id` *(rancangan workflow approval)*
- **Aturan field & constraint:**
  - **Eksisting:** `promoitem_code` unik (maks. `30`), `promoitem_name` (maks. `100`), `priority` default `100`, `is_combinable` default `false`, `min_tx_amount` default `0`, `item_match_mode` default `MIX_MATCH`, `trigger_qty` default `1`, `reward_qty` default `0`, `discount_type` default `NONE`, `discount_value` default `0`, `bundle_price`, `max_discount_amount`, `valid_days`, `valid_time_from`, `valid_time_to`.
  - **Request & Approval *(P0, single source of truth)*:**
    - `approval_status` (`VARCHAR(20) NOT NULL DEFAULT 'DRAFT'`): `'DRAFT'`, `'REQUESTED'`, `'RETURNED'`, `'APPROVED'`, `'REJECTED'`.
    - Properti `isRequested` dan `isApproved` **tidak disimpan sebagai kolom DB terpisah** — dihitung di DTO/API dari `approval_status` agar tidak terjadi *invalid state*.
    - `requested_by`, `requested_at`, `approved_by`, `approved_at`, `approval_note` (`VARCHAR(255)`).
  - **Cost Sharing / Funding Diskon *(P0 + `BANK`)*:**
    - `cost_bearer` (`VARCHAR(20) NOT NULL DEFAULT 'COMPANY'`): `'COMPANY'`, `'PARTNER'`, `'BANK'`, `'SHARED'`.
    - `company_share_pct` (`DECIMAL(5,2) NOT NULL DEFAULT 100.00`).
    - `partner_share_pct` (`DECIMAL(5,2) NOT NULL DEFAULT 0.00`).
    - `bank_share_pct` (`DECIMAL(5,2) NOT NULL DEFAULT 0.00`).
    - `funding_bank_note` (`VARCHAR(100) NULL`): nama/kode bank sponsor & nomor perjanjian kerja sama *(opsional; dapat disambungkan ke `binset_id` / master bank bila sudah ada)*.
  - **Perilaku Kelipatan & Reward *(P0)*:**
    - `is_multiple` (`BOOLEAN NOT NULL DEFAULT FALSE`) & `max_multiple_per_tx` (`SMALLINT NULL`).
    - `reward_apply_mode` (`VARCHAR(20) NOT NULL DEFAULT 'CHEAPEST'`): `'CHEAPEST'`, `'MOST_EXPENSIVE'`, `'FIXED_REWARD'`.
  - **Kuota Penggunaan *(P1)*:**
    - `max_usage_total`, `max_usage_per_site`, `max_usage_per_member`, `max_usage_per_tx` (`INTEGER NULL`).
  - **Marketing Lanjutan *(P2)*:**
    - `discount_value_2` (`DECIMAL(15,2) NOT NULL DEFAULT 0`) — diskon bertingkat (*cascading discount*) khusus `RATE` (mis. `50% + 20%`).
    - `stack_mode` (`VARCHAR(20) NOT NULL DEFAULT 'EXCLUSIVE'`): `'EXCLUSIVE'`, `'STACKABLE'`, `'PRIORITY_GROUP'`.
    - `stack_group` (`VARCHAR(30) NULL`).
    - `is_urgent` (`BOOLEAN NOT NULL DEFAULT FALSE`) & `urgent_reason` (`VARCHAR(255) NULL`) — untuk bypass `H-n`.

---

## 3. Status & Siklus Hidup
- **`is_active`** (`boolean`, default `true`).
- **Siklus Request & Approval (`approval_status`):**
  1. **`DRAFT`** (`isRequested=false`, `isApproved=false`) — Promo baru dibuat oleh requestor; bebas diedit/dihapus.
  2. **`REQUESTED`** (`isRequested=true`, `isApproved=false`) — Promo sudah diajukan ke approver; **requestor terkunci total** (tidak bisa edit, ubah item/site/tier, atau hapus).
  3. **`RETURNED`** (`isRequested=false`, `isApproved=false`) — Dikembalikan oleh approver dengan `approval_note`; requestor dapat merevisi dan submit request ulang.
  4. **`APPROVED`** (`isRequested=true`, `isApproved=true`) — Disetujui oleh approver; terkunci dari edit requestor, `sync_version` dinaikkan, dan **hanya promo `APPROVED` + `is_active = TRUE` yang disinkronkan ke `pos-api` / `pos-desktop`**.
  5. **`REJECTED`** (`isRequested=true`, `isApproved=false`) — Ditolak final oleh approver dengan `approval_note`; terkunci dan tidak dapat disinkronkan.
- **`scheduleStatus`** (dihitung dinamis dari `start_at`, `end_at`, `approval_status`, dan `is_active`):
  1. **`RUNNING`** *(hijau)* — `start_at <= CURRENT_TIMESTAMP <= end_at` **dan** `approval_status = 'APPROVED'` **dan** `is_active = TRUE`
  2. **`NOT_RUNNING`** *(merah / Not Running)* — `start_at <= CURRENT_TIMESTAMP <= end_at` **tetapi** `approval_status <> 'APPROVED'` **atau** `is_active = FALSE`
  3. **`PENDING`** *(kuning)* — `start_at > CURRENT_TIMESTAMP`
  4. **`FINISH`** *(abu-abu)* — `end_at < CURRENT_TIMESTAMP` (di grid UI baris dibuat *greyed out* kecuali kolom Aksi)
- **`sync_version`** dinaikkan (`COALESCE(MAX(sync_version), 0) + 1`) saat promo berubah ke `APPROVED` atau saat perubahan `is_active` pada promo yang sudah disetujui.

---

## 4. Aturan Bisnis & Validasi

### A. Tipe Promo & Skema Benefit
| Tipe Promo | Kegunaan Utama | Skema Benefit yang Didukung |
| :--- | :--- | :--- |
| **`ITEM_DISC`** | Diskon langsung pada item/SKU/product/season/kategori/brand tertentu. | `RATE` (%) + opsional `discount_value_2` *(P2, cascading)* & `max_discount_amount` (Cap), `VALUE` (Rp) |
| **`TX_DISC`** | Diskon total transaksi/struk berdasarkan minimum belanja. | `RATE` (%) + opsional `max_discount_amount` (Cap), `VALUE` (Rp) |
| **`BUY_X_GET_Y`** | Beli X dapat Y, **GWP** (*Gift With Purchase*), dan **PWP** (*Purchase With Purchase* / Tebus Murah). Item `TRIGGER` dibayar harga normal; benefit hanya berlaku pada item `REWARD`. | `FREE_ITEM` (GWP 100%), `SPECIAL_PRICE` (PWP Rp), `RATE` (%), `VALUE` (Rp) |
| **`BUNDLE`** | Paket bundling harga gabungan atau diskon kumpulan item member bundling. | `BUNDLE_PRICE` (harga paket tetap Rp), `VALUE` (Rp), `RATE` (%) |

### B. Validasi Backend (`PromoController` & Rancangan)
- `promoCode`, `promoName`, `startAt`, `endAt` wajib diisi; `endAt` tidak boleh sebelum `startAt` (`400`).
- **Validasi Lead Time Pembuatan & Pengajuan (`H-n`) & Urgent Bypass *(P2)*:**
  - Tersedia parameter konfigurasi sistem `promo.min_lead_days` (`n >= 0` hari).
  - Saat membuat (`DRAFT`) maupun mengajukan (`REQUEST`) promo normal (`is_urgent = FALSE`), `start_at` wajib memenuhi **`start_at::date >= CURRENT_DATE + n hari`** (`400 Bad Request` jika terlalu mepet).
  - Jika **`is_urgent = TRUE`**: boleh melewati `H-n` dengan syarat **`urgent_reason` wajib diisi**, tercatat di `audit_log`, dan approval wajib dilakukan oleh level `MANAGER` / `ADMIN`.
- **Aturan Kunci & Aksi Workflow Request/Approval *(P0)*:**
  - **Saat `approval_status IN ('REQUESTED', 'APPROVED', 'REJECTED')`:** requestor dilarang mengubah header, item target, scope site, tier, payment, channel, maupun menghapus promo (`409 Conflict` / `403 Forbidden`).
  - **Submit Request (`POST /{id}/request`):** hanya saat `DRAFT` atau `RETURNED`. Memvalidasi kelengkapan target item (non-`TX_DISC`), scope site, cost sharing, dan `H-n`; lalu set `approval_status = 'REQUESTED'`, catat `requested_by` & `requested_at`.
  - **Approval (`approve` / `return` / `reject`):**
    - Hanya saat `approval_status = 'REQUESTED'`.
    - **Separation of Duties:** `requested_by` tidak boleh sama dengan user approver (`403 Forbidden`).
    - **Approve:** set `APPROVED`, catat `approved_by` & `approved_at`, naikkan `sync_version`; validasi `end_at >= CURRENT_TIMESTAMP`.
    - **Return / Reject:** `approval_note` **wajib diisi** (`400`); set `RETURNED` (bisa direvisi) atau `REJECTED` (final).
- **Validasi Cost Sharing / Funding Diskon *(P0 + `BANK`)*:**
  - `company_share_pct + partner_share_pct + bank_share_pct = 100.00` (masing-masing `0`–`100`).
  - `COMPANY` → `(100, 0, 0)`.
  - `PARTNER` → `(0, 100, 0)` (wajib `partner_id IS NOT NULL` atau berlaku pada SKU konsinyasi).
  - `BANK` → `(0, 0, 100)` (disarankan menyertakan `promoitem_payment` dengan `paymentmethod_id` serta `funding_bank_note`; untuk promo diskon pembayaran/BIN khusus gunakan modul [promopayment.md](promopayment.md)).
  - `SHARED` → minimal 2 pihak bernilai `> 0` dan total wajib `= 100.00`.
- **Validasi Bundling:** jika `promoType == "BUNDLE"` dan `discountType == "BUNDLE_PRICE"`, `bundlePrice` wajib `> 0` dan `discountValue` dipaksa `0`.
- **Mode Pencocokan Item (`MIX_MATCH` vs `ALL_REQUIRED`) & Kuota Grup:**
  - `itemMatchMode`: `"MIX_MATCH"` atau `"ALL_REQUIRED"`.
  - `triggerQty >= 0`, `rewardQty >= 0`. Untuk `MIX_MATCH` (non-`TX_DISC`), jika `triggerQty == 0`, maka `minTxAmount` wajib `> 0`.
  - Kelipatan *(P0)*: jika `is_multiple = TRUE`, benefit dapat diterapkan berulang per kelipatan `triggerQty` hingga batas `max_multiple_per_tx` (jika diisi).
  - Mode reward *(P0)*: `reward_apply_mode` menentukan item yang mendapat potongan/gratis (`CHEAPEST` default, `MOST_EXPENSIVE`, atau `FIXED_REWARD`).
- **Validasi Item Target (`validateItemAgainstPromoScope`):**
  - Seluruh aturan pemilihan item (`BRAND`, `GROUP`, `CATEGORY`, `SEASON`, `PRODUCT`, `SKU`) dikelola **satu pintu** di `promoitem_target` (tanpa duplikasi `promoitem_brand` maupun `target_type = 'UNIT'`).
  - Target `TRIGGER` wajib selaras dengan `unit_id` dan `partner_id` milik promo (untuk `BRAND`, jika `promo.unitId != null` maka `brand.unit_id` wajib cocok; jika `promo.partnerId != null`, diizinkan bila `brand.partner_id == promo.partnerId` atau ada `sku` milik `brand_id` & `partner_id` tersebut; untuk `SKU`, `sku.partner_id` harus sama persis dengan `promo.partnerId`). Target `REWARD` diperbolehkan lintas brand untuk skenario GWP/PWP.
  - Untuk `target_type = 'GROUP'`, `'CATEGORY'`, dan `'SEASON'`, opsi & validasi target mengambil dari tabel master aktif (`gro`, `ctg`, `sea`), dan pencocokan SKU saat eksekusi promo menggunakan `sku.gro_id`, `sku.ctg_id`, serta `sku.sea_id`. *(Karena 1 `gro` punya banyak `ctg`, UI dapat menyediakan filter berjenjang `Group → Category`.)*
  - Baris `item_role = 'EXCLUDE'` *(P0)* mengecualikan item/product/season/brand/SKU tertentu meski masuk cakupan `TRIGGER`.
- **Validasi Scope Site (`applySitesInternal`):**
  - Site yang dipilih wajib memiliki `promo.unitId` di `site_unit` (bila `site_unit` tidak kosong & `unitId != null`), serta bila ada target `BRAND` bertipe `TRIGGER`, site beririsan dengan `site_brand` (bila `site_brand` tidak kosong).
- **Aturan Prioritas Tier vs Header *(P1)*:**
  - Bila `promoitem_tier` terisi, evaluasi diskon memakai tier yang terpenuhi (`min_qty` dan/atau `min_amount` + `customer_tier`); header berfungsi sebagai fallback/default.
- **Aturan Tie-Breaker & Stacking *(P2)*:**
  - `stack_mode`: `EXCLUSIVE` (tidak bisa digabung promo lain), `STACKABLE` (dapat digabung), atau `PRIORITY_GROUP` (berkompetisi dalam `stack_group` yang sama).
  - Jika dua promo memiliki `priority` sama, tie-breaker memilih potongan paling besar bagi pelanggan, lalu `promoitem_id` terbaru.
- **Clone / Duplicate Promo (`POST /{id}/clone`) *(P2)*:**
  - Menyalin header serta seluruh tabel anak (`site`, `target`, `tier`, `payment`, `channel`) ke promo baru berstatus `DRAFT` dengan `promoitem_code` baru.

### C. Panduan Skenario Kasus Promo
1. **Diskon Item Reguler (`ITEM_DISC`):** mis. diskon 10% (maks. Rp 500.000) kategori `SEPATU` brand `GEOX` → `RATE`, `10`, Cap `500000`, `MIX_MATCH`, `triggerQty=1`, `rewardQty=0`, target `CATEGORY` `SEPATU` (`TRIGGER`), opsi `EXCLUDE` untuk SKU New Arrival.
2. **Member Bundling Mix & Match Banyak SKU (`BUNDLE`):** beli min. 3 pcs bebas pilih dari `SKU A..G` harga paket Rp 299.000 → `BUNDLE`, `BUNDLE_PRICE=299000`, `MIX_MATCH`, `triggerQty=3`, `rewardQty=0`, checklist multi-SKU `A..G` (`TRIGGER`).
3. **3 Item Trigger Mendapat 2 Item Reward (`BUY_X_GET_Y`):** beli bebas 3 pcs dari `A..D` → dapat bebas 2 pcs dari `X..Z` (`FREE_ITEM` untuk GWP atau `SPECIAL_PRICE` untuk PWP), `MIX_MATCH`, `triggerQty=3`, `rewardQty=2`, `reward_apply_mode=CHEAPEST`, opsional `is_multiple=true` untuk kelipatan mart.
4. **Paket Set Komponen Wajib (`ALL_REQUIRED`):** 1 Sepatu + 1 Tas seharga Rp 3.899.000 → `BUNDLE`, `BUNDLE_PRICE=3899000`, `ALL_REQUIRED`, 2 baris target `TRIGGER` (`minQty=1`).
5. **PWP / GWP Minimum Belanja Struk:** belanja min. Rp 1.500.000 tebus murah Tas Rp 199.000 → `BUY_X_GET_Y`, `SPECIAL_PRICE=199000`, `minTxAmount=1500000`, `MIX_MATCH`, `triggerQty=0`, `rewardQty=1`, target `REWARD`.
6. **Promo Khusus Partner Konsinyasi (Cost Sharing Partner / Shared):** pilih `Unit` → pilih `Partner` → Brand tersaring milik partner → atur `cost_bearer = 'PARTNER'` (100% partner) atau `'SHARED'` (mis. Company 40% / Partner 60%).
7. **Promo Kerja Sama Bank / Kartu Kredit (`cost_bearer = 'BANK'` / `'SHARED'`):** untuk diskon berbasis metode pembayaran & BIN kartu (prioritas terakhir setelah seluruh `promoitem`), gunakan modul terpisah [promopayment.md](promopayment.md). Bila tetap digunakan pada `promoitem`, atur `cost_bearer = 'BANK'` (atau `'SHARED'` mis. Bank 70% / Company 30%), isi `funding_bank_note`, dan batasi metode pembayaran di `promoitem_payment` (tanpa `binset_id`).
8. **Diskon Fashion Bertingkat & Per Season (`50% + 20%`):** `ITEM_DISC`, `RATE`, `discount_value=50`, `discount_value_2=20`, target `SEASON` atau `PRODUCT`, dengan `EXCLUDE` item tertentu.

---

## 5. Kebijakan Penghapusan (*Soft Delete* / *Hard Delete*)
- **Hard Delete Promo (`DELETE /api/admin/promoitems/{id}`):** hanya boleh saat `approval_status IN ('DRAFT', 'RETURNED')` *(rancangan)*; menghapus promo beserta seluruh tabel anak (`ON DELETE CASCADE`). Jika sudah pernah dipakai pada transaksi penjualan, ditolak `409 Conflict` (nonaktifkan lewat `is_active = false`).
- **Hapus Item/Tier (`DELETE /{id}/items/{itemId}`, `DELETE /{id}/tiers/{tierId}`):** hanya saat `DRAFT`/`RETURNED` *(rancangan)*; hard delete langsung.

---

## 6. Pengingat & Catatan Teknis
- Di UI grid, promo diurutkan berdasarkan siklus jadwal (`Running` → `Pending` → `Finish`), mendukung filter berjenjang `Unit -> Partner -> Brand` (filter Brand membaca `promoitem_target` dengan `target_type = 'BRAND'`), serta checklist multi-SKU saat `targetType = SKU`.
- Waktu & hari berlaku opsional (`valid_time_from`, `valid_time_to`, `valid_days`) untuk skenario *Happy Hour* atau hari tertentu; `priority` lebih kecil dieksekusi lebih dulu.
- Seluruh parameter baru (**P0/P1/P2**) perlu diselaraskan dengan kontrak `shared-contracts/openapi.yaml` dan *promo engine* offline `pos.desktop.promo.jar` saat memasuki Fase 3.

---

## 7. Audit Trail
- **Target Rancangan Approval:** Setiap aksi workflow (`REQUEST`, `APPROVE`, `RETURN`, `REJECT`), `is_urgent` bypass `H-n`, serta penonaktifan darurat promo `APPROVED` wajib mencatat entri ke `audit_log` (`user_id`, `action`, `entity_name='promoitem'`, `entity_id`, `reason=approval_note/urgent_reason`). *(Belum diimplementasikan di kode saat ini.)*

---

## 8. Hak Akses (*RBAC* & Cakupan Data)
- **Otorisasi Endpoint:**
  - Baca (`GET`): seluruh role `/api/admin/**`.
  - Buat/Edit Draft, Submit Request, & Clone (`POST`, `PUT`, `DELETE` saat `DRAFT`/`RETURNED`): `ADMIN`, `PARTNER` (atau role pembuat promo yang ditunjuk).
  - **Approval (`approve` / `return` / `reject`):**
    - Jika `promoitem.unit_id IS NOT NULL` (promo 1 Unit tertentu) dan bukan `is_urgent`: wajib role **`MANAGER-UNIT`** yang memiliki akses unit tersebut di `user_unit` (`403 Forbidden` jika di luar unitnya).
    - Jika `promoitem.unit_id IS NULL` (promo **Semua Unit**) atau `is_urgent = TRUE`: wajib role **`MANAGER`** (atau `ADMIN` untuk eskalasi darurat).
- **Cakupan Data (`resolveUserPromoScope`):**
  - `GET /` dan `GET /?page` memfilter `p.partner_id = ?` jika user memiliki `partner_id`, dan `(p.unit_id IN (...) OR p.unit_id IS NULL)` jika memiliki `user_unit`.
  - `GET /{id}/details` memvalidasi `scope.partnerId()` dan `scope.allowedUnitIds()` (`403 Forbidden` jika di luar cakupan).
  - Catatan implementasi saat ini: `GET /target-options` dan endpoint mutasi tulis belum menerapkan pengecekan `scope.partnerId()` di dalam method controller.
