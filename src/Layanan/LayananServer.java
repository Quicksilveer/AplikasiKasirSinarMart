package Layanan;

import Model.Barang;
import Model.KasirException;
import Model.Shift;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Server pusat (web pemilik). Bisa dihidupkan/dimatikan untuk simulasi
 * koneksi putus. Turunannya menentukan data disimpan di mana:
 * - LayananServerMySQL : database sinar_mart di XAMPP (dipakai aplikasi)
 * - LayananServerFile  : file JSON (dipakai unit test)
 *
 * @author Mikhael
 */
public abstract class LayananServer {
    public static final String DITERIMA = "DITERIMA";
    public static final String SUDAH_ADA = "SUDAH_ADA";

    private boolean online = true;
    private boolean hilangkanResponBerikutnya = false;

    /**
     * Simpan transaksi kalau kuncinya belum pernah diterima.
     * @return DITERIMA atau SUDAH_ADA
     */
    protected abstract String simpanJikaBaru(String kunci, Map<String, Object> data) throws IOException;

    public abstract int getJumlahTransaksi();

    public abstract boolean sudahAda(String kunci);

    public abstract List<Map<String, Object>> getSemuaTransaksi();

    public final synchronized String terimaTransaksi(Map<String, Object> data) throws IOException {
        cekOnline();
        String kunci = (String) data.get("kunci");
        if (kunci == null || kunci.isEmpty()) {
            throw new IOException("Data ditolak server: kunci transaksi kosong.");
        }

        String hasil = simpanJikaBaru(kunci, data);

        // simulasi Bukti 1: data sudah masuk tapi respons tidak sampai ke kasir
        if (hilangkanResponBerikutnya) {
            hilangkanResponBerikutnya = false;
            throw new IOException("Waktu tunggu habis, respons server tidak diterima.");
        }
        return hasil;
    }

    protected void cekOnline() throws IOException {
        if (!isOnline()) {
            throw new IOException("Tidak bisa terhubung ke server (offline).");
        }
    }

    // ---- sinkron shift & barang. Bawaan: tidak melakukan apa-apa (dipakai versi file) ----

    /** Daftarkan shift ke server, kembalikan id dari server. */
    public long daftarkanShift(Shift s) throws IOException, KasirException {
        return 0;
    }

    /** Shift yang masih terbuka di server untuk kasir ini (null kalau tidak ada). */
    public Shift cariShiftTerbuka(String kasir) throws IOException {
        return null;
    }

    public void tutupShift(Shift s) throws IOException {
    }

    public List<Barang> bacaBarang() throws IOException {
        return new ArrayList<>();
    }

    public int nomorTerakhir(LocalDate tanggal) throws IOException {
        return 0;
    }

    public String getKeterangan() {
        return "Server";
    }

    public synchronized boolean isOnline() {
        return online;
    }

    public synchronized void setOnline(boolean online) {
        this.online = online;
    }

    public synchronized void setHilangkanResponBerikutnya(boolean b) {
        this.hilangkanResponBerikutnya = b;
    }

    public synchronized boolean isHilangkanResponBerikutnya() {
        return hilangkanResponBerikutnya;
    }
}
