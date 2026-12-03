# Aplikasi Kasir Toko Sinar Mart

Aplikasi kasir desktop (Java Swing) untuk SAS Pemrograman Berbasis Teks dan Grafis, XI RPL.
Dibuat dengan NetBeans 22 dan JDK 22. Library: Gson 2.15.0 (`lib/`) untuk JSON, MySQL Connector/J 26.7.0 (`lib/`) untuk database, JUnit 4 untuk test.

## Cara menjalankan

- Nyalakan **MySQL di XAMPP Control Panel** (database `sinar_mart` harus sudah ada; kalau belum, import `database/sinar_mart.sql` lewat phpMyAdmin).
  Pengaturan koneksi ada di `db.properties` (bawaan: `root` tanpa password, `localhost:3306/sinar_mart`).
- Lewat NetBeans: buka project `AplikasiKasir`, lalu Run (F6).
- Lewat file jar: `java -jar dist/AplikasiKasirSinarMart.jar` (folder `dist/lib` harus ikut, isinya Gson dan MySQL Connector)
- Menjalankan unit test: klik kanan project > Test (Alt+F6).

Data disimpan di folder `data/` (dibuat otomatis di folder tempat aplikasi dijalankan):

| File | Isi |
|---|---|
| `data/barang.json` | daftar barang dan stok |
| `data/riwayat_transaksi.json` | semua transaksi lunas + status kirim (antrean) |
| `data/shift.json` | data shift dan rekap tutup kasir |
| `data/nomor_transaksi.properties` | nomor terakhir per tanggal |
| `data/struk/*.txt` | struk yang sudah dicetak |

### Database MySQL (server pusat / web pemilik)

`LayananServer` sekarang kelas abstrak dengan dua turunan:

- `LayananServerMySQL`: dipakai aplikasi, menulis ke database `sinar_mart` di XAMPP.
- `LayananServerFile`: dipakai unit test, menyimpan ke file JSON supaya test tidak mengubah database asli.

| Tabel | Dipakai untuk |
|---|---|
| `barang` | daftar barang, harga, stok (dibaca saat aplikasi dibuka, salinannya disimpan di `data/barang.json` untuk offline) |
| `pengguna` | nama/username kasir harus terdaftar (peran `kasir` atau `pemilik`), misalnya `rina` |
| `shift` | buka shift = INSERT, tutup shift = `CALL sp_tutup_shift` |
| `transaksi` | header transaksi; kolom `kunci_idempoten` (UNIQUE) mencegah transaksi dobel |
| `detail_transaksi` | rincian barang; trigger `tg_detail_transaksi_ai` mengurangi stok di database |

Kalau MySQL mati atau tombol **Putus Koneksi** ditekan, transaksi tetap tersimpan di `data/` dan dikirim otomatis saat tersambung lagi.
Shift yang dibuka saat offline didaftarkan ke tabel `shift` waktu transaksinya dikirim.

## Struktur kelas

```
src
├── aplikasikasir/AplikasiKasir.java   main
├── Model
│   ├── Barang                kode, harga, stok; cek & kurangi stok
│   ├── DetailTransaksi       1 baris barang di keranjang (harga disalin saat itu)
│   ├── Transaksi             keranjang, subtotal, diskon, total, bayar
│   ├── Pembayaran (abstract) validasi pembayaran
│   │   ├── Tunai             tolak uang kurang, hitung kembalian
│   │   └── NonTunai          QRIS / Transfer, harus ada bukti lunas
│   ├── Shift                 modal awal, rekap penjualan, tutup & kunci
│   ├── DaftarShift           cek 1 kasir 1 shift terbuka
│   ├── Struk                 bikin teks struk dari Transaksi, simpan .txt
│   ├── PenomoranTransaksi    TRX-yyyymmdd-nnnn
│   ├── Format                format rupiah
│   └── KasirException        pesan error aturan bisnis
├── Layanan
│   ├── AntreanKirim          kirim transaksi "Menunggu kirim" ke server
│   ├── LayananServer         simulasi server, bisa online/offline
│   ├── PenyimpananLokal      baca/tulis JSON
│   ├── Json                  baca/tulis JSON (pakai Gson)
│   └── SistemKasir           penghubung GUI dengan objek-objek di atas
└── UI
    ├── FormBukaShift
    ├── FormKasir             tab Transaksi, Riwayat, Tutup Shift
    └── DialogStruk
```

### Interaksi antar objek

- `Transaksi.tambahBarang()` memanggil `Barang.stokCukup()`, dan `Transaksi.bayar()` memanggil `Barang.kurangiStok()`.
- `Transaksi.bayar()` memanggil `Pembayaran.proses(total)` -> `Tunai`/`NonTunai` memvalidasi sendiri (polimorfisme).
- `Struk` dibuat dari objek `Transaksi` yang sudah lunas.
- `Shift.catatTransaksi()` menambah rekap tunai/QRIS/transfer.
- `AntreanKirim.kirimSemua()` memanggil `LayananServer.terimaTransaksi()`.
- GUI hanya memanggil method `SistemKasir` / objek model, perhitungan tidak ditulis di GUI.

### Deviasi dari model

- Ditambah kelas `SistemKasir` sebagai penghubung supaya GUI tidak langsung mengatur file dan server.
- Ditambah `DaftarShift` karena aturan 9 butuh melihat semua shift, bukan satu shift saja.
- Server pusat memakai database MySQL `sinar_mart` (XAMPP). Tombol Putus Koneksi tetap ada untuk simulasi.
- Retur (P5), pengadaan barang (P2), dan laporan pemilik (P6 bagian laporan) belum dibuat karena tidak diminta di tugas.

## Aturan bisnis yang diterapkan

| Aturan | Di mana |
|---|---|
| 2. Stok tidak cukup ditolak | `Transaksi.cekStok()`, `Barang.kurangiStok()` |
| 3. Diskon 5% jika total > Rp100.000 (pas 100.000 tidak) | `Transaksi.getDiskon()` |
| 4. Tunai kurang ditolak, lebihnya jadi kembalian | `Tunai.validasi()`, `Tunai.getKembalian()` |
| 5. Nomor TRX otomatis berurutan | `PenomoranTransaksi` |
| 6. Transaksi lunas tidak bisa diubah/dihapus | `Transaksi.cekBolehDiubah()` |
| 8. Peringatan stok minimum | `Barang.stokMenipis()`, teks merah di pilihan barang |
| 9. Satu kasir satu shift terbuka | `DaftarShift.bukaShift()` |

## Offline dan kirim ulang (Bukti 1 & 2)

Masalah di Bukti 2: transaksi yang sama tercatat dua kali di web pemilik dengan nomor berbeda,
karena kasir mengirim ulang setelah respons server tidak sampai.

Cara aplikasi ini mencegahnya:

1. Waktu objek `Transaksi` dibuat, langsung dibuat **kunci unik (UUID)**. Kunci ini tidak pernah dibuat ulang.
2. Nomor TRX dibuat di komputer kasir saat lunas, bukan oleh server.
3. Setelah lunas, transaksi **disimpan dulu ke file lokal** dengan status `Menunggu kirim`, baru dikirim.
4. Kalau offline / gagal, transaksi tetap di antrean dan dicoba lagi tiap 5 detik atau lewat tombol "Kirim Ulang".
5. Server menyimpan daftar kunci yang sudah diterima. Kalau kunci yang sama datang lagi, server menjawab `SUDAH_ADA` dan **tidak mencatat lagi**.
6. Struk dicetak dari proses bayar, bukan dari proses kirim, jadi kirim ulang tidak mencetak struk lagi. Cetak ulang dari riwayat diberi tanda `** CETAK ULANG **`.

Simulasi di aplikasi:
- Tombol **Putus Koneksi** di kanan atas -> indikator jadi OFFLINE.
- Centang **Simulasi respons server hilang** di tab Riwayat -> data sampai di server tapi kasir menganggap gagal (persis Bukti 1). Saat dikirim ulang, server mengabaikannya dan jumlah di server tetap 1.
- Tombol **Data Server** untuk membuktikan tidak ada transaksi dobel.

## Pengujian

### Unit test (JUnit 4) - 18 test, semua lulus

| No | Test | Yang diuji |
|---|---|---|
| 1 | `hitungSesuaiContohStruk` | subtotal 119.000, diskon 5.950, total 113.050, kembali 6.950 |
| 2 | `tepat100RibuTidakDapatDiskon` | batas diskon tepat Rp100.000 |
| 3 | `lebihSedikitDari100RibuDapatDiskon` | Rp100.001 dapat diskon |
| 4 | `stokTidakCukupDitolak` | aturan 2 |
| 5 | `stokDikurangiSetelahLunas` | stok berkurang setelah bayar |
| 6 | `uangTunaiKurangDitolakDanStokTidakBerubah` | aturan 4 |
| 7 | `nonTunaiBelumAdaBuktiDitolak` | QRIS tanpa bukti ditolak |
| 8 | `transaksiLunasTidakBisaDiubahAtauDihapus` | aturan 6 |
| 9 | `nomorTransaksiBerurutan` | aturan 5 |
| 10 | `kunciUnikTidakBerubahSetelahBayar` | kunci dibuat sekali |
| 11 | `shiftKeduaKasirSamaDitolak` | aturan 9 |
| 12 | `selisihTutupShift` | data Bukti 5: selisih -Rp5.000 |
| 13 | `strukSamaDenganContohSoal` | format struk |
| 14 | `offlineMasukAntreanLaluTerkirimSaatOnline` | antrean offline |
| 15 | `responsHilangLaluKirimUlangTidakDobel` | Bukti 1-2 |
| 16 | `kirimanDenganKunciSamaDiabaikanServer` | idempotensi server |
| 17 | `antreanTetapAdaSetelahAplikasiDibukaUlang` | data lokal aman setelah restart |
| 18 | `serverIngatKunciSetelahRestart` | server tetap menolak duplikat |

### Uji manual (isi screenshot sendiri)

| No | Skenario | Langkah | Hasil yang diharapkan | Hasil | Bukti |
|---|---|---|---|---|---|
| 1 | Transaksi Bukti 1 | Beras 1, Minyak 2, Teh 3, tunai 120.000 | Total 113.050, kembali 6.950, struk sesuai contoh | | |
| 2 | Belanja pas 100.000 | | Diskon Rp0 | | |
| 3 | Stok kurang | masukkan jumlah > stok | Muncul pesan stok tidak cukup | | |
| 4 | Uang kurang | bayar < total | Pembayaran ditolak | | |
| 5 | Shift kedua | buka shift dengan nama kasir yang masih terbuka | Ditolak | | |
| 6 | Ubah transaksi lunas | tab Riwayat > Hapus | Ditolak (aturan 6) | | |
| 7 | Offline | Putus Koneksi > transaksi | Status "Menunggu kirim", struk tetap tercetak | | |
| 8 | Online lagi | Sambungkan kembali | Status "Terkirim", data server +1 | | |
| 9 | Respons hilang | centang simulasi > transaksi > kirim ulang | Data server tetap 1, tidak dobel | | |
| 10 | Tutup shift | isi uang fisik | Selisih tampil, shift terkunci | | |

## Referensi dan library pihak ketiga

| Bagian | Sumber | Lisensi |
|---|---|---|
| `Layanan/Json.java` memakai library Gson 2.15.0 | https://github.com/google/gson , panduan: https://google.github.io/gson/UserGuide.html | Apache 2.0 |
| Cetak struk ke printer (`DialogStruk.cetakKePrinter`) pakai `JTextComponent.print()` | Tutorial Oracle "Printing Text": https://docs.oracle.com/javase/tutorial/uiswing/misc/printtext.html | dokumentasi resmi Java |
| Unit test | JUnit 4.13.2 bawaan NetBeans | EPL 1.0 |

## Pembagian tugas

| Anggota | Bagian |
|---|---|
| ... | model (Barang, Transaksi, Pembayaran) |
| ... | Shift, Struk, tutup kasir |
| ... | AntreanKirim, LayananServer, penyimpanan JSON |
| ... | GUI dan pengujian |
