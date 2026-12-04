package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import Layanan.SistemKasir;
import java.awt.BorderLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.WindowConstants;

/**
 * Halaman setelah login untuk admin gudang, pemilik, dan pemasok.
 * Tab yang tampil mengikuti hak akses peran (aturan 10).
 *
 * @author Mikhael
 */
public class FormBackOffice extends JFrame {
    private final JTabbedPane tab = new JTabbedPane();

    public FormBackOffice(SistemKasir sistem, LayananBackOffice layanan, Pengguna p) {
        setTitle("Toko Sinar Mart - " + p.getLabelPeran() + " (" + p.getNama() + ")");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);

        if (p.isPemasok()) {
            tab.addTab("Pesanan, Penerimaan & Utang Saya", new PanelPemasok(layanan, p));
        } else {
            tab.addTab("Barang & Harga", new PanelBarang(layanan, p));
            tab.addTab("Stok Menipis", new PanelStokMenipis(layanan, p));
            tab.addTab("Pesanan (PO)", new PanelPesanan(layanan, p));
            tab.addTab("Barang Masuk", new PanelPenerimaan(layanan, p));
            tab.addTab("Utang Dagang", new PanelUtang(layanan, p));
            tab.addTab("Retur Pemasok & Barang Rusak", new PanelKerugian(layanan, p));
            if (p.isPemilik()) {
                tab.addTab("Retur Pelanggan", new PanelReturPemilik(layanan, p));
                tab.addTab("Shift & Kas Keluar", new PanelShift(layanan, p));
                tab.addTab("Laporan", new PanelLaporan(layanan, p));
            }
        }
        tab.addChangeListener(e -> muatTabAktif());

        JLabel info = new JLabel("Masuk sebagai: " + p.getNama() + " (" + p.getLabelPeran()
                + (p.getNamaPemasok() == null ? "" : " - " + p.getNamaPemasok()) + ")");
        info.setFont(info.getFont().deriveFont(Font.BOLD));
        JButton keluar = new JButton("Keluar (Logout)");
        keluar.addActionListener(e -> {
            dispose();
            new FormLogin(sistem, layanan).setVisible(true);
        });
        JPanel atas = new JPanel(new BorderLayout());
        atas.setBorder(BorderFactory.createEmptyBorder(6, 8, 0, 8));
        atas.add(info, BorderLayout.WEST);
        atas.add(keluar, BorderLayout.EAST);

        getContentPane().add(atas, BorderLayout.NORTH);
        getContentPane().add(tab, BorderLayout.CENTER);
        setSize(1100, 650);
        setLocationRelativeTo(null);
        muatTabAktif();
    }

    private void muatTabAktif() {
        if (tab.getSelectedComponent() instanceof PanelBackOffice) {
            ((PanelBackOffice) tab.getSelectedComponent()).muat();
        }
    }
}
