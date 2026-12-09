package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import Model.Format;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * P6e: laporan penjualan harian/mingguan/bulanan, laba kotor per barang, produk terlaris,
 * dan stok menipis. Hanya pemilik (dicek lagi di LayananBackOffice.laporan).
 *
 * @author Mikhael
 */
class PanelLaporan extends PanelBackOffice {
    private final JComboBox<String> cmbPeriode = new JComboBox<>(new String[]{"Harian", "Mingguan", "Bulanan", "Pilih tanggal"});
    private final JTextField txtDari = new JTextField(9);
    private final JTextField txtSampai = new JTextField(9);
    private final JTextArea txtRingkasan = new JTextArea(12, 40);
    private final DefaultTableModel modelLaba = Tampilan.model("Kode", "Nama", "Terjual", "Penjualan", "HPP", "Laba Kotor");
    private final DefaultTableModel modelHari = Tampilan.model("Tanggal", "Jumlah Transaksi", "Total");
    private final DefaultTableModel modelMenipis = Tampilan.model("Kode", "Nama", "Stok", "Stok Minimum");
    private final GrafikTerlaris grafik = new GrafikTerlaris();
    private LayananBackOffice.Laporan terakhir;

    PanelLaporan(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        txtRingkasan.setEditable(false);
        txtRingkasan.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        cmbPeriode.addActionListener(e -> aturTanggal());
        aturTanggal();
        add(Tampilan.baris(Tampilan.label("Periode:"), cmbPeriode, Tampilan.label("Dari (dd/MM/yyyy):"), txtDari,
                Tampilan.label("Sampai:"), txtSampai, Tampilan.tombol("Tampilkan", this::muat),
                Tampilan.tombol("Cetak", this::cetak), Tampilan.tombol("Ekspor CSV", this::ekspor)), BorderLayout.NORTH);

        JPanel kiri = new JPanel(new GridLayout(2, 1, 4, 4));
        kiri.add(new JScrollPane(txtRingkasan));
        kiri.add(grafik);
        JTabbedPane kanan = new JTabbedPane();
        kanan.addTab("Laba Kotor per Barang", new JScrollPane(Tampilan.tabel(modelLaba)));
        kanan.addTab("Penjualan per Hari", new JScrollPane(Tampilan.tabel(modelHari)));
        kanan.addTab("Stok Menipis", new JScrollPane(Tampilan.tabel(modelMenipis)));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, kiri, kanan);
        split.setDividerLocation(430);
        add(split, BorderLayout.CENTER);
    }

    private void aturTanggal() {
        LocalDate hariIni = LocalDate.now();
        LocalDate dari;
        switch (cmbPeriode.getSelectedIndex()) {
            case 0:
                dari = hariIni;
                break;
            case 1:
                dari = hariIni.with(DayOfWeek.MONDAY);
                break;
            case 2:
                dari = hariIni.withDayOfMonth(1);
                break;
            default:
                txtDari.setEditable(true);
                txtSampai.setEditable(true);
                return;
        }
        txtDari.setText(dari.format(Tampilan.FMT_TGL));
        txtSampai.setText(hariIni.format(Tampilan.FMT_TGL));
        txtDari.setEditable(false);
        txtSampai.setEditable(false);
    }

    @Override
    void muat() {
        try {
            LocalDate dari = LocalDate.parse(txtDari.getText().trim(), Tampilan.FMT_TGL);
            LocalDate sampai = LocalDate.parse(txtSampai.getText().trim(), Tampilan.FMT_TGL);
            LayananBackOffice.Laporan l = layanan.laporan(pengguna, dari, sampai);
            terakhir = l;
            StringBuilder sb = new StringBuilder();
            sb.append("LAPORAN PENJUALAN TOKO SINAR MART\n");
            sb.append("Periode ").append(txtDari.getText()).append(" s/d ").append(txtSampai.getText()).append("\n");
            sb.append("----------------------------------------\n");
            sb.append(String.format("%-22s %17s%n", "Jumlah transaksi", l.jumlahTransaksi));
            sb.append(String.format("%-22s %17s%n", "Omzet (penjualan)", Format.rupiah(l.penjualan)));
            sb.append(String.format("%-22s %17s%n", "Total diskon", Format.rupiah(l.diskon)));
            sb.append(String.format("%-22s %17s%n", "HPP", Format.rupiah(l.hpp)));
            sb.append(String.format("%-22s %17s%n", "Laba kotor", Format.rupiah(l.labaKotor)));
            sb.append(String.format("%-22s %17s%n", "Pengembalian retur", Format.rupiah(l.pengembalianRetur)));
            sb.append(String.format("%-22s %17s%n", "Kerugian barang rusak", Format.rupiah(l.kerugian)));
            sb.append("\nKomposisi metode bayar:\n");
            for (Map.Entry<String, Long> e : l.perMetode.entrySet()) {
                long persen = l.penjualan == 0 ? 0 : Math.round(e.getValue() * 100.0 / l.penjualan);
                sb.append(String.format("  %-10s %17s (%d%%)%n", e.getKey().toUpperCase(), Format.rupiah(e.getValue()), persen));
            }
            txtRingkasan.setText(sb.toString());
            txtRingkasan.setCaretPosition(0);
            Tampilan.isiTabel(modelLaba, l.labaPerBarang, m -> new Object[]{m.get("kode"), m.get("nama"), m.get("terjual"),
                Tampilan.rp(m.get("penjualan")), Tampilan.rp(m.get("hpp")), Tampilan.rp(m.get("laba"))});
            Tampilan.isiTabel(modelHari, l.perHari, m -> new Object[]{Tampilan.teks(m.get("tanggal")), m.get("jumlah"), Tampilan.rp(m.get("total"))});
            Tampilan.isiTabel(modelMenipis, l.stokMenipis, m -> new Object[]{m.get("kode"), m.get("nama"), m.get("stok"), m.get("stok_minimum")});
            grafik.isi(l.terlaris);
        } catch (java.time.format.DateTimeParseException e) {
            Tampilan.info(this, "Format tanggal harus dd/MM/yyyy.");
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private void cetak() {
        if (terakhir == null) {
            Tampilan.info(this, "Tampilkan laporan dulu.");
            return;
        }
        StringBuilder sb = new StringBuilder(txtRingkasan.getText()).append("\nLABA KOTOR PER BARANG\n");
        for (Map<String, Object> m : terakhir.labaPerBarang) {
            sb.append(String.format("%-24s %4s  %15s%n", m.get("nama"), m.get("terjual"), Tampilan.rp(m.get("laba"))));
        }
        try {
            JTextArea t = new JTextArea(sb.toString());
            t.setFont(txtRingkasan.getFont());
            t.print();
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private void ekspor() {
        if (terakhir == null) {
            Tampilan.info(this, "Tampilkan laporan dulu.");
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("laporan_" + txtDari.getText().replace('/', '-') + "_" + txtSampai.getText().replace('/', '-') + ".csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try (PrintWriter w = new PrintWriter(fc.getSelectedFile(), StandardCharsets.UTF_8)) {
            w.println("Periode;" + txtDari.getText() + ";" + txtSampai.getText());
            w.println("Jumlah transaksi;" + terakhir.jumlahTransaksi);
            w.println("Omzet;" + terakhir.penjualan);
            w.println("Diskon;" + terakhir.diskon);
            w.println("HPP;" + terakhir.hpp);
            w.println("Laba kotor;" + terakhir.labaKotor);
            w.println("Pengembalian retur;" + terakhir.pengembalianRetur);
            w.println("Kerugian barang;" + terakhir.kerugian);
            for (Map.Entry<String, Long> e : terakhir.perMetode.entrySet()) {
                w.println("Metode " + e.getKey() + ";" + e.getValue());
            }
            w.println();
            w.println("Kode;Nama;Terjual;Penjualan;HPP;Laba");
            for (Map<String, Object> m : terakhir.labaPerBarang) {
                w.println(m.get("kode") + ";" + m.get("nama") + ";" + m.get("terjual") + ";" + m.get("penjualan") + ";" + m.get("hpp") + ";" + m.get("laba"));
            }
        } catch (Exception e) {
            Tampilan.gagal(this, e);
            return;
        }
        // Pesan baru muncul setelah file ditutup, jadi isinya sudah lengkap tersimpan.
        Tampilan.info(this, "Laporan disimpan ke " + fc.getSelectedFile().getAbsolutePath());
    }

    /** Grafik batang sederhana 5 produk terlaris. */
    private static class GrafikTerlaris extends JPanel {
        private List<Map<String, Object>> data = new ArrayList<>();

        GrafikTerlaris() {
            setPreferredSize(new Dimension(400, 200));
            setBackground(Color.WHITE);
        }

        void isi(List<Map<String, Object>> d) {
            data = d;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setColor(Color.BLACK);
            g.setFont(getFont().deriveFont(Font.BOLD));
            g.drawString("Produk Terlaris (jumlah terjual)", 10, 18);
            g.setFont(getFont().deriveFont(Font.PLAIN));
            if (data.isEmpty()) {
                g.drawString("Belum ada penjualan pada periode ini.", 10, 40);
                return;
            }
            long maks = 1;
            for (Map<String, Object> m : data) {
                maks = Math.max(maks, Tampilan.angka(m.get("terjual")));
            }
            int lebarLabel = 150;
            int lebarMaks = Math.max(50, getWidth() - lebarLabel - 60);
            int tinggi = Math.max(18, (getHeight() - 35) / data.size() - 6);
            int y = 30;
            for (Map<String, Object> m : data) {
                long n = Tampilan.angka(m.get("terjual"));
                int w = (int) (lebarMaks * n / maks);
                g.setColor(Color.DARK_GRAY);
                String nama = String.valueOf(m.get("nama"));
                g.drawString(nama.length() > 22 ? nama.substring(0, 22) : nama, 10, y + tinggi / 2 + 5);
                g.setColor(new Color(52, 101, 164));
                g.fillRect(lebarLabel, y, w, tinggi);
                g.setColor(Color.BLACK);
                g.drawString(String.valueOf(n), lebarLabel + w + 5, y + tinggi / 2 + 5);
                y += tinggi + 6;
            }
        }
    }
}
