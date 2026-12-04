package aplikasikasir.model;

import Model.Format;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Input nominal uang: titik ribuan dan "Rp" boleh, minus dan desimal ditolak.
 *
 * @author Mikhael
 */
public class FormatTest {

    @Test
    public void bacaAngkaMenerimaTitikRibuanDanAwalanRp() {
        assertEquals(150000, Format.bacaAngka("150.000"));
        assertEquals(150000, Format.bacaAngka(" Rp150.000 "));
        assertEquals(0, Format.bacaAngka(""));
    }

    @Test(expected = NumberFormatException.class)
    public void bacaAngkaMenolakMinus() {
        Format.bacaAngka("-5000");
    }

    @Test(expected = NumberFormatException.class)
    public void bacaAngkaMenolakKomaDesimal() {
        Format.bacaAngka("12,5");
    }

    @Test(expected = NumberFormatException.class)
    public void bacaAngkaMenolakHuruf() {
        Format.bacaAngka("5rb");
    }
}
