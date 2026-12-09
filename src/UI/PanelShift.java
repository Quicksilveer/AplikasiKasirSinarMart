package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * P6: ringkasan tutup shift tiap kasir dan persetujuan pengeluaran tambahan dari laci
 * (Bukti Kejadian 5: catatan "ambil Rp5.000" perlu klarifikasi).
 *
 * @author Mikhael
 */
class PanelShift extends PanelBackOffice {
    private final DefaultTableModel modelShift = Tampilan.model("Kasir", "Buka", "Tutup", "Modal", "Tunai", "QRIS", "Transfer",
            "Seharusnya", "Uang Fisik", "Selisih", "Status", "Kas Menunggu");
    private final JTable tblShift = Tampilan.tabel(modelShift);
    private final DefaultTableModel modelKeluar = Tampilan.model("Waktu", "Nominal", "Keperluan", "Status", "Alasan Keputusan");
    private final JTable tblKeluar = Tampilan.tabel(modelKeluar);
    private List<Map<String, Object>> shift = new ArrayList<>();
    private List<Map<String, Object>> keluar = new ArrayList<>();

    PanelShift(LayananBackOffice layanan, Pengguna p) {
        super(layanan, p);
        Tampilan.warnaiBaris(tblShift, b -> Tampilan.angka(shift.get(b).get("kas_menunggu")) > 0 ? Tampilan.KUNING
                : Tampilan.angka(shift.get(b).get("selisih")) != 0 && shift.get(b).get("waktu_tutup") != null ? Tampilan.MERAH_MUDA : null);
        tblShift.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                muatPengeluaran();
            }
        });
        JPanel bawah = new JPanel(new BorderLayout(4, 4));
        bawah.add(Tampilan.baris(Tampilan.label("Pengeluaran tambahan dari laci pada shift terpilih:")), BorderLayout.NORTH);
        bawah.add(new JScrollPane(tblKeluar), BorderLayout.CENTER);
        bawah.add(Tampilan.baris(Tampilan.tombol("Setujui Pengeluaran", () -> putuskan(true)),
                Tampilan.tombol("Tolak / Perlu Klarifikasi", () -> putuskan(false)), Tampilan.tombol("Muat Ulang", this::muat)),
                BorderLayout.SOUTH);
        JScrollPane atas = new JScrollPane(tblShift);
        atas.setPreferredSize(new Dimension(800, 280));
        atas.setMinimumSize(new Dimension(200, 150));
        bawah.setPreferredSize(new Dimension(800, 200));
        bawah.setMinimumSize(new Dimension(200, 120));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, atas, bawah);
        split.setResizeWeight(0.6);
        add(split, BorderLayout.CENTER);
    }

    @Override
    void muat() {
        try {
            shift = layanan.daftarShift();
            Tampilan.isiTabel(modelShift, shift, m -> {
                long seharusnya = Tampilan.angka(m.get("seharusnya"));
                boolean tutup = m.get("waktu_tutup") != null;
                return new Object[]{m.get("kasir"), Tampilan.teks(m.get("waktu_buka")), Tampilan.teks(m.get("waktu_tutup")),
                    Tampilan.rp(m.get("modal_awal")), Tampilan.rp(m.get("tunai")), Tampilan.rp(m.get("qris")), Tampilan.rp(m.get("transfer")),
                    Tampilan.rp(seharusnya), tutup ? Tampilan.rp(m.get("uang_fisik")) : "-", tutup ? Tampilan.rp(m.get("selisih")) : "-",
                    LayananBackOffice.benar(m.get("terkunci")) ? "Terkunci" : (tutup ? "Ditutup" : "Terbuka"), m.get("kas_menunggu")};
            });
            modelKeluar.setRowCount(0);
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private void muatPengeluaran() {
        int b = tblShift.getSelectedRow();
        if (b < 0) {
            return;
        }
        try {
            keluar = layanan.pengeluaranShift(Tampilan.angka(shift.get(b).get("id")));
            Tampilan.isiTabel(modelKeluar, keluar, m -> new Object[]{Tampilan.teks(m.get("created_at")), Tampilan.rp(m.get("nominal")),
                m.get("keperluan"), m.get("status"), Tampilan.teks(m.get("alasan_keputusan"))});
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    private void putuskan(boolean setuju) {
        int b = tblKeluar.getSelectedRow();
        if (b < 0) {
            Tampilan.info(this, "Pilih shift, lalu pilih pengeluarannya.");
            return;
        }
        Map<String, Object> m = keluar.get(b);
        String alasan = Tampilan.tanya(this, (setuju ? "Setujui" : "Tolak") + " pengeluaran " + Tampilan.rp(m.get("nominal"))
                + " (\"" + m.get("keperluan") + "\")?\nTulis alasan keputusan:");
        if (alasan == null) {
            return;
        }
        int pilihShift = tblShift.getSelectedRow();
        coba(() -> layanan.putuskanPengeluaran(pengguna, Tampilan.angka(m.get("id")), setuju, alasan));
        if (pilihShift >= 0 && pilihShift < tblShift.getRowCount()) {
            tblShift.setRowSelectionInterval(pilihShift, pilihShift);
        }
    }
}
