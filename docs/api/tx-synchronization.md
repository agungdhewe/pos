# Algoritma Sinkronisasi Transaksi (`pos-desktop` -> `pos-api` -> PostgreSQL)

Dokumen ini menjelaskan mekanisme upload transaksi penjualan dari `pos-desktop` (Firebird) ke server pusat melalui `pos-api` (PostgreSQL) dengan tetap menjaga sifat **immutable** pada tabel transaksi.

---

## Arsitektur & Prinsip Desain

```mermaid
flowchart LR
    POS["pos-desktop (Firebird)"] -->|"1. Insert tx + outbox (PENDING)"| OUT["tx_sync_outbox (Firebird)"]
    OUT -->|"2. Worker upload (Exponential Backoff)"| API["pos-api (REST)"]
    API -->|"3. Idempotent Insert (tx_id TSID)"| PG["pos-admin (PostgreSQL)"]
```

- **Tabel `sales_tx`, `sales_tx_item`, dan `sales_tx_payment` tidak memerlukan field sync tambahan** agar tetap 100% *immutable* (tidak pernah di-`UPDATE`).
- Status antrean upload di sisi lokal (`pos-desktop`) dikelola di tabel terpisah **`tx_sync_outbox`** pada Firebird:
  - `tx_id` (`int8`, PK/FK ke `sales_tx`)
  - `sync_status` (`varchar(20)` — `'PENDING'`, `'SYNCED'`, `'FAILED'`)
  - `retry_count` (`int2`, default `0`)
  - `next_retry_at` (`timestamp`, nullable)
  - `last_error` (`varchar(255)`, nullable)
  - `synced_at` (`timestamp`, nullable)

---

## Langkah Algoritma Upload Transaksi

### 1. Pencatatan Lokal di `pos-desktop` (Saat Checkout)
Dalam **satu transaksi database Firebird**:
1. `INSERT` ke `sales_tx`, `sales_tx_item`, dan `sales_tx_payment` (dengan `tx_id` TSID 64-bit).
2. `INSERT` ke `tx_sync_outbox` dengan `sync_status = 'PENDING'`.

### 2. Pengiriman oleh Background Worker (`pos.desktop.apiclient.jar`)
1. **Ambil Antrean:**
   - Worker mengambil batch `tx_id` dari `tx_sync_outbox` di mana `sync_status IN ('PENDING', 'FAILED')` dan `(next_retry_at IS NULL OR next_retry_at <= CURRENT_TIMESTAMP)`, diurutkan berdasarkan `tx_id ASC`.
2. **Pastikan `shift` Sudah Tersinkron:**
   - Sebelum atau bersamaan dengan upload `sales_tx`, pastikan data `shift` (`shift_id`) terkait sudah dikirim ke `pos-api` agar foreign key `shift_id` di PostgreSQL valid.
3. **Kirim Payload ke `pos-api`:**
   - `pos.desktop.apiclient.jar` membaca data lengkap (`sales_tx` + `sales_tx_item` + `sales_tx_payment`) lalu mengirimkannya ke endpoint `POST /api/v1/sync/transactions`.

### 3. Penerimaan & Idempotency di `pos-api` (PostgreSQL)
1. **Cek Idempotency (`tx_id`):**
   - `pos-api` mengecek apakah `tx_id` sudah ada di tabel `sales_tx` PostgreSQL.
   - Jika **sudah ada**, langsung kembalikan HTTP `200 OK` (atau `201 Created`) tanpa melakukan `INSERT` ulang.
2. **Atomic Insert:**
   - Jika belum ada, `pos-api` menyimpan `sales_tx`, `sales_tx_item`, dan `sales_tx_payment` dalam **satu transaksi database PostgreSQL**.
   - Kembalikan HTTP `201 Created` jika berhasil.

### 4. Update Status di `tx_sync_outbox` (Firebird)
- **Jika `pos-api` mengembalikan sukses (`200`/`201`):**
  - Update `tx_sync_outbox`: set `sync_status = 'SYNCED'`, `synced_at = CURRENT_TIMESTAMP`, `last_error = NULL`.
- **Jika gagal (offline, timeout, atau error 5xx):**
  - Update `tx_sync_outbox`: naikkan `retry_count`, set `sync_status = 'FAILED'`, catat `last_error`, dan hitung `next_retry_at` menggunakan **exponential backoff** (misalnya 10s, 30s, 1m, 5m, maksimal 15m).
