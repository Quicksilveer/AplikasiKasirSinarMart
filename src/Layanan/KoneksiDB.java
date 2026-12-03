package Layanan;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Membuka koneksi ke MySQL XAMPP. Pengaturan dibaca dari db.properties
 * (di folder project), kalau tidak ada pakai bawaan XAMPP: root tanpa password.
 *
 * @author Mikhael
 */
public class KoneksiDB {
    private final String url;
    private final String user;
    private final String password;

    public KoneksiDB(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static KoneksiDB dariFile(File berkas) {
        Properties p = new Properties();
        if (berkas.exists()) {
            try (FileReader r = new FileReader(berkas)) {
                p.load(r);
            } catch (IOException e) {
                System.out.println("db.properties tidak bisa dibaca, pakai pengaturan bawaan: " + e.getMessage());
            }
        }
        return new KoneksiDB(
                p.getProperty("db.url", "jdbc:mysql://localhost:3306/sinar_mart?connectTimeout=3000&socketTimeout=5000"),
                p.getProperty("db.user", "root"),
                p.getProperty("db.password", ""));
    }

    public Connection buka() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public String getUrl() {
        return url;
    }
}
