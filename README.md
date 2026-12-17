# Enterprise POS System

Monorepo untuk sistem Point of Sale (POS) berbasis **Java 25** dan **Gradle** dengan arsitektur *offline-first*.

## Arsitektur Modul

- **`pos-desktop/`** — Aplikasi mesin kasir *offline-first* (JavaFX 25 + FXML, Firebird SQL). Mendukung pembaruan modular (*self-update*) per-JAR: `pos.jar`, `printer.jar`, `edc.jar`, `pos-api.jar`, dan `promo.jar`.
- **`pos-api/`** — REST API sinkronisasi (Spring Boot + PostgreSQL) antara mesin kasir dan server pusat.
- **`posadmin/`** — Aplikasi back-office admin (Spring Boot + Vanilla HTML/CSS/JS) dan pengelola migrasi database Flyway.
- **`shared-db/`** — *Single Source of Truth* skema database PostgreSQL (`migrations/`), Firebird (`firebird/`), dan data seed (`seed/`).
- **`shared-contracts/`** — Kontrak API OpenAPI (`openapi.yaml`) untuk sinkronisasi.

## Tech Stack

- **Bahasa:** Java 25
- **Build Tool:** Gradle (Groovy DSL, `./gradlew` / `gradlew.bat`)
- **Database:** PostgreSQL (pusat) & Firebird SQL (lokal kasir)
- **Multiplatform:** Mendukung Windows, Ubuntu/Linux, dan macOS

## Panduan & Dokumentasi

- [docs/setup.md](docs/setup.md) — Rencana setup environment dan target struktur direktori.
- [GEMINI.md](GEMINI.md) — Panduan arsitektur, rencana fitur, dan aturan teknis pengembangan.

## Build & Test

```bash
# Linux / macOS
./gradlew build
./gradlew test

# Windows
gradlew.bat build
gradlew.bat test
```
