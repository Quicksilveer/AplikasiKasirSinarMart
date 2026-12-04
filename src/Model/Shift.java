package Model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 *
 * @author Mikhael
 */
public class Shift {
    private final String id;
    private final String kasir;
    private final long modalAwal;
    private final LocalDateTime waktuBuka;
    private LocalDateTime waktuTutup;
    private long uangFisik;
    private boolean terkunci = false;

    // id baris di tabel shift MySQL (0 = belum terdaftar di server)
    private long idServer;
    private boolean tutupTerkirim;

    private long totalTunai;
    private long totalQris;
    private long totalTransfer;
    private int jumlahTransaksi;

    // pengeluaran tambahan yang dicatat saat tutup shift (menunggu persetujuan pemilik)
    private final List<PengeluaranKas> pengeluaran = new ArrayList<>();

    public Shift(String id, String kasir, long modalAwal, LocalDateTime waktuBuka) {
        this.id = id;
        this.kasir = kasir;
        this.modalAwal = modalAwal;
        this.waktuBuka = waktuBuka;
    }

    public void catatTransaksi(Transaksi t) throws KasirException {
        if (terkunci) {
            throw new KasirException("Shift sudah ditutup, tidak bisa menerima transaksi lagi.");
        }
        long total = t.getTotal();
        switch (t.getPembayaran().getMetode()) {
            case "Tunai":
                totalTunai += total;
                break;
            case "QRIS":
                totalQris += total;
                break;
            default:
                totalTransfer += total;
        }
        jumlahTransaksi++;
    }

    public long getUangSeharusnya() {
        return modalAwal + totalTunai;
    }

    public long hitungSelisih(long uangDiLaci) {
        return uangDiLaci - getUangSeharusnya();
    }

    public long getSelisih() {
        return hitungSelisih(uangFisik);
    }

    public void tutup(long uangFisik) throws KasirException {
        tutup(uangFisik, Collections.emptyList());
    }

    /**
     * Tutup shift dengan pengeluaran tambahan. Uang seharusnya tetap modal + tunai;
     * pengeluaran ditampilkan terpisah dan baru mengurangi setelah disetujui pemilik.
     */
    public void tutup(long uangFisik, List<PengeluaranKas> daftarPengeluaran) throws KasirException {
        if (terkunci) {
            throw new KasirException("Shift ini sudah ditutup dan terkunci.");
        }
        if (uangFisik < 0) {
            throw new KasirException("Uang fisik tidak boleh minus.");
        }
        this.uangFisik = uangFisik;
        this.pengeluaran.clear();
        this.pengeluaran.addAll(daftarPengeluaran);
        this.waktuTutup = LocalDateTime.now();
        this.terkunci = true;
    }

    public void pulihkan(long tunai, long qris, long transfer, int jumlah,
            boolean terkunci, long uangFisik, LocalDateTime waktuTutup) {
        this.totalTunai = tunai;
        this.totalQris = qris;
        this.totalTransfer = transfer;
        this.jumlahTransaksi = jumlah;
        this.terkunci = terkunci;
        this.uangFisik = uangFisik;
        this.waktuTutup = waktuTutup;
    }

    public void pulihkanPengeluaran(List<PengeluaranKas> daftar) {
        pengeluaran.clear();
        pengeluaran.addAll(daftar);
    }

    public List<PengeluaranKas> getPengeluaran() {
        return Collections.unmodifiableList(pengeluaran);
    }

    public long getTotalPengeluaran() {
        long total = 0;
        for (PengeluaranKas p : pengeluaran) {
            total += p.getNominal();
        }
        return total;
    }

    /** Selisih kalau semua pengeluaran tambahan nanti disetujui pemilik. */
    public long getSelisihSetelahPengeluaran() {
        return uangFisik - (getUangSeharusnya() - getTotalPengeluaran());
    }

    public long getIdServer() {
        return idServer;
    }

    public void setIdServer(long idServer) {
        this.idServer = idServer;
    }

    public boolean isTutupTerkirim() {
        return tutupTerkirim;
    }

    public void setTutupTerkirim(boolean tutupTerkirim) {
        this.tutupTerkirim = tutupTerkirim;
    }

    public String getId() {
        return id;
    }

    public String getKasir() {
        return kasir;
    }

    public long getModalAwal() {
        return modalAwal;
    }

    public LocalDateTime getWaktuBuka() {
        return waktuBuka;
    }

    public LocalDateTime getWaktuTutup() {
        return waktuTutup;
    }

    public long getUangFisik() {
        return uangFisik;
    }

    public boolean isTerkunci() {
        return terkunci;
    }

    public long getTotalTunai() {
        return totalTunai;
    }

    public long getTotalQris() {
        return totalQris;
    }

    public long getTotalTransfer() {
        return totalTransfer;
    }

    public int getJumlahTransaksi() {
        return jumlahTransaksi;
    }
}
