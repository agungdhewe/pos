# docs/setup.md — Rencana Setup Environment Monorepo POS System

Dokumen ini adalah blueprint eksekusi untuk menyiapkan struktur direktori, konfigurasi build, dependensi, dan file dasar proyek **POS System**.

## 1. Arsitektur & Tech Stack
- **Build Tool:** Gradle (Groovy DSL `build.gradle`, gunakan Gradle Wrapper `./gradlew` di Ubuntu/macOS dan `gradlew.bat` di Windows).
- **Java Version:** Java 25 (gunakan Gradle Java Toolchain agar konsisten di semua OS, serta fitur modern seperti `record`, pattern matching, virtual threads jika relevan).
- **Multiplatform Development (Windows, Ubuntu, macOS):**
  - `pos-desktop` menggunakan plugin `org.openjfx.javafxplugin` agar dependensi native JavaFX otomatis menyesuaikan OS & arsitektur (Windows, Linux/Ubuntu, macOS Intel/Apple Silicon).
  - Hindari hardcoded path OS-spesifik (`\` atau `/`) di kode maupun konfigurasi; gunakan `Path.of(...)` / `Paths.get(...)` dan variabel environment.
  - Pastikan `gradlew` memiliki permission executable (`+x`) dan gunakan `.gitattributes` agar script shell tidak rusak oleh CRLF di Windows.
- **Struktur:** Monorepo `pos-system/` dengan 3 aplikasi utama dan 2 folder shared.
- **Database Server:** PostgreSQL (diakses bersama oleh `pos-api` dan `posadmin`).
- **Database Lokal (Mesin Kasir):** Firebird SQL (embedded atau lokal di mesin kasir).

### Pembagian Modul
1. **`pos-desktop/`** — Mesin Kasir (Java 25, JavaFX 25, Firebird SQL via Jaybird driver). Dirancang modular agar mendukung **self-update** dan dipecah menjadi beberapa JAR: `pos.jar`, `printer.jar`, `edc.jar`, `pos-api.jar`, dan `promo.jar`.
2. **`pos-api/`** — API Sinkronisasi (Java 25, Spring Boot, REST API khusus untuk `pos-desktop`: download master, update harga, kirim transaksi).
3. **`posadmin/`** — Back-Office Admin (Java 25, Spring Boot, Vanilla JS + CSS + HTML modern, tanpa frontend framework eksternal).
4. **`shared-db/`** — Single Source of Truth untuk skema database PostgreSQL (migrasi Flyway/SQL & seed data).
5. **`shared-contracts/`** — Kontrak API OpenAPI (`openapi.yaml`) untuk sinkronisasi antara `pos-desktop` dan `pos-api`.

---

## 2. Target Struktur Direktori

Antigravity harus membuat struktur direktori dan file awal berikut:

```text
pos-system/
├── .antigravity/
│   └── rules.md                 # Aturan kerja AI & batasan antar-modul
├── GEMINI.md                    # Konteks global proyek untuk agentic AI
├── docs/
│   └── setup.md                 # File rencana setup ini
├── .gitignore                   # Ignore build/, .gradle/, .idea/, .vscode/, *.fdb, *.env
├── settings.gradle              # Konfigurasi multi-project Gradle (pos-desktop, pos-api, posadmin)
├── build.gradle                 # Konfigurasi global Gradle (Java 25, repository, plugin bersama)
├── gradlew                      # Gradle Wrapper script (Linux/macOS)
├── gradlew.bat                  # Gradle Wrapper script (Windows)
├── gradle/                      # Gradle Wrapper JAR & properties
├── docker-compose.yml           # PostgreSQL lokal untuk development & testing
├── shared-db/
│   ├── migrations/
│   │   └── V1__init_schema.sql  # Placeholder/skema awal PostgreSQL
│   ├── firebird/
│   │   └── init_local.sql       # Placeholder/skema awal Firebird SQL (pos-desktop)
│   └── seed/
│       └── seed_dev.sql         # Data dummy produk & harga untuk testing
├── shared-contracts/
│   └── openapi.yaml             # Kontrak awal endpoint sync (master, harga, transaksi)
├── pos-desktop/
│   ├── build.gradle             # Konfigurasi multi-JAR (pos.jar, printer.jar, edc.jar, pos-api.jar, promo.jar) & JavaFX 25
│   └── src/main/
│       ├── java/com/pos/desktop/
│       │   ├── MainApp.java
│       │   ├── config/          # Konfigurasi koneksi Firebird & URL pos-api
│       │   ├── db/              # DAO / Repository lokal Firebird
│       │   ├── sync/            # Worker sinkronisasi ke pos-api
│       │   ├── updater/         # Mekanisme self-update per-JAR
│       │   └── ui/              # Controller JavaFX (layout UI wajib menggunakan FXML, bukan hardcoded di Java)
│       └── resources/
│           ├── fxml/            # Definisi tampilan UI JavaFX (.fxml)
│           └── css/
├── pos-api/
│   ├── build.gradle             # Java 25, Spring Boot Web, Data JPA/JDBC, PostgreSQL
│   └── src/main/
│       ├── java/com/pos/api/
│       │   ├── PosApiApplication.java
│       │   ├── config/
│       │   ├── controller/      # Endpoint: /api/v1/master, /api/v1/prices, /api/v1/transactions
│       │   ├── dto/             # Java records sesuai openapi.yaml
│       │   ├── repository/
│       │   └── service/
│       └── resources/
│           └── application.yml  # Koneksi ke PostgreSQL (tanpa Flyway auto-migrate)
└── posadmin/
    ├── build.gradle             # Java 25, Spring Boot Web, Data JPA/JDBC, PostgreSQL, Flyway
    └── src/main/
        ├── java/com/pos/admin/
        │   ├── PosAdminApplication.java
        │   ├── config/
        │   ├── controller/      # REST API internal untuk UI admin
        │   ├── dto/
        │   ├── repository/
        │   └── service/
        └── resources/
            ├── application.yml  # Koneksi ke PostgreSQL + Flyway mengarah ke ../shared-db/migrations
            └── static/
                ├── index.html
                ├── css/
                │   └── style.css
                └── js/
                    └── app.js
