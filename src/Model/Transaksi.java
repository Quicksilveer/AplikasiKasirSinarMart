package Model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 *
 * @author Mikhael
 */
public class Transaksi {
    public static final long BATAS_DISKON = 100000;
    public static final String MENUNGGU_KIRIM = "Menunggu kirim";
    public static final String TERKIRIM = "Terkirim";

    // dibuat sekali saja, dipakai server untuk menolak kiriman dobel
    private final String kunci;
    private String nomor;
    private LocalDateTime waktu;
    private final String kasir;
    private final String idShift;
    private final List<DetailTransaksi> daftarItem = new ArrayList<>();
    private Pembayaran pembayaran;
    private boolean lunas = false;
    private String statusKirim = MENUNGGU_KIRIM;
    private int jumlahCetak = 0;

    public Transaksi(String kasir, String idShift) {
        this(UUID.randomUUID().toString(), kasir, idShift);
    }

    public Transaksi(String kunci, String kasir, String idShift) {
        this.kunci = kunci;
        this.kasir = kasir;
        this.idShift = idShift;
        this.waktu = LocalDateTime.now();
    }

    private void cekBolehDiubah() throws KasirException {
        if (lunas) {
            throw new KasirException("Transaksi " + nomor + " sudah lunas dan tidak boleh diubah/dihapus. Koreksi hanya lewat retur.");
        }
    }

    public void tambahBarang(Barang barang, int jumlah) throws KasirException {
        cekBolehDiubah();
        if (barang == null) {
            throw new KasirException("Pilih barang dulu.");
        }
        if (!barang.isAktif()) {
            throw new KasirException(barang.getNama() + " sudah tidak dijual (nonaktif).");
        }
        if (jumlah <= 0) {
            throw new KasirException("Jumlah barang minimal 1.");
        }
        for (DetailTransaksi d : daftarItem) {
            if (d.getKodeBarang().equals(barang.getKode())) {
                int jumlahBaru = d.getJumlah() + jumlah;
                cekStok(barang, jumlahBaru);
                d.setJumlah(jumlahBaru);
                return;
            }
        }
        cekStok(barang, jumlah);
        daftarItem.add(new DetailTransaksi(barang, jumlah));
    }

    public void ubahJumlah(int index, int jumlahBaru) throws KasirException {
        cekBolehDiubah();
        cekIndex(index);
        if (jumlahBaru <= 0) {
            throw new KasirException("Jumlah minimal 1. Kalau mau dibatalkan pakai tombol Hapus Barang.");
        }
        DetailTransaksi d = daftarItem.get(index);
        cekStok(d.getBarang(), jumlahBaru);
        d.setJumlah(jumlahBaru);
    }

    public void hapusBarang(int index) throws KasirException {
        cekBolehDiubah();
        cekIndex(index);
        daftarItem.remove(index);
    }

    public void hapus() throws KasirException {
        cekBolehDiubah();
        daftarItem.clear();
    }

    private void cekIndex(int index) throws KasirException {
        if (index < 0 || index >= daftarItem.size()) {
            throw new KasirException("Pilih barang di keranjang dulu.");
        }
    }

    private void cekStok(Barang b, int jumlah) throws KasirException {
        if (b != null && !b.stokCukup(jumlah)) {
            throw new KasirException("Stok " + b.getNama() + " tidak cukup. Diminta " + jumlah + ", sisa " + b.getStok() + ".");
        }
    }

    public long getSubtotal() {
        long total = 0;
        for (DetailTransaksi d : daftarItem) {
            total += d.getSubtotal();
        }
        return total;
    }

    // aturan 3: harus LEBIH dari 100.000
    public long getDiskon() {
        long sub = getSubtotal();
        if (sub > BATAS_DISKON) {
            return Math.round(sub * 5 / 100.0);
        }
        return 0;
    }

    public long getTotal() {
        return getSubtotal() - getDiskon();
    }

    public void bayar(Pembayaran bayar, PenomoranTransaksi penomoran) throws KasirException {
        cekBolehDiubah();
        if (daftarItem.isEmpty()) {
            throw new KasirException("Keranjang masih kosong.");
        }
        bayar.proses(getTotal());

        for (DetailTransaksi d : daftarItem) {
            cekStok(d.getBarang(), d.getJumlah());
        }
        for (DetailTransaksi d : daftarItem) {
            if (d.getBarang() != null) {
                d.getBarang().kurangiStok(d.getJumlah());
            }
        }

        this.pembayaran = bayar;
        this.waktu = LocalDateTime.now();
        this.nomor = penomoran.nomorBerikutnya(waktu.toLocalDate());
        this.lunas = true;
    }

    public void pulihkan(String nomor, LocalDateTime waktu, Pembayaran pembayaran,
            String statusKirim, int jumlahCetak, List<DetailTransaksi> item) {
        this.nomor = nomor;
        this.waktu = waktu;
        this.pembayaran = pembayaran;
        this.statusKirim = statusKirim;
        this.jumlahCetak = jumlahCetak;
        this.daftarItem.clear();
        this.daftarItem.addAll(item);
        this.lunas = true;
    }

    public void tandaiDicetak() {
        jumlahCetak++;
    }

    public String getKunci() {
        return kunci;
    }

    public String getNomor() {
        return nomor;
    }

    public LocalDateTime getWaktu() {
        return waktu;
    }

    public String getKasir() {
        return kasir;
    }

    public String getIdShift() {
        return idShift;
    }

    public List<DetailTransaksi> getDaftarItem() {
        return Collections.unmodifiableList(daftarItem);
    }

    public Pembayaran getPembayaran() {
        return pembayaran;
    }

    public boolean isLunas() {
        return lunas;
    }

    public String getStatusKirim() {
        return statusKirim;
    }

    public void setStatusKirim(String statusKirim) {
        this.statusKirim = statusKirim;
    }

    public int getJumlahCetak() {
        return jumlahCetak;
    }
}
