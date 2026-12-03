package Model;

/**
 *
 * @author Mikhael
 */
public class NonTunai extends Pembayaran {
    private final String metode;
    private final boolean buktiDiterima;

    public NonTunai(String metode, boolean buktiDiterima) {
        super(0);
        this.metode = metode;
        this.buktiDiterima = buktiDiterima;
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
        nominal = total;
    }
}
