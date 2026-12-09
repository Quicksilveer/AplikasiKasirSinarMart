package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import Model.Format;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * P1 Pengelolaan data barang & harga. Admin gudang: tambah barang (barcode unik), ubah data,
 * nonaktifkan. Pemilik: juga menetapkan harga jual & stok minimum (aturan 1 & 8).
 *
 * @author Mikhael
 */
class PanelBarang extends PanelBackOffice {
    private final DefaultTableModel model = Tampilan.model("Kode/Barcode", "Nama", "Kategori", "Satuan", "Harga Beli",
            "Harga Jual", "Stok", "Stok Min", "Status");
    private final JTable tabel = Tampilan.tabel(model);
    private final JTextField txtCari = new JTextField(18);
    private final JCheckBox chkNonaktif = new JCheckBox("Tampilkan barang nonaktif");
    private List<Map<String, Object>> data = new ArrayList<>();

    PanelBarang(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        txtCari.addActionListener(e -> muat());
        chkNonaktif.addActionListener(e -> muat());
        add(Tampilan.baris(Tampilan.label("Cari kode/nama:"), txtCari, Tampilan.tombol("Cari", this::muat), chkNonaktif),
                BorderLayout.NORTH);
        Tampilan.warnaiBaris(tabel, baris -> {
            Map<String, Object> m = data.get(baris);
            if (!LayananBackOffice.benar(m.get("aktif"))) {
                return java.awt.Color.LIGHT_GRAY;
            }
            return Tampilan.angka(m.get("stok")) <= Tampilan.angka(m.get("stok_minimum")) ? Tampilan.MERAH_MUDA : null;
        });
        add(new JScrollPane(tabel), BorderLayout.CENTER);
        add(Tampilan.baris(
                Tampilan.tombol("Tambah Barang", this::tambah),
                Tampilan.tombol(p.isPemilik() ? "Ubah Data / Harga Jual" : "Ubah Data Barang", this::ubah),
                Tampilan.tombol("Nonaktifkan / Aktifkan", this::ubahStatus),
                Tampilan.label(p.isPemilik() ? "" : "  Harga jual & stok minimum hanya bisa diatur pemilik.")),
                BorderLayout.SOUTH);
    }

    @Override
    void muat() {
        try {
            data = layanan.daftarBarang(txtCari.getText(), chkNonaktif.isSelected());
            Tampilan.isiTabel(model, data, m -> new Object[]{m.get("kode"), m.get("nama"), m.get("kategori"), m.get("satuan"),
                Tampilan.rp(m.get("harga_beli")), Tampilan.rp(m.get("harga_jual")), m.get("stok"), m.get("stok_minimum"),
                LayananBackOffice.benar(m.get("aktif")) ? "Aktif" : "Nonaktif"});
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private Map<String, Object> terpilih() {
        int b = tabel.getSelectedRow();
        if (b < 0) {
            Tampilan.info(this, "Pilih barang di tabel dulu.");
            return null;
        }
        return data.get(b);
    }

    private void tambah() {
        form(null);
    }

    private void ubah() {
        Map<String, Object> m = terpilih();
        if (m != null) {
            form(m);
        }
    }

    /** Form tambah/ubah barang. m == null berarti tambah. */
    private void form(Map<String, Object> m) {
        boolean baru = m == null;
        JTextField kode = new JTextField(baru ? "" : Tampilan.teks(m.get("kode")));
        kode.setEditable(baru);
        JTextField nama = new JTextField(baru ? "" : Tampilan.teks(m.get("nama")));
        JTextField kategori = new JTextField(baru ? "" : Tampilan.teks(m.get("kategori")));
        JTextField satuan = new JTextField(baru ? "Pcs" : Tampilan.teks(m.get("satuan")));
        JTextField beli = new JTextField(baru ? "" : Format.angka(Tampilan.angka(m.get("harga_beli"))));
        JTextField jual = new JTextField(baru ? "" : Format.angka(Tampilan.angka(m.get("harga_jual"))));
        JTextField stokMin = new JTextField(baru ? "0" : Tampilan.teks(m.get("stok_minimum")));
        JTextField stokAwal = new JTextField("0");
        JTextField alasan = new JTextField();
        JCheckBox izin = new JCheckBox("Izinkan harga jual di bawah harga beli (otorisasi pemilik)",
                !baru && LayananBackOffice.benar(m.get("harga_di_bawah_beli_disetujui")));

        JPanel f = new JPanel(new GridLayout(0, 2, 6, 4));
        f.add(new JLabel("Kode barcode")); f.add(kode);
        f.add(new JLabel("Nama barang")); f.add(nama);
        f.add(new JLabel("Kategori")); f.add(kategori);
        f.add(new JLabel("Satuan")); f.add(satuan);
        f.add(new JLabel("Harga beli (Rp)")); f.add(beli);
        if (pengguna.isPemilik()) {
            f.add(new JLabel("Harga jual (Rp)")); f.add(jual);
            f.add(new JLabel("Stok minimum")); f.add(stokMin);
            f.add(new JLabel("")); f.add(izin);
        }
        if (baru) {
            f.add(new JLabel("Stok awal")); f.add(stokAwal);
        } else {
            f.add(new JLabel("Alasan perubahan")); f.add(alasan);
        }
        // Form dibuka lagi dengan isian yang sama bila ada kesalahan, supaya tidak perlu mengetik ulang.
        while (true) {
            if (JOptionPane.showConfirmDialog(this, f, baru ? "Tambah Barang" : "Ubah Barang " + m.get("kode"),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                return;
            }
            try {
                long hb = Format.bacaAngka(beli.getText());
                Long hj = pengguna.isPemilik() && !jual.getText().trim().isEmpty() ? Format.bacaAngka(jual.getText()) : null;
                Integer sm = pengguna.isPemilik() ? Integer.valueOf(stokMin.getText().trim()) : null;
                if (baru) {
                    layanan.tambahBarang(pengguna, kode.getText(), nama.getText(), kategori.getText(), satuan.getText(), hb, hj, sm,
                            izin.isSelected(), Integer.parseInt(stokAwal.getText().trim()));
                    Tampilan.info(this, "Barang " + kode.getText().trim() + " tersimpan.");
                } else {
                    layanan.ubahBarang(pengguna, (String) m.get("kode"), nama.getText(), kategori.getText(), satuan.getText(), hb, hj, sm,
                            izin.isSelected(), alasan.getText().trim().isEmpty() ? null : alasan.getText().trim());
                    Tampilan.info(this, "Perubahan tersimpan. Harga baru hanya berlaku untuk transaksi berikutnya;\n"
                            + "riwayat transaksi lama tetap memakai harga saat itu.");
                }
                muat();
                return;
            } catch (NumberFormatException e) {
                Tampilan.gagal(this, new Model.KasirException("Harga, stok minimum, dan stok awal harus angka bulat positif."));
            } catch (Exception e) {
                Tampilan.gagal(this, e);
            }
        }
    }

    private void ubahStatus() {
        Map<String, Object> m = terpilih();
        if (m == null) {
            return;
        }
        boolean aktifSekarang = LayananBackOffice.benar(m.get("aktif"));
        String alasan = Tampilan.tanya(this, (aktifSekarang ? "Nonaktifkan" : "Aktifkan kembali") + " barang " + m.get("nama")
                + "?\nTulis alasannya (mis. barang diskontinu):");
        if (alasan == null) {
            return;
        }
        coba(() -> layanan.ubahStatusBarang(pengguna, (String) m.get("kode"), !aktifSekarang, alasan));
    }
}
