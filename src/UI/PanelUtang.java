package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * P2e: daftar utang dagang ke pemasok beserta jatuh tempo; pelunasan tercatat di jejak perubahan.
 *
 * @author Mikhael
 */
class PanelUtang extends PanelBackOffice {
    private final DefaultTableModel model = Tampilan.model("Pemasok", "No Faktur", "Tanggal", "Jatuh Tempo", "Nilai", "Verifikasi", "Status");
    private final JTable tabel = Tampilan.tabel(model);
    private List<Map<String, Object>> data = new ArrayList<>();

    PanelUtang(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        Tampilan.warnaiBaris(tabel, b -> {
            Map<String, Object> m = data.get(b);
            if (m.get("dibayar_pada") != null) {
                return null;
            }
            Object jt = m.get("jatuh_tempo");
            return jt instanceof LocalDate && !((LocalDate) jt).isAfter(LocalDate.now()) ? Tampilan.MERAH_MUDA : Tampilan.KUNING;
        });
        add(new JScrollPane(tabel), BorderLayout.CENTER);
        add(Tampilan.baris(Tampilan.tombol("Tandai Lunas", this::lunasi), Tampilan.tombol("Muat Ulang", this::muat),
                Tampilan.label("  Kuning = belum lunas, merah = sudah jatuh tempo.")), BorderLayout.SOUTH);
    }

    @Override
    void muat() {
        try {
            data = layanan.daftarUtang(null);
            Tampilan.isiTabel(model, data, m -> new Object[]{m.get("pemasok"), m.get("no_faktur"), Tampilan.teks(m.get("tanggal")),
                Tampilan.teks(m.get("jatuh_tempo")), Tampilan.rp(m.get("nilai")), Tampilan.statusVerifikasi(m.get("status_verifikasi")),
                m.get("dibayar_pada") == null ? "Belum lunas" : "Lunas " + Tampilan.teks(m.get("dibayar_pada"))});
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private void lunasi() {
        int b = tabel.getSelectedRow();
        if (b < 0) {
            Tampilan.info(this, "Pilih utang di tabel dulu.");
            return;
        }
        Map<String, Object> m = data.get(b);
        if (m.get("dibayar_pada") != null) {
            Tampilan.info(this, "Utang faktur " + m.get("no_faktur") + " sudah lunas.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Tandai utang faktur " + m.get("no_faktur") + " (" + Tampilan.rp(m.get("nilai"))
                + ") sebagai LUNAS?", "Pelunasan Utang", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            coba(() -> layanan.lunasiUtang(pengguna, Tampilan.angka(m.get("id"))));
        }
    }
}
