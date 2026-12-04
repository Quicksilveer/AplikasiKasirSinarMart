package Model;

/**
 * Pengeluaran tambahan dari laci kasir yang dicatat di akhir tutup shift
 * (misalnya beli plastik). Statusnya menunggu persetujuan pemilik.
 *
 * @author Mikhael
 */
public class PengeluaranKas {
    private final long nominal;
    private final String keperluan;

    public PengeluaranKas(long nominal, String keperluan) throws KasirException {
        if (nominal <= 0) {
            throw new KasirException("Nominal pengeluaran harus lebih dari 0.");
        }
        if (keperluan == null || keperluan.trim().isEmpty()) {
            throw new KasirException("Tulis keperluan pengeluaran (untuk apa, siapa yang mengizinkan).");
        }
        this.nominal = nominal;
        this.keperluan = keperluan.trim();
    }

    /**
     * Catatan yang terlalu singkat (contoh: "ambil Rp5.000") tidak menjelaskan waktu,
     * tujuan, dan persetujuan, jadi ditandai perlu klarifikasi pemilik.
     */
    public boolean isPerluKlarifikasi() {
        return keperluan.length() < 15 || keperluan.toLowerCase().matches("^(ambil|pinjam|keluar)\\b.*") && keperluan.length() < 25;
    }

    public long getNominal() {
        return nominal;
    }

    public String getKeperluan() {
        return keperluan;
    }
}
