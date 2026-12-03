package Model;

/**
 *
 * @author Mikhael
 */
public class DetailTransaksi {
    private Barang barang;
    private final String kodeBarang;
    private final String namaBarang;
    private final long harga;
    private int jumlah;

    public DetailTransaksi(Barang barang, int jumlah) {
        this.barang = barang;
        this.kodeBarang = barang.getKode();
        this.namaBarang = barang.getNama();
        this.harga = barang.getHargaJual();
        this.jumlah = jumlah;
    }

    public DetailTransaksi(String kodeBarang, String namaBarang, long harga, int jumlah) {
        this.kodeBarang = kodeBarang;
        this.namaBarang = namaBarang;
        this.harga = harga;
        this.jumlah = jumlah;
    }

    public long getSubtotal() {
        return harga * jumlah;
    }

    public Barang getBarang() {
        return barang;
    }

    public String getKodeBarang() {
        return kodeBarang;
    }

    public String getNamaBarang() {
        return namaBarang;
    }

    public long getHarga() {
        return harga;
    }

    public int getJumlah() {
        return jumlah;
    }

    void setJumlah(int jumlah) {
        this.jumlah = jumlah;
    }
}
