# Aturan Kerja AI & Batasan Antar-Modul

1. **Isolasi Modul:**
   - `pos-desktop` tidak boleh mengakses PostgreSQL secara langsung; semua sinkronisasi harus melalui `pos-api`.
   - `pos-api` tidak boleh mengaktifkan Flyway auto-migrate (`spring.flyway.enabled=false`).
   - `posadmin` adalah satu-satunya modul yang menjalankan migrasi Flyway dari `shared-db/migrations`.

2. **Single Source of Truth:**
   - Skema database PostgreSQL dikelola di `shared-db/migrations/`.
   - Skema database lokal Firebird dikelola di `shared-db/firebird/`.
   - Kontrak API sinkronisasi didefinisikan di `shared-contracts/openapi.yaml`.

3. **Frontend `posadmin` (Modular & Pemisahan HTML dari JS):**
   - Gunakan Vanilla HTML, CSS, dan JavaScript modern (ES Modules) di `posadmin/src/main/resources/static/`.
   - Jangan menambahkan framework frontend eksternal (React, Vue, Angular, dll).
   - `static/index.html` hanya berfungsi sebagai *shell* utama (navbar, sidebar, `#filterBarContainer`, `#content`, dan modal global bersama).
   - Setiap menu wajib ditulis modular (1-ke-1) dengan memisahkan HTML dari JS:
     - Markup tampilan disimpan di `static/views/menus/<namaMenu>.html` menggunakan `<template data-tpl="...">` (`filter`, `actions`, `view`, `detail`, `form`, `modal`, dll.).
     - Logika bisnis, event handler, dan fetch API disimpan di `static/js/menus/<namaMenu>.js` dan dirender melalui `static/js/core/template.js` (`renderTemplate`, `renderList`, `fillForm`).
   - Dilarang menulis markup HTML inline di dalam `static/js/menus/*.js` agar kode tetap *readable* dan *editable*.
