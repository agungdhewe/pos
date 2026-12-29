# QA Checklist: <Nama Domain / Fitur>

- **Acuan Spesifikasi:** [../modules/<nama-modul>.md](../modules/<nama-modul>.md)
- **Build / Versi:** `<isi versi/commit>`
- **Tanggal Uji:** `<YYYY-MM-DD>`
- **Tester:** `<nama>`

---

## 1. <Sub-bagian Pengujian>

| ID | Skenario | Role / Precondition | Langkah | Expected Result | Status | Catatan |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `MOD-01` | Contoh skenario positif | `ADMIN`, sudah login | 1. Buka menu ...<br>2. Isi form valid<br>3. Klik Simpan | Data tersimpan, muncul di grid, HTTP `200` | ` ` | |
| `MOD-02` | Contoh skenario negatif | `ADMIN` | 1. Kosongkan field wajib<br>2. Klik Simpan | Ditolak dengan HTTP `400` dan pesan validasi jelas | ` ` | |

---

## 2. Catatan Temuan / Defect
| Defect ID | Referensi Test ID | Ringkasan Masalah | Severity | Status |
| :--- | :--- | :--- | :---: | :---: |
| | | | | |
