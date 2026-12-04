package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * P5c-d: pemilik mengotorisasi retur pelanggan. Barang layak jual kembali ke stok;
 * barang rusak (mis. Teh Botol bocor, Bukti Kejadian 4) dicatat sebagai biaya kerusakan dan TIDAK menambah stok.
 *
 * @author Mikhael
 */
class PanelReturPemilik extends PanelBackOffice {
    private final DefaultTableModel model = Tampilan.model("No Retur", "Diajukan", "No Transaksi", "Tgl Beli", "Barang", "Jumlah",
            "Alasan", "Tindakan", "Layak Jual", "Uang Kembali", "Status");
    private final JTable tabel = Tampilan.tabel(model);
    private final JComboBox<String> cmbStatus = new JComboBox<>(new String[]{"Menunggu", "Semua"});
    private List<Map<String, Object>> data = new ArrayList<>();

    PanelReturPemilik(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        cmbStatus.addActionListener(e -> muat());
        add(Tampilan.baris(Tampilan.label("Tampilkan:"), cmbStatus), BorderLayout.NORTH);
        add(new JScrollPane(tabel), BorderLayout.CENTER);
        add(Tampilan.baris(Tampilan.tombol("Setujui Retur", this::setujui), Tampilan.tombol("Tolak Retur", this::tolak),
                Tampilan.tombol("Muat Ulang", this::muat)), BorderLayout.SOUTH);
    }

    @Override
    void muat() {
        try {
            data = layanan.daftarRetur(cmbStatus.getSelectedIndex() == 0 ? "menunggu" : null);
            Tampilan.isiTabel(model, data, m -> new Object[]{m.get("no_retur"), Tampilan.teks(m.get("created_at")), m.get("no_transaksi"),
                Tampilan.teks(m.get("waktu_beli")), m.get("barang"), m.get("jumlah"), m.get("alasan"),
                "uang_kembali".equals(m.get("tindakan")) ? "Uang kembali" : "Tukar barang",
                LayananBackOffice.benar(m.get("layak_jual")) ? "Ya" : "Tidak", Tampilan.rp(m.get("nilai_pengembalian")), m.get("status")});
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private Map<String, Object> terpilih() {
        int b = tabel.getSelectedRow();
        if (b < 0) {
            Tampilan.info(this, "Pilih retur di tabel dulu.");
            return null;
        }
        return data.get(b);
    }

    private void setujui() {
        Map<String, Object> m = terpilih();
        if (m == null) {
            return;
        }
        JCheckBox layak = new JCheckBox("Barang masih layak jual (kembalikan ke stok)", LayananBackOffice.benar(m.get("layak_jual")));
        JTextField catatan = new JTextField(25);
        JPanel f = new JPanel(new GridLayout(0, 1, 4, 4));
        f.add(new JLabel(m.get("no_retur") + ": " + m.get("jumlah") + " x " + m.get("barang") + " - " + m.get("alasan")));
        f.add(layak);
        f.add(new JLabel("Jika tidak layak jual, barang dicatat sebagai biaya kerusakan dan tidak masuk stok jual."));
        f.add(Tampilan.baris(Tampilan.label("Catatan:"), catatan));
        if (JOptionPane.showConfirmDialog(this, f, "Setujui Retur", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            coba(() -> {
                layanan.setujuiRetur(pengguna, Tampilan.angka(m.get("id")), layak.isSelected(), catatan.getText());
                Tampilan.info(this, "Retur " + m.get("no_retur") + " disetujui"
                        + (layak.isSelected() ? "; stok bertambah." : "; dicatat sebagai biaya kerusakan (stok tidak bertambah)."));
            });
        }
    }

    private void tolak() {
        Map<String, Object> m = terpilih();
        if (m == null) {
            return;
        }
        String alasan = Tampilan.tanya(this, "Alasan menolak retur " + m.get("no_retur") + ":");
        if (alasan != null) {
            coba(() -> layanan.tolakRetur(pengguna, Tampilan.angka(m.get("id")), alasan));
        }
    }
}
