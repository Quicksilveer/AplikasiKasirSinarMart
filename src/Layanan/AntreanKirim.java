package Layanan;

import Model.DaftarShift;
import Model.KasirException;
import Model.Shift;
import Model.Transaksi;
import java.io.IOException;
import java.util.Map;

/**
 *
 * @author Mikhael
 */
public class AntreanKirim {
    private final PenyimpananLokal lokal;
    private final LayananServer server;
    private final DaftarShift daftarShift;
    private String pesanTerakhir = "";

    public AntreanKirim(PenyimpananLokal lokal, LayananServer server) {
        this(lokal, server, null);
    }

    public AntreanKirim(PenyimpananLokal lokal, LayananServer server, DaftarShift daftarShift) {
        this.lokal = lokal;
        this.server = server;
        this.daftarShift = daftarShift;
    }

    public void masukkan(Transaksi t) throws IOException {
        t.setStatusKirim(Transaksi.MENUNGGU_KIRIM);
        lokal.tambahTransaksi(t);
    }

    public synchronized int kirimSemua() {
        int berhasil = 0;
        boolean shiftBerubah = false;
        boolean gagal = false;
        for (Transaksi t : lokal.getMenungguKirim()) {
            try {
                Map<String, Object> data = PenyimpananLokal.transaksiKeMap(t);
                Shift s = daftarShift == null ? null : daftarShift.cari(t.getIdShift());
                if (s != null) {
                    if (s.getIdServer() == 0) {
                        // shift dibuka saat offline: daftarkan dulu ke server
                        s.setIdServer(server.daftarkanShift(s));
                        shiftBerubah = true;
                    }
                    data.put("idShiftServer", s.getIdServer());
                }
                String hasil = server.terimaTransaksi(data);
                t.setStatusKirim(Transaksi.TERKIRIM);
                berhasil++;
                if (LayananServer.SUDAH_ADA.equals(hasil)) {
                    pesanTerakhir = t.getNomor() + " sudah ada di server, kiriman ulang diabaikan (tidak dobel).";
                } else {
                    pesanTerakhir = t.getNomor() + " terkirim.";
                }
            } catch (IOException | KasirException e) {
                pesanTerakhir = "Gagal kirim " + t.getNomor() + ": " + e.getMessage();
                gagal = true;
                break;
            }
        }
        if (!gagal) {
            shiftBerubah |= kirimTutupShift();
        }
        if (berhasil > 0) {
            try {
                lokal.simpanRiwayat();
            } catch (IOException e) {
                pesanTerakhir = "Status kirim gagal disimpan: " + e.getMessage();
            }
        }
        if (shiftBerubah) {
            try {
                lokal.simpanShift(daftarShift.getSemuaShift());
            } catch (IOException e) {
                pesanTerakhir = "Data shift gagal disimpan: " + e.getMessage();
            }
        }
        return berhasil;
    }

    // shift yang sudah ditutup di kasir dan semua transaksinya sudah terkirim
    private boolean kirimTutupShift() {
        if (daftarShift == null) {
            return false;
        }
        boolean berubah = false;
        for (Shift s : daftarShift.getSemuaShift()) {
            if (!s.isTerkunci() || s.isTutupTerkirim() || s.getIdServer() == 0) {
                continue;
            }
            try {
                server.tutupShift(s);
                s.setTutupTerkirim(true);
                berubah = true;
                pesanTerakhir = "Tutup shift " + s.getKasir() + " terkirim ke server.";
            } catch (IOException e) {
                pesanTerakhir = "Tutup shift gagal dikirim: " + e.getMessage();
            }
        }
        return berubah;
    }

    public int getJumlahMenunggu() {
        return lokal.getMenungguKirim().size();
    }

    public String getPesanTerakhir() {
        return pesanTerakhir;
    }

    public LayananServer getServer() {
        return server;
    }
}
