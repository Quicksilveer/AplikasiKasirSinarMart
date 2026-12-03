package Model;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

/**
 *
 * @author Mikhael
 */
public class PenomoranTransaksi {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private final Properties data = new Properties();
    private final File berkas;

    public PenomoranTransaksi(File berkas) {
        this.berkas = berkas;
        if (berkas != null && berkas.exists()) {
            try (FileReader r = new FileReader(berkas)) {
                data.load(r);
            } catch (IOException e) {
                System.out.println("Gagal baca nomor transaksi: " + e.getMessage());
            }
        }
    }

    public synchronized String nomorBerikutnya(LocalDate tanggal) {
        String tgl = tanggal.format(FMT);
        int terakhir = Integer.parseInt(data.getProperty(tgl, "0"));
        int baru = terakhir + 1;
        data.setProperty(tgl, String.valueOf(baru));
        simpan();
        return String.format("TRX-%s-%04d", tgl, baru);
    }

    // supaya nomor lokal tidak bentrok dengan nomor yang sudah ada di database
    public synchronized void sesuaikan(LocalDate tanggal, int terakhirDiServer) {
        String tgl = tanggal.format(FMT);
        int terakhir = Integer.parseInt(data.getProperty(tgl, "0"));
        if (terakhirDiServer > terakhir) {
            data.setProperty(tgl, String.valueOf(terakhirDiServer));
            simpan();
        }
    }

    private void simpan() {
        if (berkas == null) {
            return;
        }
        try (FileWriter w = new FileWriter(berkas)) {
            data.store(w, "nomor terakhir per tanggal");
        } catch (IOException e) {
            System.out.println("Gagal simpan nomor transaksi: " + e.getMessage());
        }
    }
}
