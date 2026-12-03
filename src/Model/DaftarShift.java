package Model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Mikhael
 */
public class DaftarShift {
    private final List<Shift> semuaShift = new ArrayList<>();

    public DaftarShift() {
    }

    public DaftarShift(List<Shift> dariFile) {
        semuaShift.addAll(dariFile);
    }

    public Shift cariShiftTerbuka(String kasir) {
        for (Shift s : semuaShift) {
            if (!s.isTerkunci() && s.getKasir().equalsIgnoreCase(kasir.trim())) {
                return s;
            }
        }
        return null;
    }

    public Shift bukaShift(String kasir, long modalAwal) throws KasirException {
        if (kasir == null || kasir.trim().isEmpty()) {
            throw new KasirException("Nama kasir harus diisi.");
        }
        if (modalAwal < 0) {
            throw new KasirException("Modal awal tidak boleh minus.");
        }
        Shift lama = cariShiftTerbuka(kasir);
        if (lama != null) {
            String jam = lama.getWaktuBuka().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
            throw new KasirException("Kasir " + lama.getKasir() + " masih punya shift terbuka sejak " + jam
                    + ". Tutup shift itu dulu sebelum membuka shift baru.");
        }
        LocalDateTime sekarang = LocalDateTime.now();
        String id = "SH-" + sekarang.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + "-" + kasir.trim();
        Shift baru = new Shift(id, kasir.trim(), modalAwal, sekarang);
        semuaShift.add(baru);
        return baru;
    }

    public Shift cari(String id) {
        for (Shift s : semuaShift) {
            if (s.getId().equals(id)) {
                return s;
            }
        }
        return null;
    }

    // dipakai untuk shift yang ternyata masih terbuka di database
    public void tambah(Shift s) {
        if (cari(s.getId()) == null) {
            semuaShift.add(s);
        }
    }

    // membatalkan shift yang baru dibuka karena ditolak server
    public void batalkan(Shift s) {
        semuaShift.remove(s);
    }

    public List<Shift> getSemuaShift() {
        return semuaShift;
    }
}
