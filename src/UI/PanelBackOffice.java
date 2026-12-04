package UI;

import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JPanel;

/**
 * Dasar semua tab back office. muat() dipanggil setiap tab dibuka supaya datanya terbaru.
 *
 * @author Mikhael
 */
abstract class PanelBackOffice extends JPanel {
    protected final LayananBackOffice layanan;
    protected final Pengguna pengguna;

    PanelBackOffice(LayananBackOffice layanan, Pengguna pengguna) {
        super(new BorderLayout(6, 6));
        this.layanan = layanan;
        this.pengguna = pengguna;
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
    }

    abstract void muat();

    /** Jalankan aksi; kalau gagal tampilkan pesannya, kalau berhasil muat ulang data. */
    protected void coba(Aksi aksi) {
        try {
            aksi.jalankan();
            muat();
        } catch (Exception e) {
            Tampilan.gagal(this, e);
        }
    }

    interface Aksi {
        void jalankan() throws Exception;
    }
}
