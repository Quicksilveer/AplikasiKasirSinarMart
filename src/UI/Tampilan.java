package UI;

import Model.Format;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Bantuan kecil untuk form back office: tabel baca-saja, format nilai, dan pesan.
 *
 * @author Mikhael
 */
final class Tampilan {
    static final DateTimeFormatter FMT_TGL = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final DateTimeFormatter FMT_JAM = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    static final Color MERAH_MUDA = new Color(255, 215, 215);
    static final Color KUNING = new Color(255, 240, 190);

    private Tampilan() {
    }

    /** Model tabel yang tidak bisa diedit langsung. */
    static DefaultTableModel model(String... kolom) {
        return new DefaultTableModel(kolom, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    static JTable tabel(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setRowHeight(24);
        t.setAutoCreateRowSorter(false);
        t.getTableHeader().setReorderingAllowed(false);
        return t;
    }

    static JPanel baris(Component... isi) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (Component c : isi) {
            p.add(c);
        }
        return p;
    }

    static JButton tombol(String teks, Runnable aksi) {
        JButton b = new JButton(teks);
        b.addActionListener(e -> aksi.run());
        return b;
    }

    static JLabel label(String teks) {
        return new JLabel(teks);
    }

    static String teks(Object o) {
        if (o == null) {
            return "-";
        }
        if (o instanceof LocalDateTime) {
            return ((LocalDateTime) o).format(FMT_JAM);
        }
        if (o instanceof LocalDate) {
            return ((LocalDate) o).format(FMT_TGL);
        }
        if (o instanceof Boolean) {
            return (Boolean) o ? "Ya" : "Tidak";
        }
        return o.toString();
    }

    static String rp(Object o) {
        return o == null ? "-" : Format.rupiah(((Number) o).longValue());
    }

    static long angka(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }

    static String statusVerifikasi(Object s) {
        if ("menunggu".equals(s)) {
            return "Menunggu Verifikasi Pemilik";
        }
        if ("disetujui".equals(s)) {
            return "Disetujui";
        }
        if ("ditolak".equals(s)) {
            return "Ditolak";
        }
        return teks(s);
    }

    static String statusPesanan(Object s) {
        if ("menunggu_penerimaan".equals(s)) {
            return "Menunggu Penerimaan";
        }
        if ("diterima".equals(s)) {
            return "Diterima";
        }
        if ("dibatalkan".equals(s)) {
            return "Dibatalkan";
        }
        return teks(s);
    }

    static void isiTabel(DefaultTableModel model, List<Map<String, Object>> data, Pengubah pengubah) {
        model.setRowCount(0);
        for (Map<String, Object> m : data) {
            model.addRow(pengubah.ubah(m));
        }
    }

    interface Pengubah {
        Object[] ubah(Map<String, Object> m);
    }

    /** Warnai baris tabel berdasarkan isi baris (misalnya stok menipis = merah muda). */
    static void warnaiBaris(JTable t, PenentuWarna penentu) {
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (!isSelected) {
                    Color w = penentu.warna(row);
                    c.setBackground(w == null ? Color.WHITE : w);
                }
                return c;
            }
        });
    }

    interface PenentuWarna {
        Color warna(int baris);
    }

    static void info(Component induk, String isi) {
        JOptionPane.showMessageDialog(induk, isi, "Informasi", JOptionPane.INFORMATION_MESSAGE);
    }

    static void gagal(Component induk, Exception e) {
        String judul = e.getMessage() != null && e.getMessage().startsWith("Akses Ditolak") ? "Akses Ditolak" : "Tidak bisa diproses";
        JOptionPane.showMessageDialog(induk, e.getMessage(), judul, JOptionPane.ERROR_MESSAGE);
    }

    static String tanya(Component induk, String pertanyaan) {
        String s = JOptionPane.showInputDialog(induk, pertanyaan);
        return s == null ? null : s.trim();
    }
}
