package Model;

import java.util.Locale;

/**
 *
 * @author Mikhael
 */
public class Format {
    public static String angka(long nilai) {
        return String.format(Locale.US, "%,d", nilai).replace(',', '.');
    }

    public static String rupiah(long nilai) {
        return "Rp" + angka(nilai);
    }

    public static long bacaAngka(String teks) {
        String bersih = teks.replaceAll("[^0-9]", "");
        if (bersih.isEmpty()) {
            return 0;
        }
        return Long.parseLong(bersih);
    }
}
