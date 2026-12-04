package Model;

/**
 *
 * @author Mikhael
 */
public class NonTunai extends Pembayaran {
    private final String metode;
    private final boolean buktiDiterima;
    private final String referensi;

    public NonTunai(String metode, boolean buktiDiterima, String referensi) {
        super(0);
        this.metode = metode;
        this.buktiDiterima = buktiDiterima;
        this.referensi = referensi == null ? "" : referensi.trim();
    }

    public String getReferensi() {
        return referensi;
    }

    @Override
    public String getMetode() {
        return metode;
    }

    @Override
    protected void validasi(long total) throws KasirException {
        if (!buktiDiterima) {
            throw new KasirException("Pembayaran " + metode + " belum lunas. Tunggu bukti pembayaran lalu centang status lunas.");
        }
        if (referensi.isEmpty()) {
            throw new KasirException("Nomor referensi " + metode + " wajib diisi (lihat bukti bayar pembeli).");
        }
        nominal = total;
    }
}
