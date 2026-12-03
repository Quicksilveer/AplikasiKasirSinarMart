package Model;

/**
 *
 * @author Mikhael
 */
public class Barang {
    private final String kode;
    private String nama;
    private String kategori;
    private String satuan;
    private long hargaBeli;
    private long hargaJual;
    private int stok;
    private int stokMinimum;
    private boolean aktif = true;

    public Barang(String kode, String nama, String kategori, String satuan,
            long hargaBeli, long hargaJual, int stok, int stokMinimum) {
        this.kode = kode;
        this.nama = nama;
        this.kategori = kategori;
        this.satuan = satuan;
        this.hargaBeli = hargaBeli;
        this.hargaJual = hargaJual;
        this.stok = stok;
        this.stokMinimum = stokMinimum;
    }

    public boolean stokCukup(int jumlah) {
        return jumlah > 0 && jumlah <= stok;
    }

    public void kurangiStok(int jumlah) throws KasirException {
        if (!stokCukup(jumlah)) {
            throw new KasirException("Stok " + nama + " tidak cukup. Diminta " + jumlah + ", sisa " + stok + ".");
        }
        stok -= jumlah;
    }

    public void tambahStok(int jumlah) {
        if (jumlah > 0) {
            stok += jumlah;
        }
    }

    public boolean stokMenipis() {
        return stok < stokMinimum;
    }

    public void setHargaJual(long hargaBaru, boolean disetujuiPemilik) throws KasirException {
        if (hargaBaru <= 0) {
            throw new KasirException("Harga jual harus lebih dari 0.");
        }
        if (hargaBaru < hargaBeli && !disetujuiPemilik) {
            throw new KasirException("Harga jual " + nama + " lebih rendah dari harga beli, perlu persetujuan pemilik.");
        }
        hargaJual = hargaBaru;
    }

    public String getKode() {
        return kode;
    }

    public String getNama() {
        return nama;
    }

    public String getKategori() {
        return kategori;
    }

    public String getSatuan() {
        return satuan;
    }

    public long getHargaBeli() {
        return hargaBeli;
    }

    public long getHargaJual() {
        return hargaJual;
    }

    public int getStok() {
        return stok;
    }

    public int getStokMinimum() {
        return stokMinimum;
    }

    public boolean isAktif() {
        return aktif;
    }

    public void setAktif(boolean aktif) {
        this.aktif = aktif;
    }

    // data terbaru dari database (harga bisa diubah pemilik, stok berkurang dari kasir lain)
    public void perbaruiDariServer(String nama, long hargaBeli, long hargaJual, int stok, int stokMinimum, boolean aktif) {
        this.nama = nama;
        this.hargaBeli = hargaBeli;
        this.hargaJual = hargaJual;
        this.stok = stok;
        this.stokMinimum = stokMinimum;
        this.aktif = aktif;
    }

    @Override
    public String toString() {
        return nama;
    }
}
