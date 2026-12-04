package aplikasikasir.model;

import Model.Shift;
import Model.Tunai;
import Model.Transaksi;
import Model.KasirException;
import Model.DaftarShift;
import Model.NonTunai;
import Model.Struk;
import Model.Barang;
import Model.PenomoranTransaksi;
import java.time.LocalDate;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 *
 * @author Mikhael
 */
public class TransaksiTest {
    private Barang beras;
    private Barang minyak;
    private Barang teh;
    private PenomoranTransaksi penomoran;

    @Before
    public void setUp() {
        beras = new Barang("B01", "Beras 5 kg", "Sembako", "karung", 62000, 68000, 10, 2);
        minyak = new Barang("B02", "Minyak 1 L", "Sembako", "botol", 15500, 18000, 10, 2);
        teh = new Barang("B03", "Teh Botol", "Minuman", "botol", 3800, 5000, 10, 2);
        penomoran = new PenomoranTransaksi(null);
    }

    private Transaksi transaksiContoh() throws KasirException {
        Transaksi t = new Transaksi("Rina", "SH-1");
        t.tambahBarang(beras, 1);
        t.tambahBarang(minyak, 2);
        t.tambahBarang(teh, 3);
        return t;
    }

    @Test
    public void hitungSesuaiContohStruk() throws KasirException {
        Transaksi t = transaksiContoh();
        assertEquals(119000, t.getSubtotal());
        assertEquals(5950, t.getDiskon());
        assertEquals(113050, t.getTotal());

        Tunai tunai = new Tunai(120000);
        t.bayar(tunai, penomoran);
        assertEquals(6950, tunai.getKembalian());
    }

    @Test
    public void tepat100RibuTidakDapatDiskon() throws KasirException {
        Barang b = new Barang("X", "Paket", "Lain", "pcs", 50000, 50000, 5, 1);
        Transaksi t = new Transaksi("Rina", "SH-1");
        t.tambahBarang(b, 2);
        assertEquals(100000, t.getSubtotal());
        assertEquals(0, t.getDiskon());
        assertEquals(100000, t.getTotal());
    }

    @Test
    public void lebihSedikitDari100RibuDapatDiskon() throws KasirException {
        Barang b = new Barang("X", "Paket", "Lain", "pcs", 100, 100001, 5, 1);
        Transaksi t = new Transaksi("Rina", "SH-1");
        t.tambahBarang(b, 1);
        assertEquals(5000, t.getDiskon());
    }

    @Test(expected = KasirException.class)
    public void stokTidakCukupDitolak() throws KasirException {
        Transaksi t = new Transaksi("Rina", "SH-1");
        t.tambahBarang(beras, 11);
    }

    @Test
    public void stokDikurangiSetelahLunas() throws KasirException {
        Transaksi t = transaksiContoh();
        t.bayar(new Tunai(120000), penomoran);
        assertEquals(9, beras.getStok());
        assertEquals(8, minyak.getStok());
        assertEquals(7, teh.getStok());
    }

    @Test
    public void uangTunaiKurangDitolakDanStokTidakBerubah() throws KasirException {
        Transaksi t = transaksiContoh();
        try {
            t.bayar(new Tunai(100000), penomoran);
            fail("harusnya ditolak");
        } catch (KasirException e) {
            assertTrue(e.getMessage().contains("kurang"));
        }
        assertFalse(t.isLunas());
        assertEquals(10, beras.getStok());
    }

    @Test
    public void nonTunaiBelumAdaBuktiDitolak() throws KasirException {
        Transaksi t = transaksiContoh();
        try {
            t.bayar(new NonTunai("QRIS", false, "QRIS-REF-1"), penomoran);
            fail("harusnya ditolak");
        } catch (KasirException e) {
            assertFalse(t.isLunas());
        }
        try {
            t.bayar(new NonTunai("QRIS", true, " "), penomoran);
            fail("tanpa nomor referensi harusnya ditolak");
        } catch (KasirException e) {
            assertFalse(t.isLunas());
        }
        t.bayar(new NonTunai("QRIS", true, "QRIS-REF-882914"), penomoran);
        assertTrue(t.isLunas());
        assertEquals("QRIS-REF-882914", ((NonTunai) t.getPembayaran()).getReferensi());
    }

    @Test
    public void transaksiLunasTidakBisaDiubahAtauDihapus() throws KasirException {
        Transaksi t = transaksiContoh();
        t.bayar(new Tunai(120000), penomoran);
        try {
            t.tambahBarang(teh, 1);
            fail();
        } catch (KasirException e) { }
        try {
            t.ubahJumlah(0, 5);
            fail();
        } catch (KasirException e) { }
        try {
            t.hapus();
            fail();
        } catch (KasirException e) { }
        assertEquals(3, t.getDaftarItem().size());
    }

    @Test
    public void nomorTransaksiBerurutan() {
        LocalDate tgl = LocalDate.of(2026, 12, 5);
        assertEquals("TRX-20261205-0001", penomoran.nomorBerikutnya(tgl));
        assertEquals("TRX-20261205-0002", penomoran.nomorBerikutnya(tgl));
        assertEquals("TRX-20261206-0001", penomoran.nomorBerikutnya(tgl.plusDays(1)));
    }

    @Test
    public void kunciUnikTidakBerubahSetelahBayar() throws KasirException {
        Transaksi t = transaksiContoh();
        String kunci = t.getKunci();
        t.bayar(new Tunai(120000), penomoran);
        assertEquals(kunci, t.getKunci());
        assertNotEquals(kunci, new Transaksi("Rina", "SH-1").getKunci());
    }

    @Test
    public void shiftKeduaKasirSamaDitolak() throws KasirException {
        DaftarShift daftar = new DaftarShift();
        Shift s = daftar.bukaShift("Rina", 200000);
        try {
            daftar.bukaShift("rina", 100000);
            fail("shift kedua harusnya ditolak");
        } catch (KasirException e) {
            assertTrue(e.getMessage().contains("masih punya shift terbuka"));
        }
        assertNotNull(daftar.bukaShift("Budi", 200000));
        s.tutup(200000);
        assertNotNull(daftar.bukaShift("Rina", 200000));
    }

    @Test
    public void selisihTutupShift() throws KasirException {
        Shift s = new Shift("SH-1", "Rina", 200000, java.time.LocalDateTime.now());
        Transaksi t = transaksiContoh();
        t.bayar(new Tunai(120000), penomoran);
        s.catatTransaksi(t);
        assertEquals(313050, s.getUangSeharusnya());

        s.tutup(308050);
        assertEquals(-5000, s.getSelisih());
        assertTrue(s.isTerkunci());
        try {
            s.tutup(313050);
            fail("shift terkunci tidak bisa ditutup ulang");
        } catch (KasirException e) { }
    }

    @Test
    public void strukSamaDenganContohSoal() throws KasirException {
        Transaksi t = transaksiContoh();
        t.bayar(new Tunai(120000), penomoran);
        String teks = new Struk(t).buatTeks(false);

        assertTrue(teks.contains("Beras 5 kg      1 x 68.000  68.000\n"));
        assertTrue(teks.contains("Minyak 1 L      2 x 18.000  36.000\n"));
        assertTrue(teks.contains("Teh Botol       3 x  5.000  15.000\n"));
        assertTrue(teks.contains("Subtotal                   119.000\n"));
        assertTrue(teks.contains("Diskon 5%                   -5.950\n"));
        assertTrue(teks.contains("TOTAL                      113.050\n"));
        assertTrue(teks.contains("Tunai                      120.000\n"));
        assertTrue(teks.contains("Kembali                      6.950\n"));
    }
}
