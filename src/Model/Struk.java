package Model;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;

/**
 *
 * @author Mikhael
 */
public class Struk {
    private static final String GARIS = "----------------------------------";
    private static final DateTimeFormatter FMT_TGL = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Transaksi transaksi;

    public Struk(Transaksi transaksi) throws KasirException {
        if (!transaksi.isLunas()) {
            throw new KasirException("Struk hanya bisa dicetak untuk transaksi yang sudah lunas.");
        }
        this.transaksi = transaksi;
    }

    public String buatTeks(boolean cetakUlang) {
        StringBuilder sb = new StringBuilder();
        sb.append("        TOKO SINAR MART\n");
        sb.append("   Jl. Mawar No. 12, Kota Contoh\n");
        if (cetakUlang) {
            sb.append("     *** SALINAN / CETAK ULANG ***\n");
        }
        sb.append(GARIS).append("\n");
        sb.append("No   : ").append(transaksi.getNomor()).append("\n");
        sb.append("Tgl  : ").append(transaksi.getWaktu().format(FMT_TGL)).append("\n");
        sb.append("Kasir: ").append(transaksi.getKasir()).append("\n");
        sb.append(GARIS).append("\n");

        for (DetailTransaksi d : transaksi.getDaftarItem()) {
            String nama = d.getNamaBarang();
            if (nama.length() > 15) {
                nama = nama.substring(0, 15);
            }
            sb.append(String.format("%-15s%2d x %6s%8s\n", nama, d.getJumlah(),
                    Format.angka(d.getHarga()), Format.angka(d.getSubtotal())));
        }

        sb.append(GARIS).append("\n");
        sb.append(baris("Subtotal", Format.angka(transaksi.getSubtotal())));
        if (transaksi.getDiskon() > 0) {
            sb.append(baris("Diskon 5%", "-" + Format.angka(transaksi.getDiskon())));
        }
        sb.append(baris("TOTAL", Format.angka(transaksi.getTotal())));

        Pembayaran p = transaksi.getPembayaran();
        sb.append(baris(p.getMetode(), Format.angka(p.getNominal())));
        if (p instanceof Tunai) {
            sb.append(baris("Kembali", Format.angka(p.getKembalian())));
        } else if (p instanceof NonTunai nt) {
            sb.append(baris("Ref", nt.getReferensi()));
        }
        sb.append(GARIS).append("\n");
        sb.append("  Terima kasih, selamat belanja\n");
        if (cetakUlang) {
            sb.append("        ** CETAK ULANG **\n");
        }
        return sb.toString();
    }

    private String baris(String label, String nilai) {
        return String.format("%-20s%14s\n", label, nilai);
    }

    public File simpanTxt(File folder) throws IOException {
        if (!folder.exists()) {
            folder.mkdirs();
        }
        boolean ulang = transaksi.getJumlahCetak() > 0;
        String namaFile = transaksi.getNomor() + (ulang ? "-ulang" : "") + ".txt";
        File f = new File(folder, namaFile);
        Files.writeString(f.toPath(), buatTeks(ulang), StandardCharsets.UTF_8);
        transaksi.tandaiDicetak();
        return f;
    }
}
