package Layanan;

import Model.Barang;
import Model.DetailTransaksi;
import Model.NonTunai;
import Model.Pembayaran;
import Model.Shift;
import Model.Transaksi;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 *
 * @author Mikhael
 */
public class PenyimpananLokal {
    private final File folder;
    private final File fileRiwayat;
    private final File fileBarang;
    private final File fileShift;
    private final List<Transaksi> riwayat = new ArrayList<>();

    public PenyimpananLokal(File folder) {
        this.folder = folder;
        folder.mkdirs();
        fileRiwayat = new File(folder, "riwayat_transaksi.json");
        fileBarang = new File(folder, "barang.json");
        fileShift = new File(folder, "shift.json");
        bacaRiwayat();
    }

    public File getFolder() {
        return folder;
    }

    public void tambahTransaksi(Transaksi t) throws IOException {
        riwayat.add(t);
        simpanRiwayat();
    }

    public List<Transaksi> getRiwayat() {
        return riwayat;
    }

    public List<Transaksi> getMenungguKirim() {
        List<Transaksi> hasil = new ArrayList<>();
        for (Transaksi t : riwayat) {
            if (Transaksi.MENUNGGU_KIRIM.equals(t.getStatusKirim())) {
                hasil.add(t);
            }
        }
        return hasil;
    }

    public void simpanRiwayat() throws IOException {
        List<Object> list = new ArrayList<>();
        for (Transaksi t : riwayat) {
            list.add(transaksiKeMap(t));
        }
        tulisFile(fileRiwayat, Json.tulis(list));
    }

    @SuppressWarnings("unchecked")
    private void bacaRiwayat() {
        if (!fileRiwayat.exists()) {
            return;
        }
        try {
            List<Object> list = (List<Object>) Json.baca(Files.readString(fileRiwayat.toPath(), StandardCharsets.UTF_8));
            for (Object o : list) {
                riwayat.add(mapKeTransaksi((Map<String, Object>) o));
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("Riwayat transaksi tidak bisa dibaca: " + e.getMessage());
        }
    }

    public static Map<String, Object> transaksiKeMap(Transaksi t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kunci", t.getKunci());
        m.put("nomor", t.getNomor());
        m.put("waktu", t.getWaktu().toString());
        m.put("kasir", t.getKasir());
        m.put("idShift", t.getIdShift());
        List<Object> item = new ArrayList<>();
        for (DetailTransaksi d : t.getDaftarItem()) {
            Map<String, Object> di = new LinkedHashMap<>();
            di.put("kode", d.getKodeBarang());
            di.put("nama", d.getNamaBarang());
            di.put("harga", d.getHarga());
            di.put("jumlah", d.getJumlah());
            item.add(di);
        }
        m.put("item", item);
        m.put("subtotal", t.getSubtotal());
        m.put("diskon", t.getDiskon());
        m.put("total", t.getTotal());
        m.put("metode", t.getPembayaran().getMetode());
        m.put("dibayar", t.getPembayaran().getNominal());
        m.put("kembali", t.getPembayaran().getKembalian());
        if (t.getPembayaran() instanceof NonTunai nt) {
            m.put("referensi", nt.getReferensi());
        }
        m.put("statusKirim", t.getStatusKirim());
        m.put("jumlahCetak", t.getJumlahCetak());
        return m;
    }

    @SuppressWarnings("unchecked")
    private Transaksi mapKeTransaksi(Map<String, Object> m) {
        Transaksi t = new Transaksi((String) m.get("kunci"), (String) m.get("kasir"), (String) m.get("idShift"));
        List<DetailTransaksi> item = new ArrayList<>();
        for (Object o : (List<Object>) m.get("item")) {
            Map<String, Object> di = (Map<String, Object>) o;
            item.add(new DetailTransaksi((String) di.get("kode"), (String) di.get("nama"),
                    angka(di.get("harga")), (int) angka(di.get("jumlah"))));
        }
        Pembayaran p = Pembayaran.buatDariData((String) m.get("metode"), angka(m.get("dibayar")), angka(m.get("total")),
                (String) m.get("referensi"));
        t.pulihkan((String) m.get("nomor"), LocalDateTime.parse((String) m.get("waktu")), p,
                (String) m.get("statusKirim"), (int) angka(m.get("jumlahCetak")), item);
        return t;
    }

    @SuppressWarnings("unchecked")
    public List<Barang> bacaBarang() {
        List<Barang> hasil = new ArrayList<>();
        if (!fileBarang.exists()) {
            return hasil;
        }
        try {
            List<Object> list = (List<Object>) Json.baca(Files.readString(fileBarang.toPath(), StandardCharsets.UTF_8));
            for (Object o : list) {
                Map<String, Object> m = (Map<String, Object>) o;
                Barang b = new Barang((String) m.get("kode"), (String) m.get("nama"), (String) m.get("kategori"),
                        (String) m.get("satuan"), angka(m.get("hargaBeli")), angka(m.get("hargaJual")),
                        (int) angka(m.get("stok")), (int) angka(m.get("stokMinimum")));
                b.setAktif(Boolean.TRUE.equals(m.get("aktif")));
                hasil.add(b);
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("Data barang tidak bisa dibaca: " + e.getMessage());
        }
        return hasil;
    }

    public void simpanBarang(List<Barang> daftar) throws IOException {
        List<Object> list = new ArrayList<>();
        for (Barang b : daftar) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("kode", b.getKode());
            m.put("nama", b.getNama());
            m.put("kategori", b.getKategori());
            m.put("satuan", b.getSatuan());
            m.put("hargaBeli", b.getHargaBeli());
            m.put("hargaJual", b.getHargaJual());
            m.put("stok", b.getStok());
            m.put("stokMinimum", b.getStokMinimum());
            m.put("aktif", b.isAktif());
            list.add(m);
        }
        tulisFile(fileBarang, Json.tulis(list));
    }

    @SuppressWarnings("unchecked")
    public List<Shift> bacaShift() {
        List<Shift> hasil = new ArrayList<>();
        if (!fileShift.exists()) {
            return hasil;
        }
        try {
            List<Object> list = (List<Object>) Json.baca(Files.readString(fileShift.toPath(), StandardCharsets.UTF_8));
            for (Object o : list) {
                Map<String, Object> m = (Map<String, Object>) o;
                Shift s = new Shift((String) m.get("id"), (String) m.get("kasir"), angka(m.get("modalAwal")),
                        LocalDateTime.parse((String) m.get("waktuBuka")));
                String tutup = (String) m.get("waktuTutup");
                s.pulihkan(angka(m.get("totalTunai")), angka(m.get("totalQris")), angka(m.get("totalTransfer")),
                        (int) angka(m.get("jumlahTransaksi")), Boolean.TRUE.equals(m.get("terkunci")),
                        angka(m.get("uangFisik")), tutup == null ? null : LocalDateTime.parse(tutup));
                s.setIdServer(angka(m.get("idServer")));
                s.setTutupTerkirim(Boolean.TRUE.equals(m.get("tutupTerkirim")));
                List<Model.PengeluaranKas> keluar = new ArrayList<>();
                Object daftarKeluar = m.get("pengeluaran");
                if (daftarKeluar instanceof List) {
                    for (Object k : (List<Object>) daftarKeluar) {
                        Map<String, Object> km = (Map<String, Object>) k;
                        try {
                            keluar.add(new Model.PengeluaranKas(angka(km.get("nominal")), (String) km.get("keperluan")));
                        } catch (Model.KasirException e) {
                            System.out.println("Pengeluaran shift dilewati: " + e.getMessage());
                        }
                    }
                }
                s.pulihkanPengeluaran(keluar);
                hasil.add(s);
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("Data shift tidak bisa dibaca: " + e.getMessage());
        }
        return hasil;
    }

    public void simpanShift(List<Shift> daftar) throws IOException {
        List<Object> list = new ArrayList<>();
        for (Shift s : daftar) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("kasir", s.getKasir());
            m.put("modalAwal", s.getModalAwal());
            m.put("waktuBuka", s.getWaktuBuka().toString());
            m.put("waktuTutup", s.getWaktuTutup() == null ? null : s.getWaktuTutup().toString());
            m.put("totalTunai", s.getTotalTunai());
            m.put("totalQris", s.getTotalQris());
            m.put("totalTransfer", s.getTotalTransfer());
            m.put("jumlahTransaksi", s.getJumlahTransaksi());
            m.put("uangSeharusnya", s.getUangSeharusnya());
            m.put("uangFisik", s.getUangFisik());
            m.put("selisih", s.isTerkunci() ? s.getSelisih() : 0);
            m.put("terkunci", s.isTerkunci());
            m.put("idServer", s.getIdServer());
            m.put("tutupTerkirim", s.isTutupTerkirim());
            List<Object> keluar = new ArrayList<>();
            for (Model.PengeluaranKas k : s.getPengeluaran()) {
                Map<String, Object> km = new LinkedHashMap<>();
                km.put("nominal", k.getNominal());
                km.put("keperluan", k.getKeperluan());
                keluar.add(km);
            }
            m.put("pengeluaran", keluar);
            list.add(m);
        }
        tulisFile(fileShift, Json.tulis(list));
    }

    private static long angka(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }

    // tulis ke file .tmp dulu supaya file lama tidak rusak kalau gagal di tengah
    static void tulisFile(File tujuan, String isi) throws IOException {
        File tmp = new File(tujuan.getPath() + ".tmp");
        Files.writeString(tmp.toPath(), isi, StandardCharsets.UTF_8);
        Files.move(tmp.toPath(), tujuan.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
}
