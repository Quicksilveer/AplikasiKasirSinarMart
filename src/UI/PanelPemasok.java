package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * Halaman pemasok (aturan 10): hanya pesanan restok, status penerimaan, dan status utang/lunas
 * MILIK PEMASOK ITU SENDIRI. Membuka nomor PO/faktur pemasok lain ditolak "Akses Ditolak".
 *
 * @author Mikhael
 */
class PanelPemasok extends PanelBackOffice {
    private final DefaultTableModel modelPo = Tampilan.model("No PO", "Tanggal", "Total Item", "Status", "Catatan");
    private final DefaultTableModel modelTerima = Tampilan.model("No Faktur", "Tanggal", "No PO", "Faktur", "Baik", "Rusak",
            "Status Verifikasi", "Catatan");
    private final DefaultTableModel modelUtang = Tampilan.model("No Faktur", "Tanggal", "Jatuh Tempo", "Nilai", "Status");
    private final JTextField txtNomor = new JTextField(18);

    PanelPemasok(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        txtNomor.addActionListener(e -> buka());
        add(Tampilan.baris(Tampilan.label("Buka nomor PO / faktur:"), txtNomor, Tampilan.tombol("Buka", this::buka),
                Tampilan.tombol("Muat Ulang", this::muat)), BorderLayout.NORTH);
        JPanel isi = new JPanel(new GridLayout(3, 1, 6, 6));
        isi.add(bingkai("Pesanan restok untuk " + p.getNamaPemasok(), modelPo));
        isi.add(bingkai("Status penerimaan barang", modelTerima));
        isi.add(bingkai("Status pembayaran (utang / lunas)", modelUtang));
        add(isi, BorderLayout.CENTER);
    }

    private JScrollPane bingkai(String judul, DefaultTableModel m) {
        JScrollPane s = new JScrollPane(Tampilan.tabel(m));
        s.setBorder(BorderFactory.createTitledBorder(judul));
        return s;
    }

    @Override
    void muat() {
        Long id = pengguna.getPemasokId();
        if (!pengguna.isPemasok() || id == null) {
            Tampilan.info(this, LayananBackOffice.AKSES_DITOLAK);
            return;
        }
        try {
            Tampilan.isiTabel(modelPo, layanan.daftarPesanan(id), m -> new Object[]{m.get("no_po"), Tampilan.teks(m.get("tanggal")),
                m.get("total_item"), Tampilan.statusPesanan(m.get("status")), Tampilan.teks(m.get("catatan"))});
            Tampilan.isiTabel(modelTerima, layanan.daftarPenerimaan(id), m -> new Object[]{m.get("no_faktur"),
                Tampilan.teks(m.get("tanggal")), Tampilan.teks(m.get("no_po")), m.get("faktur"), m.get("baik"), m.get("rusak"),
                Tampilan.statusVerifikasi(m.get("status_verifikasi")), Tampilan.teks(m.get("catatan_verifikasi"))});
            Tampilan.isiTabel(modelUtang, layanan.daftarUtang(id), m -> new Object[]{m.get("no_faktur"), Tampilan.teks(m.get("tanggal")),
                Tampilan.teks(m.get("jatuh_tempo")), Tampilan.rp(m.get("nilai")),
                m.get("dibayar_pada") == null ? "Utang (belum lunas)" : "Lunas " + Tampilan.teks(m.get("dibayar_pada"))});
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    /** Membuka dokumen lewat nomor; data pemasok lain ditolak di LayananBackOffice. */
    private void buka() {
        String nomor = txtNomor.getText().trim();
        if (nomor.isEmpty()) {
            return;
        }
        try {
            java.util.List<java.util.Map<String, Object>> d = layanan.bukaDokumenPemasok(pengguna, nomor);
            DefaultTableModel m = Tampilan.model("Kode", "Nama", "Jumlah", "Baik", "Rusak");
            Tampilan.isiTabel(m, d, r -> new Object[]{r.get("kode_barang"), r.get("nama"),
                r.containsKey("jumlah") ? r.get("jumlah") : r.get("jumlah_faktur"),
                r.containsKey("jumlah_baik") ? r.get("jumlah_baik") : "-", r.containsKey("jumlah_rusak") ? r.get("jumlah_rusak") : "-"});
            JScrollPane g = new JScrollPane(Tampilan.tabel(m));
            g.setPreferredSize(new Dimension(480, 200));
            JOptionPane.showMessageDialog(this, g, "Dokumen " + nomor, JOptionPane.PLAIN_MESSAGE);
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }
}
