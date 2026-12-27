# Enterprise POS System

Monorepo untuk sistem Point of Sale (POS) berbasis **Java 25** dan **Gradle** dengan arsitektur *offline-first*.

## Gambaran Umum Project

Sistem terdiri dari tiga aplikasi utama yang saling terhubung:

```
 [pos-desktop]  --(sync REST)-->  [pos-api]  -->  [PostgreSQL]  <--  [pos-admin]
  Kasir offline                    Sync API        DB pusat           Back-office
  (Firebird lokal)                 port 8081                          port 8080
```

### `pos-admin/` — Back-Office Admin
- Spring Boot + Vanilla HTML/CSS/JS (tanpa framework frontend).
- CRUD master data (produk, kategori, pajak, satuan, harga per site), aturan promo, site, terminal, user & RBAC (Admin, Supervisor, Kasir).
- Monitoring status sinkronisasi terminal dan laporan penjualan/shift.
- **Satu-satunya modul yang menjalankan migrasi Flyway** dari `shared-db/migrations/`.
- Port default: **8080**.

### `pos-api/` — REST API Sinkronisasi
- Spring Boot + PostgreSQL, khusus sinkronisasi antara mesin kasir dan server pusat.
- Download master & harga (delta sync), upload transaksi/shift secara **idempotent**, dan manifest update JAR.
- Kontrak API didefinisikan di `shared-contracts/openapi.yaml`. Flyway **tidak** aktif di modul ini.
- Port default: **8081**.

### `pos-desktop/` — Aplikasi Kasir
- JavaFX 25 + FXML, database lokal Firebird (*offline-first*: tetap bisa transaksi tanpa koneksi).
- Modular per-JAR dengan *self-update*: `pos.desktop.jar`, `pos.desktop.printer.jar`, `pos.desktop.edc.jar`, `pos.desktop.apiclient.jar`, `pos.desktop.promo.jar`.
- Main class: `com.pos.desktop.MainApp`.

### Modul pendukung
- **`shared-db/`** — *Single Source of Truth* skema PostgreSQL (`migrations/`), Firebird (`firebird/`), dan data seed (`seed/`).
- **`shared-contracts/`** — Kontrak API OpenAPI (`openapi.yaml`).

## Tech Stack

- **Bahasa:** Java 25
- **Build Tool:** Gradle (Groovy DSL, `./gradlew` / `gradlew.bat`)
- **Database:** PostgreSQL (pusat) & Firebird SQL (lokal kasir)
- **Multiplatform:** Windows, Ubuntu/Linux, dan macOS

## Prasyarat

1. JDK 25 (`java -version`).
2. Docker (untuk PostgreSQL via `docker-compose.yml`) atau PostgreSQL lokal.
3. File `.env` di root project (dibaca otomatis oleh `pos-admin` & `pos-api`) berisi kredensial database. **Jangan commit file ini.**

Jalankan database terlebih dahulu:

```bash
docker compose up -d
```

> Urutan yang disarankan: **PostgreSQL → pos-admin** (menjalankan migrasi Flyway) **→ pos-api → pos-desktop**.

## Build Semua Modul

```bash
# Linux / macOS
./gradlew build          # compile + test + package semua modul
./gradlew test           # hanya test

# Windows
gradlew.bat build
gradlew.bat test
```

---

## 1. pos-admin

```bash
# Compile saja
./gradlew :pos-admin:compileJava

# Build (compile + test + JAR)
./gradlew :pos-admin:build
# Build tanpa test
./gradlew :pos-admin:build -x test

# Jalankan (mode development)
./gradlew :pos-admin:bootRun

# Jalankan dari JAR hasil build
java -jar pos-admin/build/libs/pos-admin-*.jar
```

Akses: <http://localhost:8080>. (Windows: ganti `./gradlew` dengan `gradlew.bat`.)

## 2. pos-api

```bash
# Compile saja
./gradlew :pos-api:compileJava

# Build (compile + test + JAR)
./gradlew :pos-api:build
./gradlew :pos-api:build -x test

# Jalankan (mode development)
./gradlew :pos-api:bootRun

# Jalankan dari JAR hasil build
java -jar pos-api/build/libs/pos-api-*.jar
```

Akses: <http://localhost:8081>.

### Port 8081 sudah dipakai (service sebelumnya masih running)

Jika muncul error `Web server failed to start. Port 8081 was already in use.`, matikan proses lama:

**Linux / macOS**
```bash
# Cari PID yang memakai port 8081
lsof -i :8081
# Kill proses tersebut
kill <PID>
# Jika tidak berhenti, paksa
kill -9 <PID>

# Atau dalam satu perintah
kill -9 $(lsof -t -i :8081)
# Alternatif di Linux
fuser -k 8081/tcp
```

**Windows (Command Prompt / PowerShell)**
```bat
netstat -ano | findstr :8081
taskkill /PID <PID> /F
```
```powershell
# PowerShell satu baris
Stop-Process -Id (Get-NetTCPConnection -LocalPort 8081).OwningProcess -Force
```

> Cara yang sama berlaku untuk `pos-admin` dengan mengganti port menjadi **8080**.
> Jika dijalankan via `bootRun`, menekan `Ctrl+C` di terminal tersebut juga menghentikan service. Bila daemon Gradle masih menahan proses, jalankan `./gradlew --stop`.

## 3. pos-desktop

```bash
# Compile saja
./gradlew :pos-desktop:compileJava

# Build (compile + test + JAR)
./gradlew :pos-desktop:build
./gradlew :pos-desktop:build -x test

# Jalankan aplikasi kasir (JavaFX)
./gradlew :pos-desktop:run

# Membuat distribusi siap pakai (script start + lib/*.jar)
./gradlew :pos-desktop:installDist
# Linux / macOS
pos-desktop/build/install/pos-desktop/bin/pos-desktop
# Windows
pos-desktop\build\install\pos-desktop\bin\pos-desktop.bat
```

### Instance sebelumnya masih running

`pos-desktop` adalah aplikasi desktop dan tidak membuka port HTTP sendiri, tetapi instance lama bisa mengunci database Firebird lokal atau tetap tertahan di background. Tutup jendela aplikasi, atau matikan prosesnya:

**Linux / macOS**
```bash
# Cari proses Java pos-desktop
jps -l | grep com.pos.desktop.MainApp
# atau
pgrep -fl com.pos.desktop.MainApp

# Kill proses
kill <PID>            # atau kill -9 <PID>
pkill -f com.pos.desktop.MainApp
```

**Windows**
```bat
jps -l
taskkill /PID <PID> /F
```

Jika aplikasi terhubung ke server Firebird (port default **3050**) dan port tersebut bermasalah, cek dengan cara yang sama seperti di atas:

```bash
lsof -i :3050          # Linux / macOS
netstat -ano | findstr :3050   # Windows
```

> Hati-hati: kill proses di port 3050 akan mematikan server Firebird itu sendiri. Lakukan hanya jika memang perlu restart Firebird.

---

## Panduan & Dokumentasi

- [docs/admin/database-schema.md](docs/admin/database-schema.md) — Spesifikasi skema database.
- [GEMINI.md](GEMINI.md) — Panduan arsitektur, rencana fitur, dan aturan teknis pengembangan.
