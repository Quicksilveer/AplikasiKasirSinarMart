package UI;

import Layanan.LayananBackOffice;
import Layanan.LayananBackOffice.ItemTerima;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.time.LocalDate;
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
 * P2c-e: pencatatan barang masuk (faktur vs fisik baik/rusak), pembayaran tunai/utang dagang,
 * dan verifikasi pemilik untuk barang masuk bermasalah (Bukti Kejadian 3).
 *
 * @author Mikhael
 */
class PanelPenerimaan extends PanelBackOffice {
    private final DefaultTableModel model = Tampilan.model("No Faktur", "Tanggal", "Pemasok", "No PO", "Faktur", "Baik", "Rusak",
            "Status Verifikasi", "Bayar", "Jatuh Tempo", "Catatan Verifikasi");
    private final JTable tabel = Tampilan.tabel(model);
    private List<Map<String, Object>> data = new ArrayList<>();

    PanelPenerimaan(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        Tampilan.warnaiBaris(tabel, b -> "menunggu".equals(data.get(b).get("status_verifikasi")) ? Tampilan.KUNING : null);
        add(new JScrollPane(tabel), BorderLayout.CENTER);
        JPanel tombol = Tampilan.baris(
                Tampilan.tombol("Catat Barang Masuk", this::catat),
                Tampilan.tombol("Lihat Detail", this::detail));
        if (p.isPemilik()) {
            tombol.add(Tampilan.tombol("Setujui (Verifikasi)", this::setujui));
            tombol.add(Tampilan.tombol("Tolak", this::tolak));
        } else {
            tombol.add(Tampilan.label("  Baris kuning menunggu verifikasi pemilik; stok jual belum bertambah."));
        }
        tombol.add(Tampilan.tombol("Muat Ulang", this::muat));
        add(tombol, BorderLayout.SOUTH);
    }

    @Override
    void muat() {
        try {
            data = layanan.daftarPenerimaan(null);
            Tampilan.isiTabel(model, data, m -> new Object[]{m.get("no_faktur"), Tampilan.teks(m.get("tanggal")), m.get("pemasok"),
                Tampilan.teks(m.get("no_po")), m.get("faktur"), m.get("baik"), m.get("rusak"),
                Tampilan.statusVerifikasi(m.get("status_verifikasi")),
                "utang".equals(m.get("status_bayar")) ? (m.get("dibayar_pada") == null ? "Utang" : "Utang (Lunas)") : "Tunai",
                Tampilan.teks(m.get("jatuh_tempo")), Tampilan.teks(m.get("catatan_verifikasi"))});
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private Map<String, Object> terpilih() {
        int b = tabel.getSelectedRow();
        if (b < 0) {
            Tampilan.info(this, "Pilih data barang masuk di tabel dulu.");
            return null;
        }
        return data.get(b);
    }

    private void catat() {
        try {
            List<Map<String, Object>> pemasok = layanan.daftarPemasok();
            List<Map<String, Object>> semuaPo = layanan.daftarPesanan(null);
            JComboBox<String> cmbPemasok = new JComboBox<>();
            for (Map<String, Object> s : pemasok) {
                cmbPemasok.addItem(s.get("nama").toString());
            }
            JComboBox<String> cmbPo = new JComboBox<>();
            List<Map<String, Object>> poTampil = new ArrayList<>();
            DefaultTableModel mi = new DefaultTableModel(new Object[]{"Kode", "Nama", "Jumlah Faktur", "Kondisi Baik", "Rusak", "Catatan"}, 0) {
                @Override
                public boolean isCellEditable(int r, int c) {
                    return c != 1;
                }
            };
            Runnable isiPo = () -> {
                cmbPo.removeAllItems();
                poTampil.clear();
                cmbPo.addItem("(tanpa PO)");
                if (cmbPemasok.getSelectedIndex() < 0) {
                    return;
                }
                long id = Tampilan.angka(pemasok.get(cmbPemasok.getSelectedIndex()).get("id"));
                for (Map<String, Object> po : semuaPo) {
                    if (Tampilan.angka(po.get("pemasok_id")) == id && "menunggu_penerimaan".equals(po.get("status"))) {
                        poTampil.add(po);
                        cmbPo.addItem(po.get("no_po") + " (" + po.get("total_item") + " item)");
                    }
                }
            };
            cmbPemasok.addActionListener(e -> isiPo.run());
            cmbPo.addActionListener(e -> {
                int i = cmbPo.getSelectedIndex() - 1;
                if (i < 0 || i >= poTampil.size()) {
                    return;
                }
                try {
                    mi.setRowCount(0);
                    for (Map<String, Object> d : layanan.detailPesanan(Tampilan.angka(poTampil.get(i).get("id")))) {
                        mi.addRow(new Object[]{d.get("kode_barang"), d.get("nama"), d.get("jumlah"), d.get("jumlah"), 0, ""});
                    }
                } catch (Exception ex) {
                    Tampilan.gagal(this, ex);
                }
            });
            isiPo.run();

            JTable ti = Tampilan.tabel(mi);
            JScrollPane gulir = new JScrollPane(ti);
            gulir.setPreferredSize(new Dimension(680, 200));
            JTextField noFaktur = new JTextField(14);
            JCheckBox utang = new JCheckBox("Bayar dengan utang dagang");
            JTextField tempo = new JTextField(LocalDate.now().plusDays(30).format(Tampilan.FMT_TGL), 10);

            JPanel atas = new JPanel(new GridLayout(0, 2, 6, 4));
            atas.add(new JLabel("No faktur")); atas.add(noFaktur);
            atas.add(new JLabel("Pemasok")); atas.add(cmbPemasok);
            atas.add(new JLabel("Pesanan (PO)")); atas.add(cmbPo);
            atas.add(utang); atas.add(Tampilan.baris(Tampilan.label("Jatuh tempo (dd/MM/yyyy):"), tempo));
            JPanel f = new JPanel(new BorderLayout(4, 4));
            f.add(atas, BorderLayout.NORTH);
            f.add(gulir, BorderLayout.CENTER);
            f.add(Tampilan.baris(
                    Tampilan.tombol("Tambah Barang", () -> {
                        String kode = Tampilan.tanya(this, "Kode barang:");
                        if (kode != null && !kode.isEmpty()) {
                            mi.addRow(new Object[]{kode, "", 1, 1, 0, ""});
                        }
                    }),
                    Tampilan.tombol("Hapus Baris", () -> {
                        if (ti.getSelectedRow() >= 0) {
                            mi.removeRow(ti.getSelectedRow());
                        }
                    }),
                    Tampilan.label("Contoh Bukti 3: faktur 24, baik 22, rusak 2, catatan \"botol penyok\".")), BorderLayout.SOUTH);

            if (JOptionPane.showConfirmDialog(this, f, "Catat Barang Masuk", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION || cmbPemasok.getSelectedIndex() < 0) {
                return;
            }
            if (ti.isEditing()) {
                ti.getCellEditor().stopCellEditing();
            }
            List<ItemTerima> item = new ArrayList<>();
            for (int r = 0; r < mi.getRowCount(); r++) {
                item.add(new ItemTerima(String.valueOf(mi.getValueAt(r, 0)).trim(), bulat(mi.getValueAt(r, 2)),
                        bulat(mi.getValueAt(r, 3)), bulat(mi.getValueAt(r, 4)), String.valueOf(mi.getValueAt(r, 5))));
            }
            long idPemasok = Tampilan.angka(pemasok.get(cmbPemasok.getSelectedIndex()).get("id"));
            int iPo = cmbPo.getSelectedIndex() - 1;
            Long idPo = iPo >= 0 && iPo < poTampil.size() ? Tampilan.angka(poTampil.get(iPo).get("id")) : null;
            LocalDate jt = utang.isSelected() ? LocalDate.parse(tempo.getText().trim(), Tampilan.FMT_TGL) : null;
            coba(() -> Tampilan.info(this, layanan.catatPenerimaan(pengguna, noFaktur.getText(), idPemasok, idPo,
                    utang.isSelected(), jt, item)));
        } catch (java.time.format.DateTimeParseException e) {
            Tampilan.info(this, "Format jatuh tempo harus dd/MM/yyyy.");
        } catch (NumberFormatException e) {
            Tampilan.info(this, "Jumlah faktur/baik/rusak harus angka bulat.");
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private static int bulat(Object o) {
        String s = o == null ? "" : o.toString().trim();
        return s.isEmpty() ? 0 : Integer.parseInt(s);
    }

    private void detail() {
        Map<String, Object> m = terpilih();
        if (m == null) {
            return;
        }
        try {
            DefaultTableModel md = Tampilan.model("Kode", "Nama", "Faktur", "Baik", "Rusak", "Catatan");
            Tampilan.isiTabel(md, layanan.detailPenerimaan(Tampilan.angka(m.get("id"))), d -> new Object[]{d.get("kode_barang"),
                d.get("nama"), d.get("jumlah_faktur"), d.get("jumlah_baik"), d.get("jumlah_rusak"), Tampilan.teks(d.get("catatan"))});
            JScrollPane g = new JScrollPane(Tampilan.tabel(md));
            g.setPreferredSize(new Dimension(560, 200));
            JOptionPane.showMessageDialog(this, g, "Faktur " + m.get("no_faktur") + " - " + Tampilan.statusVerifikasi(m.get("status_verifikasi")),
                    JOptionPane.PLAIN_MESSAGE);
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private void setujui() {
        Map<String, Object> m = terpilih();
        if (m == null) {
            return;
        }
        JComboBox<String> keputusan = new JComboBox<>();
        for (String[] k : LayananBackOffice.KEPUTUSAN_SELISIH) {
            keputusan.addItem(k[1]);
        }
        JTextField catatan = new JTextField(25);
        JPanel f = new JPanel(new GridLayout(0, 1, 4, 4));
        f.add(new JLabel("Faktur " + m.get("no_faktur") + ": baik " + m.get("baik") + ", rusak " + m.get("rusak")));
        f.add(new JLabel("Stok jual bertambah sejumlah barang baik; yang rusak masuk daftar retur pemasok."));
        f.add(Tampilan.baris(Tampilan.label("Keputusan barang rusak:"), keputusan));
        f.add(Tampilan.baris(Tampilan.label("Catatan:"), catatan));
        if (JOptionPane.showConfirmDialog(this, f, "Verifikasi Barang Masuk", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        String kode = LayananBackOffice.KEPUTUSAN_SELISIH[keputusan.getSelectedIndex()][0];
        coba(() -> layanan.setujuiPenerimaan(pengguna, Tampilan.angka(m.get("id")), kode, catatan.getText()));
    }

    private void tolak() {
        Map<String, Object> m = terpilih();
        if (m == null) {
            return;
        }
        String alasan = Tampilan.tanya(this, "Alasan menolak faktur " + m.get("no_faktur") + ":");
        if (alasan != null) {
            coba(() -> layanan.tolakPenerimaan(pengguna, Tampilan.angka(m.get("id")), alasan));
        }
    }
}
