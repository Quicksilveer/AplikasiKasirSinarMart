package Model;

/**
 *
 * @author Mikhael
 */
public class Tunai extends Pembayaran {
    public Tunai(long uangDiterima) {
        super(uangDiterima);
    }

    @Override
    public String getMetode() {
        return "Tunai";
    }

    @Override
    protected void validasi(long total) throws KasirException {
        if (nominal <= 0) {
            throw new KasirException("Masukkan jumlah uang yang diterima dari pembeli.");
        }
        if (nominal < total) {
            throw new KasirException("Uang tunai kurang " + Format.rupiah(total - nominal)
                    + ". Total belanja " + Format.rupiah(total) + ", uang diterima " + Format.rupiah(nominal) + ".");
        }
    }

    @Override
    public long getKembalian() {
        return nominal - totalTagihan;
    }
}
