package Model;

/**
 *
 * @author Mikhael
 */
public abstract class Pembayaran {
    protected long nominal;
    protected long totalTagihan;

    public Pembayaran(long nominal) {
        this.nominal = nominal;
    }

    public abstract String getMetode();

    protected abstract void validasi(long total) throws KasirException;

    public void proses(long total) throws KasirException {
        validasi(total);
        this.totalTagihan = total;
    }

    public long getKembalian() {
        return 0;
    }

    public long getNominal() {
        return nominal;
    }

    public long getTotalTagihan() {
        return totalTagihan;
    }

    public static Pembayaran buatDariData(String metode, long nominal, long total, String referensi) {
        Pembayaran p;
        if (metode.equals("Tunai")) {
            p = new Tunai(nominal);
        } else {
            p = new NonTunai(metode, true, referensi);
            p.nominal = nominal;
        }
        p.totalTagihan = total;
        return p;
    }
}
