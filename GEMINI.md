# GEMINI.md — Instruksi AI, Rencana Fitur & Teknis Enterprise POS System

Dokumen ini adalah panduan utama bagi AI agent dalam merencanakan dan mengimplementasikan fitur pada monorepo **Enterprise POS System**.
Gunakan dokumen ini bersama [docs/admin/database-schema.md](docs/admin/database-schema.md) dan [docs/admin/business-rules.md](docs/admin/business-rules.md) sebagai acuan arsitektur, spesifikasi skema data, dan business rules. Detail aturan per modul pada `pos-admin` didokumentasikan di `docs/admin/modules/<nama-modul>.md`. Abaikan seluruh isi direktori `docs/_prompts/` karena hanya berisi draft prompt pribadi dan bukan spesifikasi atau instruksi resmi proyek.

---

## 1. Aturan Kerja AI (Wajib Dipatuhi)

1. **Bahasa, Istilah & Tech Stack**
   - Gunakan **Java 25** (manfaatkan `record`, pattern matching, virtual threads bila relevan) dengan **Gradle (Groovy DSL `build.gradle`)**.
   - Gunakan **PostgreSQL 18** untuk database pusat/server (`pos-api` & `pos-admin`) dan **Firebird 5** untuk database lokal offline-first (`pos-desktop`).
   - Semua build dan test harus berjalan melalui Gradle Wrapper (`./gradlew` di Ubuntu/macOS, `gradlew.bat` di Windows).
2. **Multiplatform (Windows, Ubuntu, macOS)**
   - Dilarang melakukan hardcode path OS-spesifik (`\` atau `/`). Gunakan `Path.of(...)` dan environment variable / konfigurasi eksternal.
   - Pastikan `gradlew` memiliki permission executable (`+x`) dan `.gitattributes` dikonfigurasi agar script shell tetap menggunakan line ending `LF`.
   - Untuk `pos-desktop`, gunakan plugin `org.openjfx.javafxplugin` agar native JavaFX otomatis menyesuaikan OS & arsitektur.
3. **Batasan Antar-Modul & Isolasi**
   - **Package Java & Isolasi Runtime**:
     - Root package masing-masing modul adalah `pos.api` (`pos-api`), `pos.desktop` (`pos-desktop`), dan `pos.admin` (`pos-admin`).
     - Ketiga aplikasi berjalan **independen (berdiri sendiri)**.
     - `pos.admin` tidak memiliki keperluan untuk memanggil/mengeksekusi `pos.api`, dan menggunakan **autentikasi terpisah**.
     - `pos.api` hanya digunakan oleh `pos.desktop` (untuk sinkronisasi & update).
   - **`pos-desktop` (`pos.desktop`)**: Mesin kasir **offline-first** (Firebird SQL). Tidak boleh mengakses PostgreSQL secara langsung; semua sinkronisasi harus melalui `pos-api`. UI **wajib menggunakan FXML** (`resources/fxml/`), bukan hardcoded di kode Java.
   - **`pos-api` (`pos.api`)**: REST API khusus sinkronisasi (`pos-desktop` <-> PostgreSQL). Tidak boleh mengaktifkan Flyway auto-migrate (`spring.flyway.enabled=false`).
   - **`pos-admin` (`pos.admin`)**: Back-office admin (Spring Boot), satu-satunya modul yang menjalankan migrasi Flyway dari `shared-db/migrations/`.
     - **Frontend Vanilla & Modular (1-ke-1, Pisahkan HTML dari JS)**:
       - Gunakan Vanilla HTML, CSS, dan **JavaScript ES6+ (ES Modules)** (`import`/`export`, `const`/`let`, tanpa `var`) di `pos-admin/src/main/resources/static/` tanpa framework frontend eksternal (React, Vue, Angular, dll.).
       - `static/index.html` hanya berfungsi sebagai *shell* layout utama (navbar, sidebar, `#filterBarContainer`, `#content`, dan modal global bersama); jangan menumpuk markup spesifik menu di `index.html`.
       - Setiap menu wajib ditulis modular (1-ke-1) dengan memisahkan HTML dari JS:
         - Markup tampilan disimpan di `static/views/menus/<namaMenu>.html` menggunakan `<template data-tpl="...">` (`filter`, `actions`, `view`, `detail`, `form`, `modal`, `col-*`, dll.).
         - Logika bisnis, event handler, dan fetch API disimpan di `static/js/menus/<namaMenu>.js` dan dirender melalui helper di `static/js/core/template.js` (`renderTemplate`, `renderList`, `fillForm`) serta API DOM standar (mis. `new Option(...)`).
         - Formatter sel/kolom komposit yang spesifik untuk satu menu didefinisikan lewat hook `formatCell(col, val, row, coreFormatCell)` di `static/js/menus/<namaMenu>.js` menggunakan `<template data-tpl="col-...">`, sedangkan `static/js/core/format.js` hanya menyimpan formatter bersama lintas menu.
         - **Standar Grid, Dialog View & Dialog Edit:**
           - **Grid:** Tidak ada kolom aksi. Akses **View/Detail** ditempatkan pada kolom nama/judul utama sebagai hyperlink (`grid-view-link`, warna aksen jelas, tanpa garis bawah saat normal dan bergaris bawah saat *hover*); opsional dukung klik baris (*row click*) untuk membuka dialog View.
           - **Dialog View:** Tombol **Edit** dan aksi workflow lainnya (mis. **Approve**, **Return**, **Reject**) ditempatkan di **bawah tengah** footer dialog dengan `gap` & `flex-wrap`, tampil sesuai status data dan RBAC, serta memakai pembeda visual tegas (**Approve** = *success*, **Edit** = *primary/secondary*, **Return** = *warning/outline*, **Reject** = *danger/outline*). Aksi **Return** dan **Reject** wajib meminta input alasan/catatan untuk audit trail. Tidak perlu tombol **Close** di bawah kanan karena sudah ada ikon silang (`×`) di kanan atas (dukung pula tombol **`Esc`** dan klik *backdrop*). Untuk modul *read-only* tanpa aksi, footer dialog View disembunyikan.
           - **Dialog Edit:** Tombol **Edit** dari dialog View **mengganti** modal aktif tanpa kedipan *backdrop* (animasi *expand-from-trigger*, menghormati `prefers-reduced-motion`). Tombol **Hapus** ditempatkan di **kiri bawah** footer dialog (`#crudDeleteBtn`, gaya *danger*, wajib konfirmasi, dan disembunyikan saat mode *Create* atau tanpa hak akses hapus), sedangkan tombol **Batal** dan **Simpan** berada di **kanan bawah**. Alur **Simpan**: disable tombol Simpan (indikator *loading* `"Menyimpan..."`) → simpan ke server → **refresh grid** → baru tutup dialog kembali ke grid; jika gagal (`400`/`409`/error), jangan tutup dialog, aktifkan kembali tombol, dan tampilkan error. Alur keluar: **Batal** / **`Esc`** kembali ke dialog View (khusus mode *Create* langsung ke grid), sedangkan ikon silang (**`×`**) menutup dialog dan kembali ke grid. Hindari menutup otomatis dialog Edit saat klik *backdrop* ketika form sedang diubah (*dirty*), dan minta konfirmasi *"Buang perubahan?"* sebelum meninggalkan form *dirty*.
           - **Ukuran Dialog, Filter Collapsible & Paginasi Mobile:** Dialog View (`#skuDetailModal`) dan Dialog Edit (`#crudModal`, `#rolePermModal`) seragam `min(1320px, 95vw)` × `min(88dvh, 930px)` saat tidak di-*resize*/*maximize*. Panel filter (`#filterBarCollapse`) bersifat *collapsible* (awal terlipat, tombol **Filter** + *badge* jumlah filter aktif di header; di mobile `< 768px` auto-lipat setelah **Cari**/**Reset** tanpa mengganggu *searchable combobox*). Paginasi mobile (`< 768px`) ringkas 1 baris (*dropdown* baris/halaman, rentang kompak mis. `1-25 / 3 rb`, serta hanya Prev `<` / Next `>`); desktop (`>= 768px`) tetap lengkap.
         - **Pemilihan Data Master Bervolume Besar (`Brand`, `SKU`, `Product`, `Partner`):** Dilarang memakai `<select>` biasa tanpa pencarian untuk memilih `Brand`, `SKU`, `Product`, maupun `Partner`. Wajib gunakan komponen *searchable combobox* (`populateBrandSelectEl` / `populatePartnerSelectEl` / `enhanceSearchableEntitySelect` di `static/js/core/ui.js`) atau *picker* dengan input pencarian agar tetap nyaman digunakan saat data berjumlah besar.
       - **Dilarang menulis markup HTML inline** di dalam `static/js/menus/*.js` agar kode tetap *readable* dan *editable*.
   - **Single Source of Truth**:
     - **`shared-db/`**: Skema database PostgreSQL dikelola di `shared-db/migrations/` dan skema database lokal Firebird dikelola di `shared-db/firebird/`. Primary key wajib menggunakan tipe integer (`int2`/`SMALLINT`, `int4`/`INTEGER`, atau `int8`/`BIGINT`/TSID) — dilarang memakai string (`VARCHAR`/`CHAR`/UUID string) sebagai PK agar index efisien dan optimal saat `JOIN`/`WHERE` (kode bisnis seperti `*_code` tetap `VARCHAR` dengan `UNIQUE`). Setiap pembuatan tabel baru wajib disertai deskripsi tabel (`COMMENT ON TABLE ...`), termasuk deskripsi field/kolomnya (`COMMENT ON COLUMN ...`) apabila memungkinkan.
     - **`shared-contracts/openapi.yaml`**: Kontrak API sinkronisasi. Setiap perubahan endpoint sync wajib memperbarui `openapi.yaml` terlebih dahulu.
4. **Kualitas & Keamanan Enterprise**
   - Semua endpoint sync transaksi wajib **idempotent** (gunakan UUID transaksi / idempotency key).
   - Tidak boleh ada credential, token, atau secret hardcoded di repository.
   - Pastikan `.gitignore` dibuat dan selalu diperbarui agar file-file credential (seperti `.env`, `*.key`, `*.pem`, `*.p12`, `*.jks`, `application-secret.*`, dll.) tidak pernah masuk ke repository.
   - Operasi sensitif (void, retur, ubah harga manual, tutup shift) wajib mencatat **audit trail** (siapa, kapan, alasan, terminal).
   - Perubahan kontrak API atau skema antar-JAR (`pos-desktop` self-update & `pos-api`) harus menjaga *backward compatibility* agar update parsial tidak memutus integrasi.
   - Fitur kritikal (kalkulasi promo di `pos.desktop.promo.jar`, endpoint idempotent di `pos-api`, dan DAO lokal) wajib disertai unit/integration test yang dapat dijalankan via `./gradlew test`.
   - Jaga *null type safety* pada kode Java (hindari warning IDE/null-analysis dengan menggunakan `Objects.requireNonNull(...)`, `Optional.ofNullable(...)`, atau anotasi `@NonNull`/`@Nullable` saat memanggil API Spring Data JPA seperti `save`, `findById`, `deleteById`, dan `existsById`).
5. **Keamanan Siber (`pos-api` & `pos-admin`)**
   - **Anti SQL Injection:** Wajib menggunakan *parameterized query* / *prepared statement* (`JdbcTemplate` `?` atau Spring Data JPA); dilarang menyusun query SQL via string concatenation atau dynamic `ORDER BY`/kolom tanpa *whitelist* eksplisit.
   - **Anti XSS & Header Keamanan (`pos-admin`):** Dilarang memakai `innerHTML`, `outerHTML`, `insertAdjacentHTML`, atau `document.write` untuk data dari API/input user; gunakan `textContent`, `new Option(...)`, atau escaping via `template.js`. Terapkan header HTTP `Content-Security-Policy`, `X-Content-Type-Options: nosniff`, dan `X-Frame-Options: DENY`.
   - **Autentikasi, Session & Anti Brute-Force:** Password dan PIN wajib di-hash dengan `BCrypt`. Terapkan *rate limiting* / lockout pada endpoint login (`/login`) dan endpoint sync (`/api/v1/**`). Cookie session `pos-admin` wajib `HttpOnly`, `Secure` (HTTPS), `SameSite=Lax`/`Strict`, dan dilindungi anti-CSRF.
   - **Otorisasi & Anti BOLA/IDOR:** `pos-api` wajib menggunakan autentikasi mesin-ke-mesin terpisah (API key / JWT / mTLS per terminal/`site_id`), terpisah dari session web `pos-admin`. Setiap endpoint di `pos-admin` dan `pos-api` wajib memvalidasi role (`@PreAuthorize`) **sekaligus** *data scope* kepemilikan (`site_id`, `unit_id`, `partner_id`, `user_id`) di sisi server (bukan hanya di UI).
   - **Anti Mass Assignment & Validasi Ketat:** Gunakan DTO/`record` eksplisit untuk request body (dilarang *bind* entity JPA langsung ke controller), terapkan Bean Validation (`@Valid`, panjang, rentang nilai, regex), dan tolak input tidak valid (`400 Bad Request`).
   - **Anti Information Disclosure & Transport:** Dilarang mengembalikan stack trace, pesan SQL/exception mentah, atau detail internal ke response HTTP client; log detail hanya di server. Wajib TLS/HTTPS di produksi, verifikasi integritas checksum SHA-256 pada distribusi JAR update, serta audit kerentanan dependensi secara berkala.
6. **Kesiapan Horizontal Scaling (`pos-api` & `pos-admin`)**
   - **Stateless Application Tier:** Dilarang menyimpan session, cache penting, atau antrean kerja hanya di memori instance (*in-memory*) maupun disk lokal agar aman berjalan multi-instance di balik load balancer.
   - **Session & Auth Terdistribusi:** `pos-admin` menggunakan session eksternal terpusat (**Redis** / Spring Session) di produksi; `pos-api` menggunakan autentikasi *stateless* (API key / JWT / mTLS).
   - **Concurrency & Locking Terpusat:** Dilarang mengandalkan `synchronized` / *in-memory lock* untuk konsistensi data lintas request; gunakan constraint database, *idempotency key*, atau *atomic/optimistic locking* di PostgreSQL.
   - **Scheduler & File/Artefak:** Hindari *scheduled job* lokal berjalan ganda tanpa *distributed lock*, serta simpan artefak/file bersama (mis. paket JAR update) di storage bersama atau CDN/object storage, bukan disk lokal satu instance.

---


## 2. Arsitektur Modular `pos-desktop` (Multi-JAR & Self-Update)

`pos-desktop` dirancang modular agar setiap komponen dapat diperbarui secara independen melalui mekanisme **self-update** (`updater/`):

| Artefak JAR | Package Java | Tanggung Jawab |
| :--- | :--- | :--- |
| **`pos.desktop.jar`** | `pos.desktop` | Core aplikasi kasir, lifecycle JavaFX, navigasi FXML, manajemen shift, keranjang & checkout. |
| **`pos.desktop.printer.jar`** | `pos.desktop.printer` | Abstraksi & driver printer struk thermal (ESC/POS) serta kontrol cash drawer. |
| **`pos.desktop.edc.jar`** | `pos.desktop.edc` | Integrasi terminal EDC / pembayaran non-tunai (serial/TCP-IP) & rekonsiliasi respons. |
| **`pos.desktop.apiclient.jar`** | `pos.desktop.apiclient` | Client sinkronisasi ke `pos-api` (download master/harga, upload transaksi, cek versi update). |
| **`pos.desktop.promo.jar`** | `pos.desktop.promo` | Engine kalkulasi promo & diskon offline di mesin kasir. |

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
3. **Promo Engine (`pos.desktop.promo.jar`)**
   - Diskon item & diskon transaksi (persentase atau nominal).
   - Promo beli X gratis Y, bundling/paket, dan harga bertingkat/member.
   - Validasi periode aktif, jam berlaku, dan aturan kombinasi promo.
4. **Perangkat Keras (`pos.desktop.printer.jar`, `pos.desktop.edc.jar`)**
   - Cetak struk penjualan, salinan struk (reprint), dan laporan tutup shift.
   - Trigger buka laci kasir (cash drawer) otomatis saat pembayaran tunai.
   - Komunikasi dengan terminal EDC beserta penanganan timeout & retry.

### B. Sinkronisasi & Offline-First (`pos.desktop.apiclient.jar` & `pos-api`)
1. **Download Master & Harga (Delta Sync)**
   - Sinkronisasi bertahap berdasarkan timestamp/versi untuk produk, kategori, harga per site, dan aturan promo.
2. **Upload Transaksi & Shift**
   - Antrean lokal di Firebird saat offline; worker otomatis mengirim ulang saat koneksi kembali tersedia dengan exponential backoff.
   - Idempotency key mencegah duplikasi transaksi di PostgreSQL.
3. **Distribusi Update (`updater/`)**
   - Pengecekan manifest versi per-JAR (`pos.desktop.jar`, `pos.desktop.printer.jar`, `pos.desktop.edc.jar`, `pos.desktop.apiclient.jar`, `pos.desktop.promo.jar`).
   - Unduh paket JAR baru, verifikasi checksum SHA-256, dan mekanisme rollback jika startup gagal.

### C. Back-Office Admin (`pos-admin`)
1. **Master Data & Harga**
   - CRUD produk, kategori, pajak, satuan, dan daftar harga (termasuk harga khusus per site).
   - Manajemen aturan promo dan jadwal aktifnya.
2. **Manajemen Site, Terminal & Pengguna**
   - Registrasi site & terminal kasir (device ID).
   - Manajemen user & Role-Based Access Control (RBAC): Admin, Supervisor, Kasir.
3. **Monitoring & Laporan**
   - Status kesehatan & sinkronisasi tiap terminal kasir.
   - Laporan penjualan harian/periode, per site, per kasir, metode pembayaran, dan rekap shift.

---

## 4. Rencana Teknis Implementasi (Tahapan)

1. **Fase 1 — Fondasi** *(Selesai)*
   - Struktur monorepo Gradle (`settings.gradle`, `build.gradle`), `docker-compose.yml`, `.gitattributes`, `.gitignore`.
   - Single Source of Truth skema awal PostgreSQL (`shared-db/migrations/`), Firebird (`shared-db/firebird/init_local.sql`), seed (`shared-db/seed/`), dan kontrak `shared-contracts/openapi.yaml`.
2. **Fase 2 — `pos.admin` (Fondasi Enterprise Data)** *(Berjalan / Hampir Selesai)*
   - **Sudah ada:** Migrasi Flyway (`V1`–`V19`), Auth & RBAC (`User`, `Role`, menu access), Dashboard, Audit Log, Master Data (`Unit`, `Brand`, `Partner`, `SKU`, `BranchPrice`, `Site`, `Sitetype`, `Sitegrade`, `Terminal`, `Device`, `PaymentMethod`, `Customer`, `Salesperson`, `Binset`), Promo (`PromoController`), serta Transaksi, Shift & Laporan (`Sales`, `Shift`, `Report`).
   - **Sisa target:** Penyempurnaan laporan/export, kelengkapan audit trail operasi sensitif, dan test integrasi `pos-admin`.
3. **Fase 3 — `pos.desktop`, `pos.api`, dan Sinkronisasi** *(Tahap Berikutnya)*
   - **`pos.api` (`pos-api`)**: Penyelarasan kontrak `openapi.yaml` dengan skema terbaru (termasuk `promoitem`, `sku_branch_price`, master referensi), pembaruan manifest JAR `pos.desktop.*.jar`, serta test unit/integrasi delta sync & idempotency.
   - **`pos.desktop` (`pos-desktop`)**: Refactor package `com.pos.desktop` ke `pos.desktop`, pemisahan multi-JAR (`pos.desktop.jar`, `pos.desktop.printer.jar`, `pos.desktop.edc.jar`, `pos.desktop.apiclient.jar`, `pos.desktop.promo.jar`), DAO Firebird lokal, UI kasir FXML (shift, POS, hold/recall, multi-payment, void/retur), promo engine offline, driver printer/EDC, worker sync offline-first, `updater/` self-update, serta verifikasi E2E & multiplatform (Ubuntu, Windows, macOS).
