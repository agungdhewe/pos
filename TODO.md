# TODO & Checklist Implementasi — Enterprise POS System

Checklist status implementasi berdasarkan arsitektur dan rencana fitur di [GEMINI.md](GEMINI.md).

---

## Fase 1 — Fondasi, Skema & Kontrak
- [x] Struktur monorepo Gradle multi-project (`settings.gradle`, `build.gradle`)
- [x] Konfigurasi database & environment (`docker-compose.yml`, `.gitignore`, `.gitattributes`)
- [x] Skema PostgreSQL Flyway awal (`shared-db/migrations/V1__init_schema.sql`)
- [x] Skema Firebird lokal awal (`shared-db/firebird/init_local.sql`)
- [x] Seed data development (`shared-db/seed/seed_dev.sql`)
- [x] Kontrak OpenAPI awal (`shared-contracts/openapi.yaml`)

---

## Fase 2 — Backend Sync (`pos-api`) & Back-Office (`posadmin`)

### `pos-api` (REST API Sinkronisasi)
- [x] Delta sync master SKU & barcode (`SyncController`, `SkuSyncRepository`)
- [x] Delta sync user (`SyncController`, `UserSyncRepository`)
- [x] Upload transaksi idempotent (`SyncService`, `SalesTxRepository`)
- [x] Upload shift kasir (`SyncService`, `ShiftRepository`)
- [x] Endpoint manifest update JAR (`UpdateManifestController`, `UpdateManifestService`)
- [ ] Delta sync aturan promo & harga khusus per cabang
- [ ] Integrasi & unit test lengkap untuk seluruh skenario sync & idempotency

### `posadmin` (Back-Office Admin)
- [x] Migrasi Flyway otomatis dari `shared-db/migrations/`
- [x] Autentikasi & konfigurasi keamanan (`AuthController`, `SecurityConfig`)
- [x] Dashboard ringkasan (`DashboardController`)
- [x] Master SKU & detail barcode (`SkuController`, `SkuEntity`, `SkuBarcodeEntity`)
- [x] Manajemen cabang/site (`SiteController`, `SiteEntity`)
- [x] Manajemen terminal & detail ringkasan harian (`TerminalController`, `TerminalEntity`)
- [x] Manajemen user & role RBAC (`UserController`, `RoleController`)
- [x] Manajemen promo (`PromoController`, `PromoEntity`)
- [x] Laporan / daftar transaksi penjualan (`SalesController`)
- [ ] CRUD lengkap kategori, pajak, satuan, dan daftar harga khusus per cabang
- [ ] Laporan lanjutan (per cabang, per kasir, metode pembayaran, rekap shift, export)
- [ ] Audit trail UI & pencatatan operasi sensitif

---

## Fase 3 — Core Desktop & Modular JAR (`pos-desktop`)
- [ ] Pemisahan artefak modular (`pos.jar`, `printer.jar`, `edc.jar`, `pos-api.jar`, `promo.jar`)
- [ ] DAO Firebird lokal (`pos-desktop`)
- [ ] UI Kasir berbasis FXML (`resources/fxml/`):
  - [ ] Login kasir & manajemen buka/tutup shift
  - [ ] Layar transaksi (scan barcode, cari SKU, qty desimal, hold & recall)
  - [ ] Multi-metode pembayaran (Tunai, EDC/Kartu, QRIS, Voucher, Split Payment)
  - [ ] Void & retur dengan otorisasi supervisor serta audit trail
- [ ] Promo Engine offline (`promo.jar`): diskon item/transaksi, beli X gratis Y, bundling, periode aktif
- [ ] Integrasi perangkat keras (`printer.jar` ESC/POS & cash drawer, `edc.jar` serial/TCP-IP)
- [ ] Worker sinkronisasi offline-first (`pos-api.jar`) dengan antrean lokal & exponential backoff
- [ ] Self-updater (`updater/`): cek manifest, download JAR, verifikasi SHA-256, dan rollback

---

## Fase 4 — Verifikasi Multiplatform & Integrasi
- [ ] Pengujian end-to-end (kasir offline -> sync -> back-office)
- [ ] Verifikasi build & run di Ubuntu, Windows, dan macOS
