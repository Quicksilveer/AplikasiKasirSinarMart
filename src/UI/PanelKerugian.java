package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.table.DefaultTableModel;

/**
 * Daftar barang rusak: retur ke pemasok (dari penerimaan) dan biaya kerusakan (dari retur pelanggan).
 * Barang di sini tidak pernah ditambahkan ke stok jual.
 *
 * @author Mikhael
 */
class PanelKerugian extends PanelBackOffice {
    private final DefaultTableModel model = Tampilan.model("Tanggal", "Kode", "Nama", "Jumlah", "Nilai", "Sumber", "Keterangan");
    private final JLabel lblTotal = new JLabel();

    PanelKerugian(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        add(new JScrollPane(Tampilan.tabel(model)), BorderLayout.CENTER);
        add(Tampilan.baris(lblTotal, Tampilan.tombol("Muat Ulang", this::muat)), BorderLayout.SOUTH);
    }

    @Override
    void muat() {
        try {
            java.util.List<java.util.Map<String, Object>> data = layanan.daftarKerugian();
            long total = 0;
            for (java.util.Map<String, Object> m : data) {
                total += Tampilan.angka(m.get("nilai"));
            }
            Tampilan.isiTabel(model, data, m -> new Object[]{Tampilan.teks(m.get("tanggal")), m.get("kode_barang"), m.get("nama"),
                m.get("jumlah"), Tampilan.rp(m.get("nilai")),
                "penerimaan".equals(m.get("sumber")) ? "Retur ke pemasok" : "Biaya kerusakan (retur pelanggan)", m.get("keterangan")});
            lblTotal.setText("Total nilai barang rusak: " + Tampilan.rp(total) + "   ");
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }
}
