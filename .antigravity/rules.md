# Aturan Kerja AI & Batasan Antar-Modul

1. **Isolasi Modul:**
   - `pos-desktop` tidak boleh mengakses PostgreSQL secara langsung; semua sinkronisasi harus melalui `pos-api`.
   - `pos-api` tidak boleh mengaktifkan Flyway auto-migrate (`spring.flyway.enabled=false`).
   - `posadmin` adalah satu-satunya modul yang menjalankan migrasi Flyway dari `shared-db/migrations`.

2. **Single Source of Truth:**
   - Skema database PostgreSQL dikelola di `shared-db/migrations/`.
   - Skema database lokal Firebird dikelola di `shared-db/firebird/`.
   - Kontrak API sinkronisasi didefinisikan di `shared-contracts/openapi.yaml`.

3. **Frontend `posadmin`:**
   - Gunakan Vanilla HTML, CSS, dan JavaScript modern di `posadmin/src/main/resources/static/`.
   - Jangan menambahkan framework frontend eksternal (React, Vue, Angular, dll).
