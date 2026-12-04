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

    /**
     * Membaca nominal rupiah bulat. Titik ribuan, spasi, dan awalan "Rp" boleh ada;
     * tanda minus, koma desimal, atau huruf lain ditolak dengan NumberFormatException
     * agar "-5000" tidak diam-diam terbaca 5000 dan "12,5" tidak terbaca 125.
     */
    public static long bacaAngka(String teks) {
        String bersih = teks.trim().replaceFirst("(?i)^rp", "").replaceAll("[.\\s]", "");
        if (bersih.isEmpty()) {
            return 0;
        }
        if (!bersih.matches("[0-9]+")) {
            throw new NumberFormatException("Masukkan angka bulat positif, contoh 150.000.");
        }
        return Long.parseLong(bersih);
    }
}
