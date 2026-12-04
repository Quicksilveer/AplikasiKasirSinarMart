package Layanan;

/**
 * Akun yang sedang login (tabel pengguna). Peran menentukan menu yang tampil (aturan 10).
 *
 * @author Mikhael
 */
public class Pengguna {
    public static final String KASIR = "kasir";
    public static final String ADMIN_GUDANG = "admin_gudang";
    public static final String PEMILIK = "pemilik";
    public static final String PEMASOK = "pemasok";

    private final long id;
    private final String nama;
    private final String username;
    private final String peran;
    private final Long pemasokId;
    private final String namaPemasok;

    public Pengguna(long id, String nama, String username, String peran, Long pemasokId, String namaPemasok) {
        this.id = id;
        this.nama = nama;
        this.username = username;
        this.peran = peran;
        this.pemasokId = pemasokId;
        this.namaPemasok = namaPemasok;
    }

    public long getId() {
        return id;
    }

    public String getNama() {
        return nama;
    }

    public String getUsername() {
        return username;
    }

    public String getPeran() {
        return peran;
    }

    public Long getPemasokId() {
        return pemasokId;
    }

    public String getNamaPemasok() {
        return namaPemasok;
    }

    public boolean isPemilik() {
        return PEMILIK.equals(peran);
    }

    public boolean isAdminGudang() {
        return ADMIN_GUDANG.equals(peran);
    }

    public boolean isKasir() {
        return KASIR.equals(peran);
    }

    public boolean isPemasok() {
        return PEMASOK.equals(peran);
    }

    public String getLabelPeran() {
        switch (peran) {
            case PEMILIK:
                return "Pemilik";
            case ADMIN_GUDANG:
                return "Admin Gudang";
            case PEMASOK:
                return "Pemasok";
            default:
                return "Kasir";
        }
    }
}
