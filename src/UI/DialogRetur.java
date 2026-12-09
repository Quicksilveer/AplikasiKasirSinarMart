package UI;

import Layanan.KoneksiDB;
import Layanan.LayananBackOffice;
import Layanan.LayananBackOffice.ItemRetur;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.io.File;
import java.util.ArrayList;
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
 * P5a-b: kasir mengajukan retur pelanggan (aturan 7: wajib nomor struk, maksimal 2 hari).
 * Beberapa barang sekaligus boleh. Retur menunggu persetujuan pemilik.
 *
 * @author Mikhael
 */
final class DialogRetur {
    private DialogRetur() {
    }

    static void tampilkan(Component induk, String namaKasir, String noTransaksiAwal) {
        LayananBackOffice layanan = new LayananBackOffice(KoneksiDB.dariFile(new File("db.properties")));
        String no = JOptionPane.showInputDialog(induk, "Nomor transaksi di struk (mis. TRX-20261205-0007):",
                noTransaksiAwal == null ? "" : noTransaksiAwal);
        if (no == null || no.trim().isEmpty()) {
            return;
        }
        try {
            Map<String, Object> t = layanan.cariTransaksi(no.trim());
            if (t == null) {
                JOptionPane.showMessageDialog(induk, "Nomor struk tidak ditemukan di server.\n"
                        + "(Transaksi offline harus terkirim dulu sebelum bisa diretur.)", "Retur ditolak", JOptionPane.ERROR_MESSAGE);
                return;
            }
            List<Map<String, Object>> barang = layanan.barangTransaksi(Tampilan.angka(t.get("id")));
            DefaultTableModel m = new DefaultTableModel(new Object[]{"Kode", "Nama", "Dibeli", "Sudah Diretur", "Jumlah Retur",
                "Alasan", "Layak Jual"}, 0) {
                @Override
                public boolean isCellEditable(int r, int c) {
                    return c >= 4;
                }

                @Override
                public Class<?> getColumnClass(int c) {
                    return c == 6 ? Boolean.class : Object.class;
                }
            };
            for (Map<String, Object> b : barang) {
                m.addRow(new Object[]{b.get("kode_barang"), b.get("nama"), b.get("jumlah"), b.get("sudah_diretur"), "", "", Boolean.FALSE});
            }
            JTable tb = new JTable(m);
            tb.setRowHeight(24);
            JScrollPane g = new JScrollPane(tb);
            g.setPreferredSize(new Dimension(700, 200));
            JComboBox<String> tindakan = new JComboBox<>(new String[]{"Uang kembali", "Tukar barang"});
            JPanel f = new JPanel(new BorderLayout(4, 4));
            f.add(Tampilan.baris(Tampilan.label(t.get("no_transaksi") + " - " + Tampilan.teks(t.get("waktu"))
                    + " - total " + Tampilan.rp(t.get("total"))), Tampilan.label("   Tindakan:"), tindakan), BorderLayout.NORTH);
            f.add(g, BorderLayout.CENTER);
            f.add(Tampilan.label("Isi \"Jumlah Retur\" dan alasan untuk setiap barang yang dikembalikan (boleh lebih dari satu barang)."),
                    BorderLayout.SOUTH);
            // Dialog dibuka lagi dengan isian yang sama bila ada kesalahan, supaya tidak perlu mengisi ulang.
            while (true) {
                if (JOptionPane.showConfirmDialog(induk, f, "Retur Barang Pelanggan", JOptionPane.OK_CANCEL_OPTION,
                        JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                    return;
                }
                try {
                    if (tb.isEditing()) {
                        tb.getCellEditor().stopCellEditing();
                    }
                    List<ItemRetur> item = new ArrayList<>();
                    for (int r = 0; r < m.getRowCount(); r++) {
                        String j = String.valueOf(m.getValueAt(r, 4)).trim();
                        if (j.isEmpty() || "0".equals(j)) {
                            continue;
                        }
                        String alasan = String.valueOf(m.getValueAt(r, 5)).trim();
                        if (alasan.isEmpty()) {
                            throw new Model.KasirException("Tulis alasan retur untuk " + m.getValueAt(r, 1) + ".");
                        }
                        item.add(new ItemRetur((String) m.getValueAt(r, 0), Integer.parseInt(j), alasan, Boolean.TRUE.equals(m.getValueAt(r, 6))));
                    }
                    List<String> nomor = layanan.ajukanRetur(namaKasir, no.trim(),
                            tindakan.getSelectedIndex() == 0 ? "uang_kembali" : "tukar_barang", item);
                    JOptionPane.showMessageDialog(induk, "Retur diajukan: " + String.join(", ", nomor)
                            + "\nStatus: menunggu persetujuan pemilik.", "Retur", JOptionPane.INFORMATION_MESSAGE);
                    return;
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(induk, "Jumlah retur harus angka bulat.", "Retur ditolak", JOptionPane.ERROR_MESSAGE);
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(induk, e.getMessage(), "Retur ditolak", JOptionPane.ERROR_MESSAGE);
                }
            }
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(induk, "Jumlah retur harus angka bulat.", "Retur ditolak", JOptionPane.ERROR_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(induk, e.getMessage(), "Retur ditolak", JOptionPane.ERROR_MESSAGE);
        }
    }
}
