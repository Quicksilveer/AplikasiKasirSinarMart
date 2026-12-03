package aplikasikasir.layanan;

import Layanan.LayananServer;
import Layanan.LayananServerFile;
import Layanan.PenyimpananLokal;
import Layanan.AntreanKirim;
import Model.Barang;
import Model.KasirException;
import Model.PenomoranTransaksi;
import Model.Transaksi;
import Model.Tunai;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 *
 * @author Mikhael
 */
public class KirimUlangTest {
    private File folder;
    private PenyimpananLokal lokal;
    private LayananServer server;
    private AntreanKirim antrean;
    private PenomoranTransaksi penomoran;

    @Before
    public void setUp() throws IOException {
        folder = Files.createTempDirectory("kasir-test").toFile();
        lokal = new PenyimpananLokal(folder);
        server = new LayananServerFile(new File(folder, "server.json"));
        antrean = new AntreanKirim(lokal, server);
        penomoran = new PenomoranTransaksi(null);
    }

    private Transaksi transaksiLunas() throws KasirException {
        Barang beras = new Barang("B01", "Beras 5 kg", "Sembako", "karung", 62000, 68000, 10, 2);
        Transaksi t = new Transaksi("Rina", "SH-1");
        t.tambahBarang(beras, 2);
        t.bayar(new Tunai(150000), penomoran);
        return t;
    }

    @Test
    public void offlineMasukAntreanLaluTerkirimSaatOnline() throws Exception {
        server.setOnline(false);
        Transaksi t = transaksiLunas();
        antrean.masukkan(t);

        assertEquals(0, antrean.kirimSemua());
        assertEquals(Transaksi.MENUNGGU_KIRIM, t.getStatusKirim());
        assertEquals(1, antrean.getJumlahMenunggu());
        assertEquals(0, server.getJumlahTransaksi());

        server.setOnline(true);
        assertEquals(1, antrean.kirimSemua());
        assertEquals(Transaksi.TERKIRIM, t.getStatusKirim());
        assertEquals(1, server.getJumlahTransaksi());
    }

    @Test
    public void responsHilangLaluKirimUlangTidakDobel() throws Exception {
        Transaksi t = transaksiLunas();
        antrean.masukkan(t);

        server.setHilangkanResponBerikutnya(true);
        assertEquals(0, antrean.kirimSemua());
        assertEquals(Transaksi.MENUNGGU_KIRIM, t.getStatusKirim());
        assertEquals(1, server.getJumlahTransaksi());

        assertEquals(1, antrean.kirimSemua());
        assertEquals(Transaksi.TERKIRIM, t.getStatusKirim());
        assertEquals(1, server.getJumlahTransaksi());
    }

    @Test
    public void kirimanDenganKunciSamaDiabaikanServer() throws Exception {
        Transaksi t = transaksiLunas();
        Map<String, Object> data = PenyimpananLokal.transaksiKeMap(t);
        assertEquals(LayananServer.DITERIMA, server.terimaTransaksi(data));
        assertEquals(LayananServer.SUDAH_ADA, server.terimaTransaksi(data));
        assertEquals(LayananServer.SUDAH_ADA, server.terimaTransaksi(data));
        assertEquals(1, server.getJumlahTransaksi());
    }

    @Test
    public void antreanTetapAdaSetelahAplikasiDibukaUlang() throws Exception {
        server.setOnline(false);
        Transaksi t = transaksiLunas();
        antrean.masukkan(t);

        PenyimpananLokal lokalBaru = new PenyimpananLokal(folder);
        assertEquals(1, lokalBaru.getMenungguKirim().size());
        Transaksi dibaca = lokalBaru.getMenungguKirim().get(0);
        assertEquals(t.getKunci(), dibaca.getKunci());
        assertEquals(t.getNomor(), dibaca.getNomor());
        assertEquals(t.getTotal(), dibaca.getTotal());
        assertEquals(t.getPembayaran().getKembalian(), dibaca.getPembayaran().getKembalian());
    }

    @Test
    public void serverIngatKunciSetelahRestart() throws Exception {
        Transaksi t = transaksiLunas();
        server.terimaTransaksi(PenyimpananLokal.transaksiKeMap(t));

        LayananServer serverBaru = new LayananServerFile(new File(folder, "server.json"));
        assertTrue(serverBaru.sudahAda(t.getKunci()));
        assertEquals(LayananServer.SUDAH_ADA, serverBaru.terimaTransaksi(PenyimpananLokal.transaksiKeMap(t)));
        assertEquals(1, serverBaru.getJumlahTransaksi());
    }
}
