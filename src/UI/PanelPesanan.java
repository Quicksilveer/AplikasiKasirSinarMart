package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * P2b: pembuatan pesanan pembelian (PO) ke pemasok. Nomor PO otomatis, status "Menunggu Penerimaan".
 *
 * @author Mikhael
 */
class PanelPesanan extends PanelBackOffice {
    private final DefaultTableModel model = Tampilan.model("No PO", "Tanggal", "Pemasok", "Total Item", "Status", "Catatan");
    private final JTable tabel = Tampilan.tabel(model);
    private List<Map<String, Object>> data = new ArrayList<>();

    PanelPesanan(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        add(new JScrollPane(tabel), BorderLayout.CENTER);
        add(Tampilan.baris(
                Tampilan.tombol("Buat PO Baru", this::buat),
                Tampilan.tombol("Lihat Detail", this::detail),
                Tampilan.tombol("Batalkan PO", this::batalkan),
                Tampilan.tombol("Muat Ulang", this::muat)), BorderLayout.SOUTH);
    }

    @Override
    void muat() {
        try {
            data = layanan.daftarPesanan(null);
            Tampilan.isiTabel(model, data, m -> new Object[]{m.get("no_po"), Tampilan.teks(m.get("tanggal")), m.get("pemasok"),
                m.get("total_item"), Tampilan.statusPesanan(m.get("status")), Tampilan.teks(m.get("catatan"))});
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private Map<String, Object> terpilih() {
        int b = tabel.getSelectedRow();
        if (b < 0) {
            Tampilan.info(this, "Pilih PO di tabel dulu.");
            return null;
        }
        return data.get(b);
    }

    private void buat() {
        try {
            List<Map<String, Object>> pemasok = layanan.daftarPemasok();
            JComboBox<String> cmb = new JComboBox<>();
            for (Map<String, Object> s : pemasok) {
                cmb.addItem(s.get("nama").toString());
            }
            // semua barang aktif; yang stoknya menipis sudah diisi saran jumlah pesan
            List<Map<String, Object>> barang = layanan.daftarBarang("", false);
            DefaultTableModel mb = new DefaultTableModel(new Object[]{"Kode", "Nama", "Stok", "Stok Min", "Jumlah Pesan"}, 0) {
                @Override
                public boolean isCellEditable(int r, int c) {
                    return c == 4;
                }
            };
            for (Map<String, Object> b : barang) {
                long stok = Tampilan.angka(b.get("stok"));
                long min = Tampilan.angka(b.get("stok_minimum"));
                mb.addRow(new Object[]{b.get("kode"), b.get("nama"), stok, min, stok <= min ? String.valueOf(Math.max(1, min * 2 - stok)) : ""});
            }
            JTable tb = Tampilan.tabel(mb);
            Tampilan.warnaiBaris(tb, r -> Tampilan.angka(mb.getValueAt(r, 2)) <= Tampilan.angka(mb.getValueAt(r, 3)) ? Tampilan.MERAH_MUDA : null);
            JScrollPane gulir = new JScrollPane(tb);
            gulir.setPreferredSize(new Dimension(620, 320));
            JTextField catatan = new JTextField(30);

            JPanel f = new JPanel(new BorderLayout(4, 4));
            f.add(Tampilan.baris(Tampilan.label("Pemasok:"), cmb, Tampilan.label("Catatan:"), catatan), BorderLayout.NORTH);
            f.add(gulir, BorderLayout.CENTER);
            f.add(Tampilan.label("Isi kolom \"Jumlah Pesan\". Baris merah = stok di bawah minimum (sudah diisi saran)."), BorderLayout.SOUTH);
            if (JOptionPane.showConfirmDialog(this, f, "Buat Pesanan Pembelian (PO)", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION || cmb.getSelectedIndex() < 0) {
                return;
            }
            if (tb.isEditing()) {
                tb.getCellEditor().stopCellEditing();
            }
            Map<String, Integer> item = new LinkedHashMap<>();
            for (int r = 0; r < mb.getRowCount(); r++) {
                String j = String.valueOf(mb.getValueAt(r, 4)).trim();
                if (!j.isEmpty()) {
                    item.put((String) mb.getValueAt(r, 0), Integer.valueOf(j));
                }
            }
            long idPemasok = Tampilan.angka(pemasok.get(cmb.getSelectedIndex()).get("id"));
            coba(() -> Tampilan.info(this, "PO " + layanan.buatPesanan(pengguna, idPemasok, catatan.getText(), item)
                    + " berhasil dibuat dengan status 'Menunggu Penerimaan'."));
        } catch (NumberFormatException e) {
            Tampilan.info(this, "Jumlah pesan harus angka bulat.");
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private void detail() {
        Map<String, Object> m = terpilih();
        if (m == null) {
            return;
        }
        try {
            DefaultTableModel md = Tampilan.model("Kode", "Nama", "Jumlah");
            Tampilan.isiTabel(md, layanan.detailPesanan(Tampilan.angka(m.get("id"))),
                    d -> new Object[]{d.get("kode_barang"), d.get("nama"), d.get("jumlah")});
            JScrollPane g = new JScrollPane(Tampilan.tabel(md));
            g.setPreferredSize(new Dimension(450, 220));
            JOptionPane.showMessageDialog(this, g, "Detail " + m.get("no_po") + " - " + m.get("pemasok"), JOptionPane.PLAIN_MESSAGE);
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private void batalkan() {
        Map<String, Object> m = terpilih();
        if (m == null) {
            return;
        }
        String alasan = Tampilan.tanya(this, "Alasan membatalkan " + m.get("no_po") + ":");
        if (alasan != null) {
            coba(() -> layanan.batalkanPesanan(pengguna, Tampilan.angka(m.get("id")), alasan));
        }
    }
}
