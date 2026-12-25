# GEMINI.md — Instruksi AI, Rencana Fitur & Teknis Enterprise POS System

Dokumen ini adalah panduan utama bagi AI agent dalam merencanakan dan mengimplementasikan fitur pada monorepo **Enterprise POS System**.
Gunakan dokumen ini bersama [docs/setup.md](docs/setup.md) dan [docs/database-schema.md](docs/database-schema.md) sebagai acuan arsitektur, spesifikasi skema data (termasuk tabel `sku`), dan batasan teknis.

---

## 1. Aturan Kerja AI (Wajib Dipatuhi)

1. **Bahasa & Tech Stack**
   - Gunakan **Java 25** (manfaatkan `record`, pattern matching, virtual threads bila relevan) dengan **Gradle (Groovy DSL `build.gradle`)**.
   - Gunakan **PostgreSQL 18** untuk database pusat/server (`pos-api` & `posadmin`) dan **Firebird 5** untuk database lokal offline-first (`pos-desktop`).
   - Semua build dan test harus berjalan melalui Gradle Wrapper (`./gradlew` di Ubuntu/macOS, `gradlew.bat` di Windows).
2. **Multiplatform (Windows, Ubuntu, macOS)**
   - Dilarang melakukan hardcode path OS-spesifik (`\` atau `/`). Gunakan `Path.of(...)` dan environment variable / konfigurasi eksternal.
   - Pastikan `.gitattributes` dikonfigurasi agar script shell (seperti `gradlew`) tetap menggunakan line ending `LF`.
   - Untuk `pos-desktop`, gunakan plugin `org.openjfx.javafxplugin` agar native JavaFX otomatis menyesuaikan OS & arsitektur.
3. **Batasan Antar-Modul**
   - **`pos-desktop`**: Mesin kasir **offline-first** (Firebird SQL). UI **wajib menggunakan FXML** (`resources/fxml/`), bukan hardcoded di kode Java.
   - **`pos-api`**: REST API khusus sinkronisasi (`pos-desktop` <-> PostgreSQL). **Jangan** mengaktifkan Flyway auto-migrate di modul ini.
   - **`posadmin`**: Back-office admin (Spring Boot + Vanilla JS/HTML/CSS tanpa framework frontend eksternal). Satu-satunya modul yang menjalankan migrasi Flyway dari `shared-db/migrations/`.
     - **Wajib Modular per Menu & Pisahkan HTML dari JS**:
       - `static/index.html` hanya berisi *shell* layout utama (navbar, sidebar, `#filterBarContainer`, `#content`, dan modal global bersama); jangan menumpuk markup spesifik menu di `index.html`.
       - Setiap menu wajib dipisah menjadi pasangan file **View HTML** di `static/views/menus/<namaMenu>.html` (menggunakan `<template data-tpl="...">` untuk `filter`, `actions`, `view`, `detail`, `form`, `modal`, dll.) dan **Logika JS** di `static/js/menus/<namaMenu>.js`.
       - **Dilarang menulis markup HTML inline** di dalam `static/js/menus/*.js`; gunakan helper di `static/js/core/template.js` (`renderTemplate`, `renderList`, `fillForm`) serta API DOM standar (mis. `new Option(...)`) agar kode tetap *readable* dan *editable*.
   - **`shared-db/`**: Single Source of Truth untuk skema PostgreSQL (`migrations/`) dan Firebird (`firebird/`).
   - **`shared-contracts/`**: Single Source of Truth kontrak API (`openapi.yaml`). Setiap perubahan endpoint sync wajib memperbarui `openapi.yaml` terlebih dahulu.
4. **Kualitas & Keamanan Enterprise**
   - Semua endpoint sync transaksi wajib **idempotent** (gunakan UUID transaksi / idempotency key).
   - Tidak boleh ada credential, token, atau secret hardcoded di repository.
   - Pastikan `.gitignore` dibuat dan selalu diperbarui agar file-file credential (seperti `.env`, `*.key`, `*.pem`, `*.p12`, `*.jks`, `application-secret.*`, dll.) tidak pernah masuk ke repository.
   - Operasi sensitif (void, retur, ubah harga manual, tutup shift) wajib mencatat **audit trail** (siapa, kapan, alasan, terminal).
   - Perubahan kontrak API atau skema antar-JAR (`pos-desktop` self-update & `pos-api`) harus menjaga *backward compatibility* agar update parsial tidak memutus integrasi.
   - Fitur kritikal (kalkulasi promo di `promo.jar`, endpoint idempotent di `pos-api`, dan DAO lokal) wajib disertai unit/integration test yang dapat dijalankan via `./gradlew test`.
   - Jaga *null type safety* pada kode Java (hindari warning IDE/null-analysis dengan menggunakan `Objects.requireNonNull(...)`, `Optional.ofNullable(...)`, atau anotasi `@NonNull`/`@Nullable` saat memanggil API Spring Data JPA seperti `save`, `findById`, `deleteById`, dan `existsById`).

---


## 2. Arsitektur Modular `pos-desktop` (Multi-JAR & Self-Update)

`pos-desktop` dirancang modular agar setiap komponen dapat diperbarui secara independen melalui mekanisme **self-update** (`updater/`):

| Artefak JAR | Tanggung Jawab |
| :--- | :--- |
| **`pos.jar`** | Core aplikasi kasir, lifecycle JavaFX, navigasi FXML, manajemen shift, keranjang & checkout. |
| **`printer.jar`** | Abstraksi & driver printer struk thermal (ESC/POS) serta kontrol cash drawer. |
| **`edc.jar`** | Integrasi terminal EDC / pembayaran non-tunai (serial/TCP-IP) & rekonsiliasi respons. |
| **`pos-api.jar`** | Client sinkronisasi ke `pos-api` (download master/harga, upload transaksi, cek versi update). |
| **`promo.jar`** | Engine kalkulasi promo & diskon offline di mesin kasir. |

---

## 3. Rencana Fitur Enterprise POS

### A. Modul Kasir (`pos-desktop`)
1. **Manajemen Shift & Otorisasi**
   - Buka/tutup shift kasir dengan input modal awal & rekonsiliasi kas akhir.
   - Login kasir & otorisasi supervisor (PIN/kartu) untuk void, retur, dan diskon manual.
2. **Transaksi Penjualan**
   - Scan barcode, pencarian cepat produk (SKU/nama), dan dukungan timbangan/qty desimal.
   - Hold & recall transaksi (parkir struk sementara).
   - Multi-metode pembayaran: Tunai, EDC/Kartu, QRIS, Voucher, dan Split Payment.
   - Retur penjualan & pembatalan (void) dengan alasan tercatat.
3. **Promo Engine (`promo.jar`)**
   - Diskon item & diskon transaksi (persentase atau nominal).
   - Promo beli X gratis Y, bundling/paket, dan harga bertingkat/member.
   - Validasi periode aktif, jam berlaku, dan aturan kombinasi promo.
4. **Perangkat Keras (`printer.jar`, `edc.jar`)**
   - Cetak struk penjualan, salinan struk (reprint), dan laporan tutup shift.
   - Trigger buka laci kasir (cash drawer) otomatis saat pembayaran tunai.
   - Komunikasi dengan terminal EDC beserta penanganan timeout & retry.

### B. Sinkronisasi & Offline-First (`pos-api.jar` & `pos-api`)
1. **Download Master & Harga (Delta Sync)**
   - Sinkronisasi bertahap berdasarkan timestamp/versi untuk produk, kategori, harga per cabang, dan aturan promo.
2. **Upload Transaksi & Shift**
   - Antrean lokal di Firebird saat offline; worker otomatis mengirim ulang saat koneksi kembali tersedia dengan exponential backoff.
   - Idempotency key mencegah duplikasi transaksi di PostgreSQL.
3. **Distribusi Update (`updater/`)**
   - Pengecekan manifest versi per-JAR (`pos.jar`, `printer.jar`, `edc.jar`, `pos-api.jar`, `promo.jar`).
   - Unduh paket JAR baru, verifikasi checksum SHA-256, dan mekanisme rollback jika startup gagal.

### C. Back-Office Admin (`posadmin`)
1. **Master Data & Harga**
   - CRUD produk, kategori, pajak, satuan, dan daftar harga (termasuk harga khusus per cabang).
   - Manajemen aturan promo dan jadwal aktifnya.
2. **Manajemen Cabang, Terminal & Pengguna**
   - Registrasi cabang & terminal kasir (device ID).
   - Manajemen user & Role-Based Access Control (RBAC): Admin, Supervisor, Kasir.
3. **Monitoring & Laporan**
   - Status kesehatan & sinkronisasi tiap terminal kasir.
   - Laporan penjualan harian/periode, per cabang, per kasir, metode pembayaran, dan rekap shift.

---

## 4. Rencana Teknis Implementasi (Tahapan)

1. **Fase 1 — Fondasi & Kontrak**
   - Finalisasi struktur Gradle multi-project (`settings.gradle`, `build.gradle`), `docker-compose.yml`, dan skema awal `shared-db/`.
   - Definisikan kontrak `shared-contracts/openapi.yaml` untuk endpoint master, harga, transaksi, dan manifest update.
2. **Fase 2 — Backend Sync & Back-Office (`pos-api` & `posadmin`)**
   - Implementasi migrasi Flyway di `posadmin` dan endpoint CRUD master/promo/user.
   - Implementasi endpoint sync idempotent di `pos-api`.
3. **Fase 3 — Core Desktop & Modular JAR (`pos-desktop`)**
   - Implementasi DAO Firebird lokal, UI FXML kasir, serta pemisahan `printer.jar`, `edc.jar`, `pos-api.jar`, dan `promo.jar`.
   - Implementasi `updater/` untuk self-update per-JAR.
4. **Fase 4 — Verifikasi Multiplatform & Integrasi**
   - Pengujian end-to-end (kasir offline -> sync -> back-office) di Windows, Ubuntu, dan macOS.
