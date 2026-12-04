package Layanan;

import Model.Barang;
import Model.DaftarShift;
import Model.KasirException;
import Model.Pembayaran;
import Model.PenomoranTransaksi;
import Model.Shift;
import Model.Transaksi;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Mikhael
 */
public class SistemKasir {
    private final PenyimpananLokal lokal;
    private final LayananServer server;
    private final AntreanKirim antrean;
    private final PenomoranTransaksi penomoran;
    private final DaftarShift daftarShift;
    private final List<Barang> daftarBarang = new ArrayList<>();
    private String sumberBarang;

    /** Dipakai aplikasi: server = MySQL XAMPP sesuai db.properties. */
    public SistemKasir(File folderData) {
        this(folderData, new LayananServerMySQL(KoneksiDB.dariFile(new File("db.properties"))));
    }

    public SistemKasir(File folderData, LayananServer server) {
        this.server = server;
        lokal = new PenyimpananLokal(folderData);
        penomoran = new PenomoranTransaksi(new File(folderData, "nomor_transaksi.properties"));
        daftarShift = new DaftarShift(lokal.bacaShift());
        antrean = new AntreanKirim(lokal, server, daftarShift);
        muatBarang();
    }

    // barang diambil dari database; kalau MySQL tidak bisa dihubungi pakai salinan terakhir (barang.json)
    private void muatBarang() {
        try {
            List<Barang> dariServer = server.bacaBarang();
            if (!dariServer.isEmpty()) {
                daftarBarang.addAll(dariServer);
                sumberBarang = "Data barang dari " + server.getKeterangan();
                simpanBarangLokal();
                return;
            }
        } catch (IOException e) {
            System.out.println(e.getMessage());
        }
        List<Barang> dariFile = lokal.bacaBarang();
        if (!dariFile.isEmpty()) {
            daftarBarang.addAll(dariFile);
            sumberBarang = "Server tidak terhubung - data barang dari salinan lokal";
        } else {
            daftarBarang.addAll(barangAwal());
            sumberBarang = "Server tidak terhubung - data barang bawaan";
        }
    }

    // sama dengan isi tabel barang di database sinar_mart
    private List<Barang> barangAwal() {
        List<Barang> list = new ArrayList<>();
        list.add(new Barang("B001", "Beras 5 kg", "Sembako", "kantong", 62000, 68000, 40, 10));
        list.add(new Barang("B002", "Minyak 1 L", "Sembako", "botol", 16000, 18000, 60, 15));
        list.add(new Barang("B003", "Teh Botol", "Minuman", "botol", 3800, 5000, 48, 24));
        list.add(new Barang("B004", "Air Mineral 600 ml", "Minuman", "botol", 2000, 3000, 32, 24));
        list.add(new Barang("B005", "Gula 1 kg", "Sembako", "kantong", 14000, 16000, 8, 12));
        return list;
    }

    /**
     * Ambil stok & harga terbaru dari database. Hanya kalau antrean kosong,
     * supaya stok lokal dari transaksi yang belum terkirim tidak tertimpa.
     */
    public void sinkronBarang() {
        if (!server.isOnline() || antrean.getJumlahMenunggu() > 0) {
            return;
        }
        try {
            for (Barang baru : server.bacaBarang()) {
                Barang lama = cariSemuaKode(baru.getKode());
                if (lama == null) {
                    daftarBarang.add(baru);
                } else {
                    lama.perbaruiDariServer(baru.getNama(), baru.getHargaBeli(), baru.getHargaJual(),
                            baru.getStok(), baru.getStokMinimum(), baru.isAktif());
                }
            }
            sumberBarang = "Data barang dari " + server.getKeterangan();
            simpanBarangLokal();
        } catch (IOException e) {
            System.out.println("Sinkron barang gagal: " + e.getMessage());
        }
    }

    private void simpanBarangLokal() {
        try {
            lokal.simpanBarang(daftarBarang);
        } catch (IOException e) {
            System.out.println("Salinan barang gagal disimpan: " + e.getMessage());
        }
    }

    private Barang cariSemuaKode(String kode) {
        for (Barang b : daftarBarang) {
            if (b.getKode().equals(kode)) {
                return b;
            }
        }
        return null;
    }

    public List<Barang> cariBarang(String kata) {
        List<Barang> hasil = new ArrayList<>();
        String k = kata == null ? "" : kata.trim().toLowerCase();
        for (Barang b : daftarBarang) {
            if (!b.isAktif()) {
                continue;
            }
            if (k.isEmpty() || b.getNama().toLowerCase().contains(k) || b.getKode().equalsIgnoreCase(k)) {
                hasil.add(b);
            }
        }
        return hasil;
    }

    public Barang cariKode(String kode) {
        Barang b = cariSemuaKode(kode.trim().toUpperCase());
        if (b == null) {
            b = cariSemuaKode(kode.trim());
        }
        return b != null && b.isAktif() ? b : null;
    }

    public List<Barang> getBarangMenipis() {
        List<Barang> hasil = new ArrayList<>();
        for (Barang b : daftarBarang) {
            if (b.isAktif() && b.stokMenipis()) {
                hasil.add(b);
            }
        }
        return hasil;
    }

    public Shift bukaShift(String kasir, long modal) throws KasirException {
        Shift s = daftarShift.bukaShift(kasir, modal);
        if (server.isOnline()) {
            try {
                s.setIdServer(server.daftarkanShift(s));
            } catch (KasirException e) {
                // ditolak database (kasir tidak terdaftar / masih ada shift terbuka)
                daftarShift.batalkan(s);
                throw e;
            } catch (IOException e) {
                // MySQL mati: shift tetap dibuka lokal, didaftarkan saat antrean dikirim
                System.out.println(e.getMessage());
            }
        }
        simpanShift();
        return s;
    }

    public Shift cariShiftTerbuka(String kasir) {
        Shift s = daftarShift.cariShiftTerbuka(kasir);
        if (s != null || !server.isOnline()) {
            return s;
        }
        try {
            // shift terbuka yang ada di database tapi belum ada di komputer kasir ini
            Shift dariServer = server.cariShiftTerbuka(kasir);
            if (dariServer != null) {
                daftarShift.tambah(dariServer);
                simpanShift();
            }
            return dariServer;
        } catch (IOException | KasirException e) {
            return null;
        }
    }

    public void tutupShift(Shift shift, long uangFisik) throws KasirException {
        tutupShift(shift, uangFisik, new ArrayList<>());
    }

    public void tutupShift(Shift shift, long uangFisik, List<Model.PengeluaranKas> pengeluaran) throws KasirException {
        shift.tutup(uangFisik, pengeluaran);
        simpanShift();
        if (server.isOnline()) {
            antrean.kirimSemua();
        }
    }

    private void simpanShift() throws KasirException {
        try {
            lokal.simpanShift(daftarShift.getSemuaShift());
        } catch (IOException e) {
            throw new KasirException("Data shift gagal disimpan: " + e.getMessage());
        }
    }

    public Transaksi transaksiBaru(Shift shift) throws KasirException {
        if (shift == null || shift.isTerkunci()) {
            throw new KasirException("Buka shift dulu sebelum melayani transaksi.");
        }
        return new Transaksi(shift.getKasir(), shift.getId());
    }

    public void bayar(Transaksi t, Pembayaran p, Shift shift) throws KasirException {
        if (shift.isTerkunci()) {
            throw new KasirException("Shift sudah ditutup, tidak bisa menerima transaksi lagi.");
        }
        if (server.isOnline()) {
            try {
                LocalDate hariIni = LocalDate.now();
                penomoran.sesuaikan(hariIni, server.nomorTerakhir(hariIni));
            } catch (IOException e) {
                // offline: pakai nomor lokal
            }
        }
        t.bayar(p, penomoran);
        shift.catatTransaksi(t);
        try {
            antrean.masukkan(t);
            lokal.simpanBarang(daftarBarang);
        } catch (IOException e) {
            throw new KasirException("Transaksi lunas tapi gagal disimpan ke file lokal: " + e.getMessage());
        }
        simpanShift();
        if (server.isOnline()) {
            kirimAntrean();
        }
    }

    public int kirimAntrean() {
        int n = antrean.kirimSemua();
        sinkronBarang();
        return n;
    }

    public List<Transaksi> getRiwayat() {
        return lokal.getRiwayat();
    }

    public List<Transaksi> getRiwayatShift(Shift s) {
        List<Transaksi> hasil = new ArrayList<>();
        for (Transaksi t : lokal.getRiwayat()) {
            if (t.getIdShift().equals(s.getId())) {
                hasil.add(t);
            }
        }
        return hasil;
    }

    public void simpanRiwayat() throws IOException {
        lokal.simpanRiwayat();
    }

    public File getFolderStruk() {
        return new File(lokal.getFolder(), "struk");
    }

    public String getSumberBarang() {
        return sumberBarang;
    }

    public AntreanKirim getAntrean() {
        return antrean;
    }

    public LayananServer getServer() {
        return server;
    }
}
