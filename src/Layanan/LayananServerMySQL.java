package Layanan;

import Model.Barang;
import Model.KasirException;
import Model.Shift;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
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
 * Server pusat = database sinar_mart di MySQL XAMPP.
 * Kunci idempoten disimpan di kolom transaksi.kunci_idempoten (UNIQUE),
 * jadi kiriman ulang dengan kunci yang sama tidak membuat transaksi baru.
 * Stok di database dikurangi oleh trigger tg_detail_transaksi_ai.
 *
 * @author Mikhael
 */
public class LayananServerMySQL extends LayananServer {
    private static final DateTimeFormatter FMT_TGL = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter FMT_JAM = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final KoneksiDB koneksi;

    public LayananServerMySQL(KoneksiDB koneksi) {
        this.koneksi = koneksi;
    }

    private Connection buka() throws IOException {
        try {
            return koneksi.buka();
        } catch (SQLException e) {
            throw new IOException("Tidak bisa terhubung ke MySQL (cek XAMPP sudah Start): " + e.getMessage(), e);
        }
    }

    // ================= transaksi =================

    @Override
    protected String simpanJikaBaru(String kunci, Map<String, Object> data) throws IOException {
        long idShift = angka(data.get("idShiftServer"));
        if (idShift <= 0) {
            throw new IOException("Shift transaksi " + data.get("nomor") + " belum terdaftar di server.");
        }
        try (Connection c = buka()) {
            c.setAutoCommit(false);
            try {
                if (idTransaksi(c, kunci) != null) {
                    c.rollback();
                    return SUDAH_ADA;
                }
                long idBaru;
                String sql = "INSERT INTO transaksi (no_transaksi, kunci_idempoten, shift_id, waktu, subtotal, diskon, total,"
                        + " metode_bayar, nominal_bayar, kembalian, referensi_bayar, status) VALUES (?,?,?,?,?,?,?,?,?,?,?,'lunas')";
                try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, (String) data.get("nomor"));
                    ps.setString(2, kunci);
                    ps.setLong(3, idShift);
                    ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.parse((String) data.get("waktu"))));
                    ps.setLong(5, angka(data.get("subtotal")));
                    ps.setLong(6, angka(data.get("diskon")));
                    ps.setLong(7, angka(data.get("total")));
                    ps.setString(8, ((String) data.get("metode")).toLowerCase());
                    ps.setLong(9, angka(data.get("dibayar")));
                    ps.setLong(10, angka(data.get("kembali")));
                    ps.setString(11, (String) data.get("referensi"));
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        idBaru = rs.getLong(1);
                    }
                }
                // harga_beli diambil dari tabel barang supaya laba kotor bisa dihitung.
                // Dibaca terpisah karena trigger tg_detail_transaksi_ai meng-update tabel barang.
                String sqlDetail = "INSERT INTO detail_transaksi (transaksi_id, kode_barang, jumlah, harga_satuan, harga_beli)"
                        + " VALUES (?,?,?,?,?)";
                try (PreparedStatement cari = c.prepareStatement("SELECT harga_beli FROM barang WHERE kode = ?");
                        PreparedStatement ps = c.prepareStatement(sqlDetail)) {
                    for (Object o : (List<?>) data.get("item")) {
                        Map<?, ?> item = (Map<?, ?>) o;
                        String kode = (String) item.get("kode");
                        cari.setString(1, kode);
                        long hargaBeli;
                        try (ResultSet rs = cari.executeQuery()) {
                            if (!rs.next()) {
                                throw new SQLException("Barang " + kode + " (" + item.get("nama") + ") tidak ada di tabel barang.");
                            }
                            hargaBeli = rs.getBigDecimal(1).longValue();
                        }
                        ps.setLong(1, idBaru);
                        ps.setString(2, kode);
                        ps.setLong(3, angka(item.get("jumlah")));
                        ps.setLong(4, angka(item.get("harga")));
                        ps.setLong(5, hargaBeli);
                        ps.executeUpdate();
                    }
                }
                c.commit();
                return DITERIMA;
            } catch (SQLIntegrityConstraintViolationException e) {
                c.rollback();
                // dua kiriman bersamaan dengan kunci sama: yang kalah dianggap sudah ada
                if (idTransaksi(c, kunci) != null) {
                    return SUDAH_ADA;
                }
                throw new IOException("Server menolak " + data.get("nomor") + ": " + e.getMessage(), e);
            } catch (SQLException e) {
                c.rollback();
                throw new IOException("Server menolak " + data.get("nomor") + ": " + e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new IOException("Gagal kirim ke MySQL: " + e.getMessage(), e);
        }
    }

    private Long idTransaksi(Connection c, String kunci) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT id FROM transaksi WHERE kunci_idempoten = ?")) {
            ps.setString(1, kunci);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    @Override
    public int getJumlahTransaksi() {
        try (Connection c = buka(); Statement st = c.createStatement();
                ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM transaksi WHERE status = 'lunas'")) {
            rs.next();
            return rs.getInt(1);
        } catch (IOException | SQLException e) {
            return -1;
        }
    }

    @Override
    public boolean sudahAda(String kunci) {
        try (Connection c = buka()) {
            return idTransaksi(c, kunci) != null;
        } catch (IOException | SQLException e) {
            return false;
        }
    }

    @Override
    public List<Map<String, Object>> getSemuaTransaksi() {
        List<Map<String, Object>> hasil = new ArrayList<>();
        String sql = "SELECT no_transaksi, waktu, total, metode_bayar, kunci_idempoten, status FROM transaksi ORDER BY id";
        try (Connection c = buka(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("nomor", rs.getString("no_transaksi"));
                m.put("waktu", rs.getTimestamp("waktu").toLocalDateTime().format(FMT_JAM));
                m.put("total", rs.getBigDecimal("total").longValue());
                m.put("metode", rs.getString("metode_bayar"));
                m.put("kunci", rs.getString("kunci_idempoten"));
                m.put("status", rs.getString("status"));
                hasil.add(m);
            }
        } catch (IOException | SQLException e) {
            System.out.println("Data server tidak bisa dibaca: " + e.getMessage());
        }
        return hasil;
    }

    @Override
    public int nomorTerakhir(LocalDate tanggal) throws IOException {
        cekOnline();
        String awalan = "TRX-" + tanggal.format(FMT_TGL) + "-";
        String sql = "SELECT COALESCE(MAX(CAST(SUBSTRING(no_transaksi, ?) AS UNSIGNED)), 0) FROM transaksi WHERE no_transaksi LIKE ?";
        try (Connection c = buka(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, awalan.length() + 1);
            ps.setString(2, awalan + "%");
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    // ================= barang =================

    @Override
    public List<Barang> bacaBarang() throws IOException {
        cekOnline();
        List<Barang> hasil = new ArrayList<>();
        String sql = "SELECT kode, nama, kategori, satuan, harga_beli, harga_jual, stok, stok_minimum, aktif FROM barang ORDER BY kode";
        try (Connection c = buka(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Barang b = new Barang(rs.getString("kode"), rs.getString("nama"), rs.getString("kategori"),
                        rs.getString("satuan"), rs.getBigDecimal("harga_beli").longValue(),
                        rs.getBigDecimal("harga_jual").longValue(), rs.getInt("stok"), rs.getInt("stok_minimum"));
                b.setAktif(rs.getBoolean("aktif"));
                hasil.add(b);
            }
        } catch (SQLException e) {
            throw new IOException("Data barang tidak bisa dibaca dari MySQL: " + e.getMessage(), e);
        }
        return hasil;
    }

    // ================= shift =================

    private Map<String, Object> cariPengguna(Connection c, String kasir) throws SQLException {
        String sql = "SELECT id, nama FROM pengguna WHERE aktif = 1 AND peran IN ('kasir','pemilik')"
                + " AND (LOWER(username) = LOWER(?) OR LOWER(nama) = LOWER(?))";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, kasir.trim());
            ps.setString(2, kasir.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", rs.getLong("id"));
                m.put("nama", rs.getString("nama"));
                return m;
            }
        }
    }

    @Override
    public long daftarkanShift(Shift s) throws IOException, KasirException {
        cekOnline();
        try (Connection c = buka()) {
            Map<String, Object> pengguna = cariPengguna(c, s.getKasir());
            if (pengguna == null) {
                throw new KasirException("Kasir \"" + s.getKasir() + "\" tidak terdaftar di tabel pengguna (database sinar_mart)."
                        + "\nGunakan nama/username kasir yang terdaftar, misalnya: rina.");
            }
            String sql = "INSERT INTO shift (kasir_id, waktu_buka, modal_awal) VALUES (?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, (Long) pengguna.get("id"));
                ps.setTimestamp(2, Timestamp.valueOf(s.getWaktuBuka().withNano(0)));
                ps.setLong(3, s.getModalAwal());
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    return rs.getLong(1);
                }
            } catch (SQLIntegrityConstraintViolationException e) {
                // aturan 9 dijaga juga oleh UNIQUE uq_shift_satu_terbuka di database
                throw new KasirException("Kasir " + pengguna.get("nama") + " masih punya shift terbuka di database."
                        + " Tutup shift itu dulu sebelum membuka shift baru.");
            }
        } catch (SQLException e) {
            throw new IOException("Shift gagal didaftarkan ke MySQL: " + e.getMessage(), e);
        }
    }

    @Override
    public Shift cariShiftTerbuka(String kasir) throws IOException {
        cekOnline();
        try (Connection c = buka()) {
            Map<String, Object> pengguna = cariPengguna(c, kasir);
            if (pengguna == null) {
                return null;
            }
            Shift s;
            String sql = "SELECT id, waktu_buka, modal_awal FROM shift WHERE kasir_id = ? AND waktu_tutup IS NULL AND terkunci = 0";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, (Long) pengguna.get("id"));
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    long id = rs.getLong("id");
                    s = new Shift("DB-" + id, (String) pengguna.get("nama"), rs.getBigDecimal("modal_awal").longValue(),
                            rs.getTimestamp("waktu_buka").toLocalDateTime());
                    s.setIdServer(id);
                }
            }
            long tunai = 0, qris = 0, transfer = 0;
            int jumlah = 0;
            String sqlRekap = "SELECT metode_bayar, SUM(total), COUNT(*) FROM transaksi"
                    + " WHERE shift_id = ? AND status = 'lunas' GROUP BY metode_bayar";
            try (PreparedStatement ps = c.prepareStatement(sqlRekap)) {
                ps.setLong(1, s.getIdServer());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        long total = rs.getBigDecimal(2).longValue();
                        jumlah += rs.getInt(3);
                        switch (rs.getString(1)) {
                            case "tunai":
                                tunai = total;
                                break;
                            case "qris":
                                qris = total;
                                break;
                            default:
                                transfer = total;
                        }
                    }
                }
            }
            s.pulihkan(tunai, qris, transfer, jumlah, false, 0, null);
            return s;
        } catch (SQLException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    @Override
    public void tutupShift(Shift s) throws IOException {
        cekOnline();
        try (Connection c = buka()) {
            try (PreparedStatement ps = c.prepareStatement("SELECT terkunci FROM shift WHERE id = ?")) {
                ps.setLong(1, s.getIdServer());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IOException("Shift id " + s.getIdServer() + " tidak ada di database.");
                    }
                    if (rs.getBoolean(1)) {
                        return; // sudah ditutup sebelumnya, tidak perlu ditutup dua kali
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("CALL sp_tutup_shift(?,?,?)")) {
                ps.setLong(1, s.getIdServer());
                ps.setLong(2, s.getUangFisik());
                // CHECK ck_shift_waktu: waktu_tutup tidak boleh sebelum waktu_buka
                LocalDateTime tutup = s.getWaktuTutup().isBefore(s.getWaktuBuka()) ? s.getWaktuBuka() : s.getWaktuTutup();
                ps.setTimestamp(3, Timestamp.valueOf(tutup.withNano(0)));
                ps.execute();
            }
            // pengeluaran tambahan dari laci: menunggu persetujuan pemilik (tabel pengeluaran_kas)
            String sqlKeluar = "INSERT INTO pengeluaran_kas (shift_id, nominal, keperluan, status, created_at, updated_at)"
                    + " VALUES (?,?,?,'menunggu',NOW(),NOW())";
            try (PreparedStatement ps = c.prepareStatement(sqlKeluar)) {
                for (Model.PengeluaranKas k : s.getPengeluaran()) {
                    ps.setLong(1, s.getIdServer());
                    ps.setLong(2, k.getNominal());
                    ps.setString(3, k.getKeperluan() + (k.isPerluKlarifikasi() ? " [perlu klarifikasi: waktu, tujuan, persetujuan]" : ""));
                    ps.executeUpdate();
                }
            }
        } catch (SQLException e) {
            throw new IOException("Tutup shift gagal dikirim ke MySQL: " + e.getMessage(), e);
        }
    }

    @Override
    public String getKeterangan() {
        return "MySQL " + koneksi.getUrl().replaceAll("\\?.*", "");
    }

    private static long angka(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
