# TODO & Checklist Implementasi — Enterprise POS System

Checklist status implementasi yang diselaraskan dengan 3 fase di [GEMINI.md](GEMINI.md).

---

## Fase 1 — Fondasi
- [x] Struktur monorepo Gradle multi-project (`settings.gradle`, `build.gradle`)
- [x] Konfigurasi database & environment (`docker-compose.yml`, `.gitignore`, `.gitattributes`)
- [x] Skema PostgreSQL Flyway (`shared-db/migrations/V1`–`V19`)
- [x] Skema Firebird lokal (`shared-db/firebird/init_local.sql`)
- [x] Seed data development (`shared-db/seed/seed_dev.sql`)
- [x] Kontrak OpenAPI awal (`shared-contracts/openapi.yaml`)

---

## Fase 2 — `pos.admin` (Fondasi Enterprise Data)
- [x] Migrasi Flyway otomatis dari `shared-db/migrations/`
- [x] Autentikasi, RBAC, & menu access (`AuthController`, `UserController`, `RoleController`)
- [x] Dashboard ringkasan (`DashboardController`)
- [x] Audit log (`AuditLogController`)
- [x] Master Data Enterprise (`UnitController`, `BrandController`, `PartnerController`, `SkuController`, `BranchPriceController`, `SiteController`, `SitetypeController`, `SitegradeController`, `TerminalController`, `DeviceController`, `PaymentMethodController`, `CustomerController`, `SalespersonController`, `BinsetController`)
- [x] Manajemen promo (`PromoController`)
- [x] Transaksi, shift, & laporan dasar (`SalesController`, `ShiftController`, `ReportController`)
- [ ] Penyempurnaan laporan lanjutan & export
- [ ] Kelengkapan pencatatan audit trail untuk seluruh operasi sensitif
- [ ] Unit & integration test `pos-admin`

---

## Fase 3 — `pos.desktop`, `pos.api`, dan Sinkronisasi

### `pos.api` (REST API Sinkronisasi)
- [x] Kerangka delta sync master SKU & user (`SyncController`, `SkuSyncRepository`, `UserSyncRepository`)
- [x] Upload transaksi idempotent & shift kasir (`SyncService`, `SalesTxRepository`, `ShiftRepository`)
- [x] Endpoint manifest update JAR (`UpdateManifestController`, `UpdateManifestService`)
- [ ] Penyelarasan `shared-contracts/openapi.yaml` & endpoint delta sync untuk skema terbaru (`promoitem`, `sku_branch_price`, master referensi)
- [ ] Pembaruan manifest `UpdateManifestService` ke nama JAR baru (`pos.desktop.*.jar`)
- [ ] Unit & integration test lengkap untuk delta sync & idempotency

### `pos.desktop` (Mesin Kasir Offline-First & Modular JAR)
- [ ] Refactor package `com.pos.desktop` → `pos.desktop`
- [ ] Pemisahan artefak modular (`pos.desktop.jar`, `pos.desktop.printer.jar`, `pos.desktop.edc.jar`, `pos.desktop.apiclient.jar`, `pos.desktop.promo.jar`)
- [ ] DAO Firebird lokal (`pos-desktop`)
- [ ] UI Kasir berbasis FXML (`resources/fxml/`):
  - [ ] Login kasir & manajemen buka/tutup shift
  - [ ] Layar transaksi (scan barcode, cari SKU, qty desimal, hold & recall)
  - [ ] Multi-metode pembayaran (Tunai, EDC/Kartu, QRIS, Voucher, Split Payment)
  - [ ] Void & retur dengan otorisasi supervisor serta audit trail
- [ ] Promo Engine offline (`pos.desktop.promo.jar`): diskon item/transaksi, beli X gratis Y, bundling, periode aktif
- [ ] Integrasi perangkat keras (`pos.desktop.printer.jar` ESC/POS & cash drawer, `pos.desktop.edc.jar` serial/TCP-IP)
- [ ] Worker sinkronisasi offline-first (`pos.desktop.apiclient.jar`) dengan antrean lokal & exponential backoff
- [ ] Self-updater (`updater/`): cek manifest, download JAR, verifikasi SHA-256, dan rollback

### Verifikasi End-to-End & Multiplatform
- [ ] Pengujian end-to-end (kasir offline → `pos-api` → `pos-admin`)
- [ ] Verifikasi build & run di Ubuntu, Windows, dan macOS
