package Layanan;

import Model.KasirException;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Semua proses selain transaksi kasir: login multi-user, barang & harga (P1), pengadaan
 * barang masuk (P2), retur (P5), kas keluar & laporan (P6), serta halaman pemasok.
 * Datanya langsung ke database sinar_mart yang sama dengan aplikasi web,
 * jadi aturan bisnisnya dibuat sama dengan versi web.
 *
 * @author Mikhael
 */
public class LayananBackOffice {
    public static final String AKSES_DITOLAK = "Akses Ditolak: Anda tidak memiliki wewenang untuk membuka modul ini";
    /** Pesan sama untuk nomor yang tidak ada maupun milik pemasok lain, agar keberadaan dokumen pemasok lain tidak bocor. */
    public static final String DOKUMEN_DITOLAK = "Akses Ditolak: nomor PO/faktur tidak ditemukan atau bukan milik Anda.";
    public static final int BATAS_HARI_RETUR = 2;
    private static final DateTimeFormatter FMT_TGL = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final KoneksiDB koneksi;

    public LayananBackOffice(KoneksiDB koneksi) {
        this.koneksi = koneksi;
    }

    private Connection buka() throws IOException {
        try {
            return koneksi.buka();
        } catch (SQLException e) {
            throw new IOException("Tidak bisa terhubung ke MySQL (cek XAMPP sudah Start): " + e.getMessage(), e);
        }
    }

    // ================= bantuan SQL =================

    private static void isi(PreparedStatement ps, Object... nilai) throws SQLException {
        for (int i = 0; i < nilai.length; i++) {
            Object v = nilai[i];
            if (v instanceof LocalDate) {
                ps.setDate(i + 1, Date.valueOf((LocalDate) v));
            } else if (v instanceof LocalDateTime) {
                ps.setTimestamp(i + 1, Timestamp.valueOf(((LocalDateTime) v).withNano(0)));
            } else {
                ps.setObject(i + 1, v);
            }
        }
    }

    private static List<Map<String, Object>> baris(Connection c, String sql, Object... nilai) throws SQLException {
        List<Map<String, Object>> hasil = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            isi(ps, nilai);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    for (int i = 1; i <= md.getColumnCount(); i++) {
                        Object v = rs.getObject(i);
                        if (v instanceof BigDecimal) {
                            v = ((BigDecimal) v).longValue();
                        } else if (v instanceof Timestamp) {
                            v = ((Timestamp) v).toLocalDateTime();
                        } else if (v instanceof Date) {
                            v = ((Date) v).toLocalDate();
                        }
                        m.put(md.getColumnLabel(i), v);
                    }
                    hasil.add(m);
                }
            }
        }
        return hasil;
    }

    private static Map<String, Object> satu(Connection c, String sql, Object... nilai) throws SQLException {
        List<Map<String, Object>> list = baris(c, sql, nilai);
        return list.isEmpty() ? null : list.get(0);
    }

    private static int ubah(Connection c, String sql, Object... nilai) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            isi(ps, nilai);
            return ps.executeUpdate();
        }
    }

    private static long sisip(Connection c, String sql, Object... nilai) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            isi(ps, nilai);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    /** Jalankan pekerjaan dalam satu transaksi database: berhasil semua atau batal semua. */
    private <T> T transaksi(Kerja<T> kerja) throws IOException, KasirException {
        try (Connection c = buka()) {
            c.setAutoCommit(false);
            try {
                T hasil = kerja.jalankan(c);
                c.commit();
                return hasil;
            } catch (KasirException | SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("ck_barang_harga")) {
                throw new KasirException("Harga jual tidak boleh lebih rendah dari harga beli."
                        + " Minta pemilik menyesuaikan harga jual terlebih dahulu.");
            }
            throw new IOException("Database menolak: " + e.getMessage(), e);
        }
    }

    private <T> T baca(Kerja<T> kerja) throws IOException {
        try (Connection c = buka()) {
            return kerja.jalankan(c);
        } catch (SQLException e) {
            throw new IOException("Data tidak bisa dibaca dari MySQL: " + e.getMessage(), e);
        } catch (KasirException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    private interface Kerja<T> {
        T jalankan(Connection c) throws SQLException, KasirException;
    }

    private static void catatJejak(Connection c, Pengguna p, String tabel, String aksi, Object lama, Object baru, String alasan)
            throws SQLException {
        ubah(c, "INSERT INTO jejak_perubahan (waktu, pengguna_id, tabel, aksi, nilai_lama, nilai_baru, alasan) VALUES (?,?,?,?,?,?,?)",
                LocalDateTime.now(), p == null ? null : p.getId(), tabel, aksi,
                lama == null ? null : Json.tulis(lama), baru == null ? null : Json.tulis(baru), alasan);
    }

    private static Map<String, Object> peta(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    /** Nomor berurutan per hari, sama dengan web: PO-20261204-0001, RTR-20261206-0001. */
    private static String nomorBerikutnya(Connection c, String awalan, String tabel, String kolom) throws SQLException {
        String depan = awalan + "-" + LocalDate.now().format(FMT_TGL) + "-";
        Map<String, Object> m = satu(c, "SELECT MAX(" + kolom + ") AS akhir FROM " + tabel + " WHERE " + kolom + " LIKE ?", depan + "%");
        String akhir = m == null ? null : (String) m.get("akhir");
        int n = akhir == null ? 0 : Integer.parseInt(akhir.substring(akhir.length() - 4));
        return depan + String.format("%04d", n + 1);
    }

    private static void wajib(Pengguna p, String... peran) throws KasirException {
        for (String r : peran) {
            if (r.equals(p.getPeran())) {
                return;
            }
        }
        throw new KasirException(AKSES_DITOLAK);
    }

    /** Kolom tinyint(1) dibaca JDBC sebagai Boolean, kolom lain sebagai angka. */
    public static boolean benar(Object o) {
        return o instanceof Boolean ? (Boolean) o : o instanceof Number && ((Number) o).intValue() != 0;
    }

    private static long angka(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }

    // ================= login (aturan 10) =================

    public Pengguna masuk(String username, String password) throws IOException, KasirException {
        if (username == null || username.trim().isEmpty() || password == null || password.isEmpty()) {
            throw new KasirException("Username dan password wajib diisi.");
        }
        Map<String, Object> m = baca(c -> satu(c, "SELECT p.id, p.nama, p.username, p.password_hash, p.peran, p.aktif, p.pemasok_id,"
                + " s.nama AS nama_pemasok FROM pengguna p LEFT JOIN pemasok s ON s.id = p.pemasok_id WHERE p.username = ?", username.trim()));
        if (m == null || !Sandi.cocok(password, (String) m.get("password_hash"))) {
            throw new KasirException("Username atau password salah.");
        }
        if (!benar(m.get("aktif"))) {
            throw new KasirException("Akun ini sudah dinonaktifkan. Hubungi pemilik toko.");
        }
        Object idPemasok = m.get("pemasok_id");
        return new Pengguna(angka(m.get("id")), (String) m.get("nama"), (String) m.get("username"), (String) m.get("peran"),
                idPemasok == null ? null : angka(idPemasok), (String) m.get("nama_pemasok"));
    }

    // ================= P1 barang & harga =================

    public List<Map<String, Object>> daftarBarang(String cari, boolean termasukNonaktif) throws IOException {
        String k = "%" + (cari == null ? "" : cari.trim()) + "%";
        return baca(c -> baris(c, "SELECT kode, nama, kategori, satuan, harga_beli, harga_jual, stok, stok_minimum, aktif,"
                + " harga_di_bawah_beli_disetujui FROM barang WHERE (kode LIKE ? OR nama LIKE ?)"
                + (termasukNonaktif ? "" : " AND aktif = 1") + " ORDER BY kode", k, k));
    }

    public List<Map<String, Object>> stokMenipis() throws IOException {
        return baca(c -> baris(c, "SELECT kode, nama, satuan, stok, stok_minimum, (stok_minimum * 2 - stok) AS saran_pesan"
                + " FROM barang WHERE aktif = 1 AND stok <= stok_minimum ORDER BY (stok - stok_minimum), nama"));
    }

    /**
     * Tambah barang. Admin gudang tidak boleh mengatur harga jual & stok minimum
     * (harga jual = harga beli, stok minimum 0 sampai diatur pemilik).
     */
    public void tambahBarang(Pengguna p, String kode, String nama, String kategori, String satuan, long hargaBeli,
            Long hargaJual, Integer stokMinimum, boolean izinDiBawahBeli, int stokAwal) throws IOException, KasirException {
        wajib(p, Pengguna.ADMIN_GUDANG, Pengguna.PEMILIK);
        String kodeBersih = kode == null ? "" : kode.trim();
        if (kodeBersih.isEmpty() || nama == null || nama.trim().isEmpty() || kategori.trim().isEmpty() || satuan.trim().isEmpty()) {
            throw new KasirException("Kode barcode, nama, kategori, dan satuan wajib diisi.");
        }
        if (!kodeBersih.matches("[A-Za-z0-9_-]{1,20}")) {
            throw new KasirException("Kode barcode hanya boleh huruf/angka/-/_ (maksimal 20).");
        }
        if (hargaBeli < 1 || stokAwal < 0) {
            throw new KasirException("Harga beli minimal Rp1 dan stok awal tidak boleh minus.");
        }
        long jual = p.isPemilik() && hargaJual != null ? hargaJual : hargaBeli;
        int stokMin = p.isPemilik() && stokMinimum != null ? stokMinimum : 0;
        boolean izin = p.isPemilik() && izinDiBawahBeli;
        cekHarga(p, hargaBeli, jual, izin);
        transaksi(c -> {
            if (satu(c, "SELECT kode FROM barang WHERE kode = ?", kodeBersih) != null) {
                throw new KasirException("Kode barcode sudah digunakan");
            }
            ubah(c, "INSERT INTO barang (kode, nama, kategori, satuan, harga_beli, harga_jual, stok, stok_minimum, aktif,"
                    + " harga_di_bawah_beli_disetujui, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,1,?,NOW(),NOW())",
                    kodeBersih, nama.trim(), kategori.trim(), satuan.trim(), hargaBeli, jual, stokAwal, stokMin, izin);
            catatJejak(c, p, "barang", "tambah", null, peta("kode", kodeBersih, "nama", nama.trim(), "harga_beli", hargaBeli,
                    "harga_jual", jual, "stok", stokAwal, "stok_minimum", stokMin), null);
            return null;
        });
    }

    private static void cekHarga(Pengguna p, long hargaBeli, long hargaJual, boolean izin) throws KasirException {
        if (hargaJual < hargaBeli && !izin) {
            throw new KasirException(p.isPemilik()
                    ? "Harga jual (" + Model.Format.rupiah(hargaJual) + ") lebih rendah dari harga beli (" + Model.Format.rupiah(hargaBeli)
                    + ").\nCentang \"Izinkan harga jual di bawah harga beli\" bila memang disengaja."
                    : "Harga beli melebihi harga jual saat ini. Minta pemilik menyesuaikan harga jual terlebih dahulu.");
        }
    }

    /**
     * Ubah barang. Harga baru hanya berlaku untuk transaksi berikutnya: transaksi lama menyimpan
     * harga_satuan sendiri di detail_transaksi sehingga riwayat tidak berubah.
     */
    public void ubahBarang(Pengguna p, String kode, String nama, String kategori, String satuan, long hargaBeli,
            Long hargaJual, Integer stokMinimum, boolean izinDiBawahBeli, String alasan) throws IOException, KasirException {
        wajib(p, Pengguna.ADMIN_GUDANG, Pengguna.PEMILIK);
        if (nama == null || nama.trim().isEmpty() || hargaBeli < 1) {
            throw new KasirException("Nama wajib diisi dan harga beli minimal Rp1.");
        }
        transaksi(c -> {
            Map<String, Object> lama = satu(c, "SELECT * FROM barang WHERE kode = ? FOR UPDATE", kode);
            if (lama == null) {
                throw new KasirException("Barang " + kode + " tidak ditemukan.");
            }
            long jual = p.isPemilik() && hargaJual != null ? hargaJual : angka(lama.get("harga_jual"));
            long stokMin = p.isPemilik() && stokMinimum != null ? stokMinimum : angka(lama.get("stok_minimum"));
            boolean izin = p.isPemilik() ? izinDiBawahBeli : benar(lama.get("harga_di_bawah_beli_disetujui"));
            cekHarga(p, hargaBeli, jual, izin);
            ubah(c, "SET @pengguna_id = ?, @alasan_ubah = ?", p.getId(), alasan);
            ubah(c, "UPDATE barang SET nama = ?, kategori = ?, satuan = ?, harga_beli = ?, harga_jual = ?, stok_minimum = ?,"
                    + " harga_di_bawah_beli_disetujui = ?, updated_at = NOW() WHERE kode = ?",
                    nama.trim(), kategori.trim(), satuan.trim(), hargaBeli, jual, stokMin, izin, kode);
            // Perubahan harga sudah dicatat trigger tg_barang_au; di sini hanya data lain, agar tidak tercatat dua kali.
            boolean dataLainBerubah = !nama.trim().equals(lama.get("nama")) || !kategori.trim().equals(lama.get("kategori"))
                    || !satuan.trim().equals(lama.get("satuan")) || stokMin != angka(lama.get("stok_minimum"));
            if (dataLainBerubah) {
                catatJejak(c, p, "barang", "ubah",
                        peta("kode", kode, "nama", lama.get("nama"), "kategori", lama.get("kategori"), "satuan", lama.get("satuan"),
                                "stok_minimum", lama.get("stok_minimum")),
                        peta("kode", kode, "nama", nama.trim(), "kategori", kategori.trim(), "satuan", satuan.trim(),
                                "stok_minimum", stokMin), alasan);
            }
            return null;
        });
    }

    /** Barang diskontinu dinonaktifkan (soft delete): hilang dari kasir, riwayat penjualan tetap utuh. */
    public void ubahStatusBarang(Pengguna p, String kode, boolean aktif, String alasan) throws IOException, KasirException {
        wajib(p, Pengguna.ADMIN_GUDANG, Pengguna.PEMILIK);
        if (alasan == null || alasan.trim().isEmpty()) {
            throw new KasirException("Tulis alasan perubahan status barang.");
        }
        transaksi(c -> {
            ubah(c, "UPDATE barang SET aktif = ?, updated_at = NOW() WHERE kode = ?", aktif, kode);
            catatJejak(c, p, "barang", aktif ? "aktifkan" : "nonaktifkan", peta("kode", kode, "aktif", !aktif),
                    peta("kode", kode, "aktif", aktif), alasan.trim());
            return null;
        });
    }

    // ================= P2 pengadaan =================

    public List<Map<String, Object>> daftarPemasok() throws IOException {
        return baca(c -> baris(c, "SELECT id, nama, kontak FROM pemasok ORDER BY nama"));
    }

    /** Membuat PO dengan nomor otomatis, status "menunggu_penerimaan". */
    public String buatPesanan(Pengguna p, long pemasokId, String catatan, Map<String, Integer> item) throws IOException, KasirException {
        wajib(p, Pengguna.ADMIN_GUDANG, Pengguna.PEMILIK);
        item.values().removeIf(j -> j == null || j <= 0);
        if (item.isEmpty()) {
            throw new KasirException("Isi jumlah pesanan minimal untuk satu barang.");
        }
        return transaksi(c -> {
            String noPo = nomorBerikutnya(c, "PO", "pesanan_pembelian", "no_po");
            long id = sisip(c, "INSERT INTO pesanan_pembelian (no_po, pemasok_id, tanggal, status, catatan, dibuat_oleh, created_at, updated_at)"
                    + " VALUES (?,?,?,'menunggu_penerimaan',?,?,NOW(),NOW())", noPo, pemasokId, LocalDate.now(),
                    catatan == null || catatan.trim().isEmpty() ? null : catatan.trim(), p.getId());
            List<Object> daftar = new ArrayList<>();
            for (Map.Entry<String, Integer> e : item.entrySet()) {
                ubah(c, "INSERT INTO detail_pesanan_pembelian (pesanan_pembelian_id, kode_barang, jumlah, created_at, updated_at)"
                        + " VALUES (?,?,?,NOW(),NOW())", id, e.getKey(), e.getValue());
                daftar.add(peta("kode_barang", e.getKey(), "jumlah", e.getValue()));
            }
            catatJejak(c, p, "pesanan_pembelian", "tambah", null, peta("no_po", noPo, "item", daftar), null);
            return noPo;
        });
    }

    /** pemasokId null = semua pemasok (admin/pemilik); diisi = hanya milik pemasok itu. */
    public List<Map<String, Object>> daftarPesanan(Long pemasokId) throws IOException {
        return baca(c -> baris(c, "SELECT po.id, po.no_po, po.tanggal, s.nama AS pemasok, po.status,"
                + " (SELECT COALESCE(SUM(d.jumlah),0) FROM detail_pesanan_pembelian d WHERE d.pesanan_pembelian_id = po.id) AS total_item,"
                + " po.catatan, po.pemasok_id FROM pesanan_pembelian po JOIN pemasok s ON s.id = po.pemasok_id"
                + (pemasokId == null ? " WHERE 1 = ?" : " WHERE po.pemasok_id = ?") + " ORDER BY po.tanggal DESC, po.id DESC",
                pemasokId == null ? 1L : pemasokId));
    }

    public List<Map<String, Object>> detailPesanan(long idPesanan) throws IOException {
        return baca(c -> baris(c, "SELECT d.kode_barang, b.nama, d.jumlah FROM detail_pesanan_pembelian d"
                + " JOIN barang b ON b.kode = d.kode_barang WHERE d.pesanan_pembelian_id = ? ORDER BY d.id", idPesanan));
    }

    public void batalkanPesanan(Pengguna p, long idPesanan, String alasan) throws IOException, KasirException {
        wajib(p, Pengguna.ADMIN_GUDANG, Pengguna.PEMILIK);
        if (alasan == null || alasan.trim().isEmpty()) {
            throw new KasirException("Tulis alasan pembatalan PO.");
        }
        transaksi(c -> {
            Map<String, Object> po = satu(c, "SELECT no_po, status FROM pesanan_pembelian WHERE id = ? FOR UPDATE", idPesanan);
            if (po == null || !"menunggu_penerimaan".equals(po.get("status"))) {
                throw new KasirException("PO ini tidak dapat dibatalkan.");
            }
            ubah(c, "UPDATE pesanan_pembelian SET status = 'dibatalkan', updated_at = NOW() WHERE id = ?", idPesanan);
            catatJejak(c, p, "pesanan_pembelian", "batalkan", peta("no_po", po.get("no_po"), "status", "menunggu_penerimaan"),
                    peta("no_po", po.get("no_po"), "status", "dibatalkan"), alasan.trim());
            return null;
        });
    }

    /** Satu baris barang yang diterima: jumlah sesuai faktur, kondisi baik, dan rusak. */
    public static class ItemTerima {
        public final String kodeBarang;
        public final int jumlahFaktur;
        public final int jumlahBaik;
        public final int jumlahRusak;
        public final String catatan;

        public ItemTerima(String kodeBarang, int jumlahFaktur, int jumlahBaik, int jumlahRusak, String catatan) {
            this.kodeBarang = kodeBarang;
            this.jumlahFaktur = jumlahFaktur;
            this.jumlahBaik = jumlahBaik;
            this.jumlahRusak = jumlahRusak;
            this.catatan = catatan == null ? "" : catatan.trim();
        }

        boolean adaSelisih() {
            return jumlahRusak > 0 || jumlahBaik < jumlahFaktur;
        }
    }

    /**
     * Catat barang masuk. Kalau semua cocok dengan faktur, stok langsung ditambah.
     * Kalau ada yang rusak/kurang, status "menunggu" verifikasi pemilik dan stok belum bertambah.
     */
    public String catatPenerimaan(Pengguna p, String noFaktur, long pemasokId, Long idPesanan, boolean utang,
            LocalDate jatuhTempo, List<ItemTerima> item) throws IOException, KasirException {
        wajib(p, Pengguna.ADMIN_GUDANG, Pengguna.PEMILIK);
        if (noFaktur == null || noFaktur.trim().isEmpty()) {
            throw new KasirException("Nomor faktur wajib diisi.");
        }
        if (item.isEmpty()) {
            throw new KasirException("Daftar barang masih kosong.");
        }
        boolean adaSelisih = false;
        for (int i = 0; i < item.size(); i++) {
            ItemTerima it = item.get(i);
            if (it.jumlahFaktur < 1 || it.jumlahBaik < 0 || it.jumlahRusak < 0) {
                throw new KasirException("Baris " + (i + 1) + ": jumlah faktur minimal 1, jumlah baik/rusak tidak boleh minus.");
            }
            if (it.jumlahBaik + it.jumlahRusak > it.jumlahFaktur) {
                throw new KasirException("Baris " + (i + 1) + ": barang bagus + rusak (" + it.jumlahBaik + " + " + it.jumlahRusak
                        + ") lebih banyak dari faktur (" + it.jumlahFaktur + ").");
            }
            if (it.adaSelisih() && it.catatan.isEmpty()) {
                throw new KasirException("Baris " + (i + 1) + ": tulis catatan kondisinya, karena ada barang rusak atau kurang.");
            }
            adaSelisih |= it.adaSelisih();
        }
        LocalDate tempo = utang ? (jatuhTempo == null ? LocalDate.now().plusDays(30) : jatuhTempo) : null;
        if (tempo != null && tempo.isBefore(LocalDate.now())) {
            throw new KasirException("Jatuh tempo tidak boleh sebelum tanggal penerimaan.");
        }
        final boolean selisih = adaSelisih;
        return transaksi(c -> {
            if (satu(c, "SELECT id FROM penerimaan WHERE no_faktur = ?", noFaktur.trim()) != null) {
                throw new KasirException("Nomor faktur ini sudah pernah dicatat.");
            }
            if (idPesanan != null) {
                Map<String, Object> po = satu(c, "SELECT pemasok_id, status FROM pesanan_pembelian WHERE id = ?", idPesanan);
                if (po == null || angka(po.get("pemasok_id")) != pemasokId || !"menunggu_penerimaan".equals(po.get("status"))) {
                    throw new KasirException("Pesanan ini tidak ditemukan, sudah diterima, atau bukan dari pemasok yang dipilih.");
                }
            }
            long id = sisip(c, "INSERT INTO penerimaan (no_faktur, pesanan_pembelian_id, pemasok_id, tanggal, status_verifikasi,"
                    + " status_bayar, jatuh_tempo, dibuat_oleh, created_at, updated_at) VALUES (?,?,?,?,'menunggu',?,?,?,NOW(),NOW())",
                    noFaktur.trim(), idPesanan, pemasokId, LocalDate.now(), utang ? "utang" : "tunai", tempo, p.getId());
            List<Object> daftar = new ArrayList<>();
            for (ItemTerima it : item) {
                Map<String, Object> b = satu(c, "SELECT harga_beli, aktif FROM barang WHERE kode = ?", it.kodeBarang);
                if (b == null) {
                    throw new KasirException("Barang " + it.kodeBarang + " tidak ada.");
                }
                ubah(c, "INSERT INTO detail_penerimaan (penerimaan_id, kode_barang, jumlah_faktur, jumlah_baik, jumlah_rusak, catatan,"
                        + " harga_beli, created_at, updated_at) VALUES (?,?,?,?,?,?,?,NOW(),NOW())", id, it.kodeBarang, it.jumlahFaktur,
                        it.jumlahBaik, it.jumlahRusak, it.catatan.isEmpty() ? null : it.catatan, b.get("harga_beli"));
                daftar.add(peta("kode_barang", it.kodeBarang, "jumlah_faktur", it.jumlahFaktur, "jumlah_baik", it.jumlahBaik,
                        "jumlah_rusak", it.jumlahRusak));
            }
            catatJejak(c, p, "penerimaan", "tambah", null, peta("id", id, "no_faktur", noFaktur.trim(), "item", daftar),
                    "Menunggu verifikasi pemilik");
            if (!selisih) {
                setujuiDalam(c, id, null, "Otomatis: jumlah sesuai faktur, tidak ada barang rusak.", null);
                return "Faktur " + noFaktur.trim() + " cocok semua, jadi stok langsung ditambah.";
            }
            return "Faktur " + noFaktur.trim() + " sudah dicatat.\nKarena ada yang rusak atau kurang, statusnya 'Menunggu Verifikasi Pemilik'"
                    + "\ndan stok jual belum bertambah sampai pemilik memutuskan.";
        });
    }

    public List<Map<String, Object>> daftarPenerimaan(Long pemasokId) throws IOException {
        return baca(c -> baris(c, "SELECT pn.id, pn.no_faktur, pn.tanggal, s.nama AS pemasok, po.no_po,"
                + " (SELECT COALESCE(SUM(jumlah_faktur),0) FROM detail_penerimaan WHERE penerimaan_id = pn.id) AS faktur,"
                + " (SELECT COALESCE(SUM(jumlah_baik),0) FROM detail_penerimaan WHERE penerimaan_id = pn.id) AS baik,"
                + " (SELECT COALESCE(SUM(jumlah_rusak),0) FROM detail_penerimaan WHERE penerimaan_id = pn.id) AS rusak,"
                + " pn.status_verifikasi, pn.status_bayar, pn.jatuh_tempo, pn.dibayar_pada, pn.catatan_verifikasi, pn.pemasok_id"
                + " FROM penerimaan pn JOIN pemasok s ON s.id = pn.pemasok_id LEFT JOIN pesanan_pembelian po ON po.id = pn.pesanan_pembelian_id"
                + (pemasokId == null ? " WHERE 1 = ?" : " WHERE pn.pemasok_id = ?") + " ORDER BY pn.tanggal DESC, pn.id DESC",
                pemasokId == null ? 1L : pemasokId));
    }

    public List<Map<String, Object>> detailPenerimaan(long idPenerimaan) throws IOException {
        return baca(c -> baris(c, "SELECT d.kode_barang, b.nama, d.jumlah_faktur, d.jumlah_baik, d.jumlah_rusak, d.catatan"
                + " FROM detail_penerimaan d JOIN barang b ON b.kode = d.kode_barang WHERE d.penerimaan_id = ? ORDER BY d.id", idPenerimaan));
    }

    public static final String[][] KEPUTUSAN_SELISIH = {
        {"retur", "Retur ke pemasok"}, {"klaim", "Klaim ke pemasok"}, {"terima_sebagian", "Terima sebagian"}};

    /** Pemilik menyetujui barang masuk bermasalah: stok + jumlah baik, yang rusak masuk daftar retur pemasok. */
    public void setujuiPenerimaan(Pengguna p, long idPenerimaan, String keputusan, String catatan) throws IOException, KasirException {
        wajib(p, Pengguna.PEMILIK);
        transaksi(c -> {
            setujuiDalam(c, idPenerimaan, p, catatan, keputusan);
            return null;
        });
    }

    private void setujuiDalam(Connection c, long id, Pengguna pemilik, String catatan, String keputusan) throws SQLException, KasirException {
        Map<String, Object> pn = satu(c, "SELECT pn.no_faktur, pn.status_verifikasi, pn.pesanan_pembelian_id, s.nama AS pemasok"
                + " FROM penerimaan pn JOIN pemasok s ON s.id = pn.pemasok_id WHERE pn.id = ? FOR UPDATE", id);
        if (pn == null || !"menunggu".equals(pn.get("status_verifikasi"))) {
            throw new KasirException("Barang masuk ini sudah diputuskan sebelumnya.");
        }
        String label = "Klaim ke pemasok";
        for (String[] k : KEPUTUSAN_SELISIH) {
            if (k[0].equals(keputusan)) {
                label = k[1];
            }
        }
        String catatanAkhir = keputusan == null ? catatan
                : (label + ". " + (catatan == null ? "" : catatan.trim())).replaceAll("[ .]+$", "") + ".";
        for (Map<String, Object> d : baris(c, "SELECT d.kode_barang, d.jumlah_baik, d.jumlah_rusak, d.catatan,"
                + " COALESCE(d.harga_beli, b.harga_beli) AS harga_beli, b.stok FROM detail_penerimaan d"
                + " JOIN barang b ON b.kode = d.kode_barang WHERE d.penerimaan_id = ?", id)) {
            long baik = angka(d.get("jumlah_baik"));
            long rusak = angka(d.get("jumlah_rusak"));
            if (baik > 0) {
                ubah(c, "UPDATE barang SET stok = stok + ?, updated_at = NOW() WHERE kode = ?", baik, d.get("kode_barang"));
                catatJejak(c, pemilik, "barang", "tambah_stok_penerimaan", peta("kode", d.get("kode_barang"), "stok", d.get("stok")),
                        peta("kode", d.get("kode_barang"), "stok", angka(d.get("stok")) + baik),
                        "Penerimaan faktur " + pn.get("no_faktur") + " disetujui: +" + baik + " baik");
            }
            if (rusak > 0) {
                ubah(c, "INSERT INTO kerugian (tanggal, kode_barang, jumlah, nilai, sumber, referensi_id, keterangan, created_at, updated_at)"
                        + " VALUES (?,?,?,?,'penerimaan',?,?,NOW(),NOW())", LocalDate.now(), d.get("kode_barang"), rusak,
                        rusak * angka(d.get("harga_beli")), id, label + " (" + pn.get("pemasok") + "): rusak saat penerimaan faktur "
                        + pn.get("no_faktur") + (d.get("catatan") == null ? "" : ": " + d.get("catatan")));
            }
        }
        ubahStatusPenerimaan(c, id, "disetujui", pemilik, catatanAkhir);
        if (pn.get("pesanan_pembelian_id") != null) {
            ubah(c, "UPDATE pesanan_pembelian SET status = 'diterima', updated_at = NOW() WHERE id = ?", pn.get("pesanan_pembelian_id"));
        }
    }

    public void tolakPenerimaan(Pengguna p, long idPenerimaan, String alasan) throws IOException, KasirException {
        wajib(p, Pengguna.PEMILIK);
        if (alasan == null || alasan.trim().isEmpty()) {
            throw new KasirException("Tulis alasan penolakan.");
        }
        transaksi(c -> {
            Map<String, Object> pn = satu(c, "SELECT status_verifikasi FROM penerimaan WHERE id = ? FOR UPDATE", idPenerimaan);
            if (pn == null || !"menunggu".equals(pn.get("status_verifikasi"))) {
                throw new KasirException("Barang masuk ini sudah diputuskan sebelumnya.");
            }
            ubahStatusPenerimaan(c, idPenerimaan, "ditolak", p, alasan.trim());
            return null;
        });
    }

    private void ubahStatusPenerimaan(Connection c, long id, String status, Pengguna pemilik, String catatan) throws SQLException {
        ubah(c, "UPDATE penerimaan SET status_verifikasi = ?, diverifikasi_oleh = ?, diverifikasi_pada = NOW(), catatan_verifikasi = ?,"
                + " updated_at = NOW() WHERE id = ?", status, pemilik == null ? null : pemilik.getId(), catatan, id);
        catatJejak(c, pemilik, "penerimaan", "verifikasi", peta("id", id, "status_verifikasi", "menunggu"),
                peta("id", id, "status_verifikasi", status), catatan);
    }

    public List<Map<String, Object>> daftarUtang(Long pemasokId) throws IOException {
        return baca(c -> baris(c, "SELECT pn.id, s.nama AS pemasok, pn.no_faktur, pn.tanggal, pn.jatuh_tempo,"
                + " (SELECT COALESCE(SUM((d.jumlah_baik) * COALESCE(d.harga_beli, b.harga_beli)),0) FROM detail_penerimaan d"
                + "   JOIN barang b ON b.kode = d.kode_barang WHERE d.penerimaan_id = pn.id) AS nilai,"
                + " pn.status_verifikasi, pn.dibayar_pada FROM penerimaan pn JOIN pemasok s ON s.id = pn.pemasok_id"
                + " WHERE pn.status_bayar = 'utang' AND pn.status_verifikasi <> 'ditolak'"
                + (pemasokId == null ? " AND 1 = ?" : " AND pn.pemasok_id = ?")
                + " ORDER BY (pn.dibayar_pada IS NOT NULL), pn.jatuh_tempo", pemasokId == null ? 1L : pemasokId));
    }

    public void lunasiUtang(Pengguna p, long idPenerimaan) throws IOException, KasirException {
        wajib(p, Pengguna.ADMIN_GUDANG, Pengguna.PEMILIK);
        transaksi(c -> {
            Map<String, Object> pn = satu(c, "SELECT no_faktur, status_bayar, dibayar_pada FROM penerimaan WHERE id = ? FOR UPDATE", idPenerimaan);
            if (pn == null || !"utang".equals(pn.get("status_bayar")) || pn.get("dibayar_pada") != null) {
                throw new KasirException("Utang ini sudah lunas.");
            }
            LocalDateTime sekarang = LocalDateTime.now().withNano(0);
            ubah(c, "UPDATE penerimaan SET dibayar_pada = ?, updated_at = NOW() WHERE id = ?", sekarang, idPenerimaan);
            catatJejak(c, p, "penerimaan", "pelunasan_utang", peta("no_faktur", pn.get("no_faktur"), "dibayar_pada", null),
                    peta("no_faktur", pn.get("no_faktur"), "dibayar_pada", sekarang.toString().replace('T', ' ')), null);
            return null;
        });
    }

    public List<Map<String, Object>> daftarKerugian() throws IOException {
        return baca(c -> baris(c, "SELECT k.tanggal, k.kode_barang, b.nama, k.jumlah, k.nilai, k.sumber, k.keterangan"
                + " FROM kerugian k JOIN barang b ON b.kode = k.kode_barang ORDER BY k.tanggal DESC, k.id DESC"));
    }

    // ================= halaman pemasok (aturan 10) =================

    /** Pemasok membuka nomor PO/faktur. Data milik pemasok lain ditolak. */
    public List<Map<String, Object>> bukaDokumenPemasok(Pengguna p, String nomor) throws IOException, KasirException {
        if (!p.isPemasok() || p.getPemasokId() == null) {
            throw new KasirException(AKSES_DITOLAK);
        }
        String n = nomor == null ? "" : nomor.trim();
        Map<String, Object> po = baca(c -> satu(c, "SELECT id, pemasok_id FROM pesanan_pembelian WHERE no_po = ?", n));
        if (po != null) {
            if (angka(po.get("pemasok_id")) != p.getPemasokId()) {
                throw new KasirException(DOKUMEN_DITOLAK);
            }
            return detailPesanan(angka(po.get("id")));
        }
        Map<String, Object> pn = baca(c -> satu(c, "SELECT id, pemasok_id FROM penerimaan WHERE no_faktur = ?", n));
        if (pn != null) {
            if (angka(pn.get("pemasok_id")) != p.getPemasokId()) {
                throw new KasirException(DOKUMEN_DITOLAK);
            }
            return detailPenerimaan(angka(pn.get("id")));
        }
        throw new KasirException(DOKUMEN_DITOLAK);
    }

    // ================= P5 retur =================

    public Map<String, Object> cariTransaksi(String noTransaksi) throws IOException {
        return baca(c -> satu(c, "SELECT id, no_transaksi, waktu, subtotal, total, status FROM transaksi WHERE no_transaksi = ?",
                noTransaksi == null ? "" : noTransaksi.trim()));
    }

    public List<Map<String, Object>> barangTransaksi(long idTransaksi) throws IOException {
        return baca(c -> baris(c, "SELECT d.kode_barang, b.nama, d.jumlah, d.harga_satuan,"
                + " (SELECT COALESCE(SUM(r.jumlah),0) FROM retur r WHERE r.transaksi_id = d.transaksi_id AND r.kode_barang = d.kode_barang"
                + "   AND r.status <> 'ditolak') AS sudah_diretur FROM detail_transaksi d JOIN barang b ON b.kode = d.kode_barang"
                + " WHERE d.transaksi_id = ? ORDER BY d.id", idTransaksi));
    }

    /** Satu barang yang diretur pembeli. */
    public static class ItemRetur {
        public final String kodeBarang;
        public final int jumlah;
        public final String alasan;
        public final boolean layakJual;

        public ItemRetur(String kodeBarang, int jumlah, String alasan, boolean layakJual) {
            this.kodeBarang = kodeBarang;
            this.jumlah = jumlah;
            this.alasan = alasan;
            this.layakJual = layakJual;
        }
    }

    /**
     * Kasir mengajukan retur (aturan 7): wajib nomor struk dan maksimal 2 hari setelah beli.
     * Beberapa barang sekaligus boleh; tiap barang jadi satu nota retur yang menunggu pemilik.
     */
    public List<String> ajukanRetur(String namaKasir, String noTransaksi, String tindakan, List<ItemRetur> item)
            throws IOException, KasirException {
        if (noTransaksi == null || noTransaksi.trim().isEmpty()) {
            throw new KasirException("Retur butuh nomor transaksi yang ada di struk.");
        }
        if (item.isEmpty()) {
            throw new KasirException("Isi jumlah retur minimal untuk satu barang.");
        }
        return transaksi(c -> {
            Map<String, Object> t = satu(c, "SELECT id, waktu, subtotal, total, status FROM transaksi WHERE no_transaksi = ?", noTransaksi.trim());
            if (t == null || !"lunas".equals(t.get("status"))) {
                throw new KasirException("Nomor struk tidak ditemukan atau tidak sah.");
            }
            LocalDateTime waktu = (LocalDateTime) t.get("waktu");
            LocalDate batas = waktu.toLocalDate().plusDays(BATAS_HARI_RETUR);
            if (LocalDate.now().isAfter(batas)) {
                throw new KasirException("Retur tidak bisa diterima karena sudah lewat " + BATAS_HARI_RETUR + " hari dari tanggal beli ("
                        + waktu.toLocalDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ").");
            }
            Map<String, Object> kasir = satu(c, "SELECT id FROM pengguna WHERE aktif = 1 AND (LOWER(username) = LOWER(?) OR LOWER(nama) = LOWER(?))",
                    namaKasir, namaKasir);
            List<String> nomor = new ArrayList<>();
            long idT = angka(t.get("id"));
            for (ItemRetur it : item) {
                Map<String, Object> d = satu(c, "SELECT d.jumlah, d.harga_satuan, b.nama FROM detail_transaksi d JOIN barang b ON b.kode = d.kode_barang"
                        + " WHERE d.transaksi_id = ? AND d.kode_barang = ?", idT, it.kodeBarang);
                if (d == null) {
                    throw new KasirException("Barang " + it.kodeBarang + " tidak ada di struk tersebut.");
                }
                long sudah = angka(satu(c, "SELECT COALESCE(SUM(jumlah),0) AS n FROM retur WHERE transaksi_id = ? AND kode_barang = ?"
                        + " AND status <> 'ditolak'", idT, it.kodeBarang).get("n"));
                long sisa = angka(d.get("jumlah")) - sudah;
                if (it.jumlah < 1 || it.jumlah > sisa) {
                    throw new KasirException("Jumlah retur " + d.get("nama") + " lebih banyak dari yang dibeli (yang masih bisa diretur: " + sisa + ").");
                }
                long subtotal = angka(t.get("subtotal"));
                long nilai = "uang_kembali".equals(tindakan)
                        ? Math.round((double) angka(d.get("harga_satuan")) * it.jumlah * angka(t.get("total")) / Math.max(1, subtotal)) : 0;
                String no = nomorBerikutnya(c, "RTR", "retur", "no_retur");
                ubah(c, "INSERT INTO retur (no_retur, transaksi_id, kode_barang, jumlah, alasan, tindakan, layak_jual, nilai_pengembalian,"
                        + " status, diajukan_oleh, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,'menunggu',?,NOW(),NOW())",
                        no, idT, it.kodeBarang, it.jumlah, it.alasan, tindakan, it.layakJual, nilai, kasir == null ? null : kasir.get("id"));
                nomor.add(no);
            }
            return nomor;
        });
    }

    public List<Map<String, Object>> daftarRetur(String status) throws IOException {
        return baca(c -> baris(c, "SELECT r.id, r.no_retur, r.created_at, t.no_transaksi, t.waktu AS waktu_beli, b.nama AS barang, r.jumlah,"
                + " r.alasan, r.tindakan, r.layak_jual, r.nilai_pengembalian, r.status, r.disetujui_pada"
                + " FROM retur r JOIN transaksi t ON t.id = r.transaksi_id JOIN barang b ON b.kode = r.kode_barang"
                + (status == null ? " WHERE 1 = 1" : " WHERE r.status = '" + status.replaceAll("[^a-z]", "") + "'")
                + " ORDER BY r.id DESC"));
    }

    /**
     * Pemilik menyetujui retur. Barang layak jual kembali ke stok; barang rusak (mis. Teh Botol bocor)
     * TIDAK menambah stok dan dicatat sebagai biaya kerusakan (tabel kerugian).
     */
    public void setujuiRetur(Pengguna p, long idRetur, boolean layakJual, String catatan) throws IOException, KasirException {
        wajib(p, Pengguna.PEMILIK);
        transaksi(c -> {
            Map<String, Object> r = satu(c, "SELECT r.*, t.waktu AS waktu_beli FROM retur r JOIN transaksi t ON t.id = r.transaksi_id"
                    + " WHERE r.id = ? FOR UPDATE", idRetur);
            if (r == null || !"menunggu".equals(r.get("status"))) {
                throw new KasirException("Retur ini sudah diputuskan sebelumnya.");
            }
            LocalDateTime diajukan = r.get("created_at") == null ? LocalDateTime.now() : (LocalDateTime) r.get("created_at");
            if (diajukan.toLocalDate().isAfter(((LocalDateTime) r.get("waktu_beli")).toLocalDate().plusDays(BATAS_HARI_RETUR))) {
                throw new KasirException("Retur melewati batas " + BATAS_HARI_RETUR + " hari setelah pembelian.");
            }
            String kode = (String) r.get("kode_barang");
            long jumlah = angka(r.get("jumlah"));
            Map<String, Object> b = satu(c, "SELECT stok, harga_beli FROM barang WHERE kode = ? FOR UPDATE", kode);
            if (layakJual) {
                ubah(c, "UPDATE barang SET stok = stok + ?, updated_at = NOW() WHERE kode = ?", jumlah, kode);
                catatJejak(c, p, "barang", "tambah_stok_retur", peta("kode", kode, "stok", b.get("stok")),
                        peta("kode", kode, "stok", angka(b.get("stok")) + jumlah), "Retur " + r.get("no_retur") + " layak jual");
            } else {
                ubah(c, "INSERT INTO kerugian (tanggal, kode_barang, jumlah, nilai, sumber, referensi_id, keterangan, created_at, updated_at)"
                        + " VALUES (?,?,?,?,'retur',?,?,NOW(),NOW())", LocalDate.now(), kode, jumlah, jumlah * angka(b.get("harga_beli")),
                        idRetur, "Retur " + r.get("no_retur") + " tidak layak jual: " + r.get("alasan"));
            }
            long nilai = angka(r.get("nilai_pengembalian"));
            if ("uang_kembali".equals(r.get("tindakan")) && nilai > 0) {
                // Uang kembali dibayar dari laci yang sedang dipakai: shift kasir pengaju jika masih buka,
                // kalau tidak, shift kasir lain yang sedang buka. Tanpa shift buka persetujuan ditolak
                // agar pengembalian uang tidak hilang dari catatan kas.
                Map<String, Object> shift = satu(c, "SELECT id FROM shift WHERE waktu_tutup IS NULL"
                        + " ORDER BY (kasir_id <=> ?) DESC, waktu_buka DESC LIMIT 1", r.get("diajukan_oleh"));
                if (shift == null) {
                    throw new KasirException("Tidak ada shift kasir yang sedang buka. Uang kembali harus dicatat sebagai kas keluar,"
                            + " jadi buka shift dulu sebelum menyetujui retur ini.");
                }
                ubah(c, "INSERT INTO pengeluaran_kas (shift_id, nominal, keperluan, status, diputuskan_oleh, alasan_keputusan, created_at, updated_at)"
                        + " VALUES (?,?,?,'disetujui',?,'Retur disetujui pemilik',NOW(),NOW())", shift.get("id"), nilai,
                        "Uang kembali retur " + r.get("no_retur"), p.getId());
            }
            ubah(c, "UPDATE retur SET status = 'disetujui', layak_jual = ?, disetujui_oleh = ?, disetujui_pada = NOW(), updated_at = NOW() WHERE id = ?",
                    layakJual, p.getId(), idRetur);
            catatJejak(c, p, "retur", "setujui", peta("no_retur", r.get("no_retur"), "status", "menunggu"),
                    peta("no_retur", r.get("no_retur"), "status", "disetujui", "layak_jual", layakJual, "nilai_pengembalian", nilai), catatan);
            return null;
        });
    }

    public void tolakRetur(Pengguna p, long idRetur, String alasan) throws IOException, KasirException {
        wajib(p, Pengguna.PEMILIK);
        if (alasan == null || alasan.trim().isEmpty()) {
            throw new KasirException("Tulis alasan penolakan.");
        }
        transaksi(c -> {
            Map<String, Object> r = satu(c, "SELECT no_retur, status FROM retur WHERE id = ? FOR UPDATE", idRetur);
            if (r == null || !"menunggu".equals(r.get("status"))) {
                throw new KasirException("Retur ini sudah diputuskan sebelumnya.");
            }
            ubah(c, "UPDATE retur SET status = 'ditolak', disetujui_oleh = ?, disetujui_pada = NOW(), updated_at = NOW() WHERE id = ?", p.getId(), idRetur);
            catatJejak(c, p, "retur", "tolak", peta("no_retur", r.get("no_retur"), "status", "menunggu"),
                    peta("no_retur", r.get("no_retur"), "status", "ditolak"), alasan.trim());
            return null;
        });
    }

    // ================= P6 shift, kas keluar, laporan =================

    /**
     * Daftar shift beserta uang seharusnya dan selisih yang dihitung ulang dari data terkini:
     * seharusnya = modal + penjualan tunai - pengeluaran laci yang sudah disetujui pemilik,
     * sama dengan rekonsiliasi di aplikasi web. Nilai selisih yang tersimpan saat tutup shift
     * tidak ikut berubah ketika pemilik menyetujui pengeluaran belakangan.
     */
    public List<Map<String, Object>> daftarShift() throws IOException {
        List<Map<String, Object>> daftar = daftarShiftMentah();
        for (Map<String, Object> m : daftar) {
            long seharusnya = angka(m.get("modal_awal")) + angka(m.get("tunai")) - angka(m.get("pengeluaran_disetujui"));
            m.put("seharusnya", seharusnya);
            m.put("selisih", m.get("uang_fisik") == null ? null : angka(m.get("uang_fisik")) - seharusnya);
        }
        return daftar;
    }

    private List<Map<String, Object>> daftarShiftMentah() throws IOException {
        return baca(c -> baris(c, "SELECT s.id, u.nama AS kasir, s.waktu_buka, s.waktu_tutup, s.modal_awal,"
                + " (SELECT COALESCE(SUM(total),0) FROM transaksi t WHERE t.shift_id = s.id AND t.status = 'lunas' AND t.metode_bayar = 'tunai') AS tunai,"
                + " (SELECT COALESCE(SUM(total),0) FROM transaksi t WHERE t.shift_id = s.id AND t.status = 'lunas' AND t.metode_bayar = 'qris') AS qris,"
                + " (SELECT COALESCE(SUM(total),0) FROM transaksi t WHERE t.shift_id = s.id AND t.status = 'lunas' AND t.metode_bayar = 'transfer') AS transfer,"
                + " (SELECT COALESCE(SUM(nominal),0) FROM pengeluaran_kas k WHERE k.shift_id = s.id AND k.status = 'disetujui') AS pengeluaran_disetujui,"
                + " s.uang_fisik, s.terkunci,"
                + " (SELECT COUNT(*) FROM pengeluaran_kas k WHERE k.shift_id = s.id AND k.status = 'menunggu') AS kas_menunggu"
                + " FROM shift s JOIN pengguna u ON u.id = s.kasir_id ORDER BY s.waktu_buka DESC LIMIT 200"));
    }

    public List<Map<String, Object>> pengeluaranShift(long idShift) throws IOException {
        return baca(c -> baris(c, "SELECT id, nominal, keperluan, status, alasan_keputusan, created_at FROM pengeluaran_kas"
                + " WHERE shift_id = ? ORDER BY id", idShift));
    }

    public void putuskanPengeluaran(Pengguna p, long idPengeluaran, boolean setuju, String alasan) throws IOException, KasirException {
        wajib(p, Pengguna.PEMILIK);
        if (alasan == null || alasan.trim().isEmpty()) {
            throw new KasirException("Tulis alasan keputusan.");
        }
        transaksi(c -> {
            Map<String, Object> k = satu(c, "SELECT nominal, status FROM pengeluaran_kas WHERE id = ? FOR UPDATE", idPengeluaran);
            if (k == null || !"menunggu".equals(k.get("status"))) {
                throw new KasirException("Pengeluaran ini sudah diputuskan.");
            }
            String status = setuju ? "disetujui" : "ditolak";
            ubah(c, "UPDATE pengeluaran_kas SET status = ?, diputuskan_oleh = ?, alasan_keputusan = ?, updated_at = NOW() WHERE id = ?",
                    status, p.getId(), alasan.trim(), idPengeluaran);
            catatJejak(c, p, "pengeluaran_kas", setuju ? "setujui" : "tolak",
                    peta("id", idPengeluaran, "nominal", k.get("nominal"), "status", "menunggu"),
                    peta("id", idPengeluaran, "nominal", k.get("nominal"), "status", status), alasan.trim());
            return null;
        });
    }

    /** Ringkasan laporan penjualan untuk satu periode (pemilik saja). */
    public static class Laporan {
        public long penjualan;
        public long jumlahTransaksi;
        public long diskon;
        public long hpp;
        public long labaKotor;
        public long pengembalianRetur;
        public long kerugian;
        public Map<String, Long> perMetode = new LinkedHashMap<>();
        public List<Map<String, Object>> labaPerBarang = new ArrayList<>();
        public List<Map<String, Object>> terlaris = new ArrayList<>();
        public List<Map<String, Object>> perHari = new ArrayList<>();
        public List<Map<String, Object>> stokMenipis = new ArrayList<>();
    }

    public Laporan laporan(Pengguna p, LocalDate mulai, LocalDate selesai) throws IOException, KasirException {
        wajib(p, Pengguna.PEMILIK);
        LocalDateTime dari = mulai.atStartOfDay();
        LocalDateTime sampai = selesai.atTime(23, 59, 59);
        return baca(c -> {
            Laporan l = new Laporan();
            Map<String, Object> t = satu(c, "SELECT COALESCE(SUM(total),0) AS penjualan, COUNT(*) AS jumlah, COALESCE(SUM(diskon),0) AS diskon"
                    + " FROM transaksi WHERE status = 'lunas' AND waktu BETWEEN ? AND ?", dari, sampai);
            l.penjualan = angka(t.get("penjualan"));
            l.jumlahTransaksi = angka(t.get("jumlah"));
            l.diskon = angka(t.get("diskon"));
            l.hpp = angka(satu(c, "SELECT COALESCE(SUM(d.jumlah * d.harga_beli),0) AS hpp FROM detail_transaksi d JOIN transaksi t ON t.id = d.transaksi_id"
                    + " WHERE t.status = 'lunas' AND t.waktu BETWEEN ? AND ?", dari, sampai).get("hpp"));
            l.labaKotor = l.penjualan - l.hpp;
            l.pengembalianRetur = angka(satu(c, "SELECT COALESCE(SUM(nilai_pengembalian),0) AS n FROM retur WHERE status = 'disetujui'"
                    + " AND disetujui_pada BETWEEN ? AND ?", dari, sampai).get("n"));
            l.kerugian = angka(satu(c, "SELECT COALESCE(SUM(nilai),0) AS n FROM kerugian WHERE tanggal BETWEEN ? AND ?", mulai, selesai).get("n"));
            for (String m : new String[]{"tunai", "qris", "transfer"}) {
                l.perMetode.put(m, 0L);
            }
            for (Map<String, Object> m : baris(c, "SELECT metode_bayar, SUM(total) AS total FROM transaksi WHERE status = 'lunas'"
                    + " AND waktu BETWEEN ? AND ? GROUP BY metode_bayar", dari, sampai)) {
                l.perMetode.put((String) m.get("metode_bayar"), angka(m.get("total")));
            }
            l.labaPerBarang = baris(c, "SELECT b.kode, b.nama, SUM(d.jumlah) AS terjual, SUM(d.jumlah * d.harga_satuan) AS penjualan,"
                    + " SUM(d.jumlah * d.harga_beli) AS hpp, SUM(d.jumlah * (d.harga_satuan - d.harga_beli)) AS laba"
                    + " FROM detail_transaksi d JOIN transaksi t ON t.id = d.transaksi_id JOIN barang b ON b.kode = d.kode_barang"
                    + " WHERE t.status = 'lunas' AND t.waktu BETWEEN ? AND ? GROUP BY b.kode, b.nama ORDER BY laba DESC", dari, sampai);
            List<Map<String, Object>> urut = new ArrayList<>(l.labaPerBarang);
            urut.sort((a, b) -> Long.compare(angka(b.get("terjual")), angka(a.get("terjual"))));
            l.terlaris = urut.subList(0, Math.min(5, urut.size()));
            l.perHari = baris(c, "SELECT DATE(waktu) AS tanggal, COUNT(*) AS jumlah, SUM(total) AS total FROM transaksi WHERE status = 'lunas'"
                    + " AND waktu BETWEEN ? AND ? GROUP BY DATE(waktu) ORDER BY tanggal", dari, sampai);
            l.stokMenipis = baris(c, "SELECT kode, nama, stok, stok_minimum FROM barang WHERE aktif = 1 AND stok <= stok_minimum ORDER BY nama");
            return l;
        });
    }
}
