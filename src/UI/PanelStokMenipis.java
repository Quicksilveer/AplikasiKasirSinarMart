package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import java.awt.Font;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Aturan 8: peringatan barang yang stoknya sudah di bawah / sama dengan stok minimum (restock alert).
 *
 * @author Mikhael
 */
class PanelStokMenipis extends PanelBackOffice {
    private final DefaultTableModel model = Tampilan.model("Kode", "Nama", "Satuan", "Stok", "Stok Minimum", "Saran Pesan");
    private final JTable tabel = Tampilan.tabel(model);
    private final JLabel lblInfo = new JLabel();

    PanelStokMenipis(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        lblInfo.setFont(lblInfo.getFont().deriveFont(Font.BOLD));
        add(Tampilan.baris(lblInfo, Tampilan.tombol("Muat Ulang", this::muat)), BorderLayout.NORTH);
        Tampilan.warnaiBaris(tabel, b -> Tampilan.angka(model.getValueAt(b, 3)) == 0 ? Tampilan.MERAH_MUDA : Tampilan.KUNING);
        add(new JScrollPane(tabel), BorderLayout.CENTER);
        add(Tampilan.baris(Tampilan.label("Merah = stok habis, kuning = stok <= batas minimum. Buat pesanan di tab \"Pesanan (PO)\".")),
                BorderLayout.SOUTH);
    }

    @Override
    void muat() {
        try {
            java.util.List<java.util.Map<String, Object>> data = layanan.stokMenipis();
            Tampilan.isiTabel(model, data, m -> new Object[]{m.get("kode"), m.get("nama"), m.get("satuan"),
                Tampilan.angka(m.get("stok")), m.get("stok_minimum"), Math.max(1, Tampilan.angka(m.get("saran_pesan")))});
            lblInfo.setText(data.isEmpty() ? "Tidak ada barang yang stoknya menipis."
                    : "PERINGATAN: " + data.size() + " barang stoknya di bawah batas minimum.");
            lblInfo.setForeground(data.isEmpty() ? new java.awt.Color(30, 130, 60) : new java.awt.Color(190, 30, 30));
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }
}
