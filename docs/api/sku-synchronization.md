# Algoritma Sinkronisasi Master `sku`

Dokumen ini menjelaskan alur dan algoritma sinkronisasi master data `sku` di antara tiga entitas:
1. **Sistem Utama (Inventory)** — sumber kebenaran (*source of truth*) master item.
2. **`pos-admin` (PostgreSQL)** — pusat data back-office POS dan penyedia data master.
3. **`pos-desktop` (Firebird)** — database lokal offline-first di mesin kasir (melalui `pos-api`).

---

## Arsitektur Aliran Data

```mermaid
flowchart LR
    INV["Sistem Utama (Inventory)"] -->|"1. Delta Sync (source_updated_at)"| ADM["pos-admin (PostgreSQL)"]
    ADM -->|"2. Delta Sync via pos-api (sync_version)"| DESK["pos-desktop (Firebird)"]
```

---

## Tahap 1: Sistem Utama (Inventory) -> `pos-admin` (PostgreSQL)

Sinkronisasi ini menggunakan **timestamp-based delta sync** dengan acuan `source_updated_at`.

### Langkah Algoritma
1. **Ambil Cursor Terakhir:**
   - `pos-admin` membaca nilai `MAX(source_updated_at)` dari tabel `sku` di PostgreSQL (atau dari tabel metadata/checkpoint sync).
   - Jika belum pernah sync, gunakan nilai awal (misalnya `1970-01-01 00:00:00`).
2. **Pull / Receive Data dari Sistem Utama:**
   - Ambil batch data `sku` dari Sistem Utama yang memiliki `source_updated_at >= last_source_updated_at` (urutkan berdasarkan `source_updated_at ASC, sku_id ASC` dengan batas `batch_size`, misalnya 500–1000 baris).
3. **Validasi Data:**
   - Pastikan aturan diskon terpenuhi (`disctype IN ('NONE', 'VALUE', 'RATE')`, `discvalue >= 0`, dan jika `'RATE'` maka `discvalue <= 100`).
   - Jika ada baris yang tidak valid, catat ke log error/dead-letter untuk ditindaklanjuti tanpa menghentikan batch yang valid.
4. **Upsert ke PostgreSQL (`pos-admin`):**
   - Lakukan `INSERT ... ON CONFLICT (sku_id) DO UPDATE` dalam satu transaksi database per batch.
   - Hanya update baris jika data berubah atau `EXCLUDED.source_updated_at > sku.source_updated_at`.
   - Saat insert/update berhasil:
     - Set `updated_at = CURRENT_TIMESTAMP`.
     - Naikkan `sync_version` menggunakan sequence/monotonic counter global di PostgreSQL (misalnya `nextval('sku_sync_version_seq')`).
     - Set `synced_at = CURRENT_TIMESTAMP`.
5. **Ulangi Hingga Selesai:**
   - Lanjutkan ke batch berikutnya hingga tidak ada lagi data baru dari Sistem Utama.

> **Catatan:** Penggunaan `>=` pada `source_updated_at` mencegah data terlewat jika ada beberapa SKU yang diperbarui pada detik yang sama; duplikasi diatasi oleh `ON CONFLICT (sku_id) DO UPDATE`.

---

## Tahap 2: `pos-admin` / `pos-api` -> `pos-desktop` (Firebird)

Sinkronisasi ke mesin kasir menggunakan **version-based delta sync** dengan acuan `sync_version` agar tidak bergantung pada kesesuaian jam (*clock skew*) antar mesin kasir.

### Langkah Algoritma
1. **Ambil Cursor Lokal di `pos-desktop`:**
   - `pos-desktop` membaca `last_sync_version` dari tabel `sku` lokal (`COALESCE(MAX(sync_version), 0)`) atau tabel checkpoint lokal di Firebird.
2. **Request Delta ke `pos-api`:**
   - `pos.desktop.apiclient.jar` memanggil endpoint sync dengan menyertakan `site_id` dan `last_sync_version` (misalnya `GET /api/v1/sync/sku?branchId={site_id}&sinceVersion={last_sync_version}&limit=500`).
3. **Query & Resolusi Harga di `pos-api` (PostgreSQL):**
   - `pos-api` mengambil perubahan `sku` (atau `sku_branch_price`) dengan `sync_version > :sinceVersion` untuk `site_id` terkait.
   - `pos-api` melakukan **resolusi harga aktif**: jika ada `sku_branch_price` yang aktif untuk `site_id` pada periode saat ini, gunakan `sellprice`, `disctype`, `discvalue` dari `sku_branch_price`; jika tidak, gunakan nilai default dari `sku`.
   - Sertakan `max_version` pada response agar client tahu apakah masih ada halaman berikutnya (`has_more`).
4. **Upsert ke Firebird (`pos-desktop`):**
   - `pos-desktop` menyimpan batch ke Firebird menggunakan `UPDATE OR INSERT INTO sku (...) MATCHING (sku_id)` dalam satu transaksi lokal.
   - Perbarui `synced_at = CURRENT_TIMESTAMP` pada baris yang diterima.
5. **Ulangi Hingga `has_more = false`:**
   - Perbarui `last_sync_version` dengan `sync_version` tertinggi dari batch yang berhasil disimpan, lalu lanjutkan hingga semua perubahan selesai diunduh.

---

## Penanganan Kasus Khusus

1. **Penonaktifan Item (`sku_isdisabled = true`):**
   - Jangan melakukan *hard delete* pada `sku` di `pos-admin` maupun `pos-desktop` agar histori transaksi lama tetap valid.
   - Sistem Utama cukup mengirim `sku_isdisabled = true`, yang otomatis menaikkan `sync_version` sehingga kasir menonaktifkan item tersebut pada transaksi berikutnya.
2. **Koneksi Terputus / Offline (`pos-desktop`):**
   - Jika gagal saat mengunduh atau menyimpan batch, `last_sync_version` tidak dimajukan.
   - Worker di `pos.desktop.apiclient.jar` melakukan retry otomatis dengan *exponential backoff* saat koneksi kembali tersedia.
3. **Idempotency:**
   - Karena kedua tahap menggunakan `sku_id` sebagai kunci upsert, pengiriman ulang batch yang sama tidak akan menimbulkan duplikasi data.

---

## Sinkronisasi `sku_barcode` (Multi-Barcode per SKU)

- Setiap `sku` dapat memiliki lebih dari satu barcode pada tabel `sku_barcode` (`barcode_id`, `sku_id`, `barcode`, `is_primary`, `sync_version`, `is_active`).
- Sinkronisasi `sku_barcode` ke `pos-desktop` mengikuti mekanisme **delta sync berbasis `sync_version`** (mengambil baris dengan `sync_version > last_barcode_sync_version`) agar mesin kasir dapat melakukan scan semua barcode aktif untuk SKU terkait secara offline.
