package UI;

import Layanan.KoneksiDB;
import Layanan.LayananBackOffice;
import Layanan.Pengguna;
import Layanan.SistemKasir;
import Model.KasirException;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.io.IOException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

/**
 * Login multi-user (aturan 10): kasir, admin gudang, pemilik, dan pemasok
 * masuk dengan username & password dari tabel pengguna. Menu yang tampil sesuai peran.
 *
 * @author Mikhael
 */
public class FormLogin extends JFrame {
    private final SistemKasir sistem;
    private final LayananBackOffice layanan;
    private final JTextField txtUsername = new JTextField(16);
    private final JPasswordField txtPassword = new JPasswordField(16);

    public FormLogin(SistemKasir sistem) {
        this(sistem, new LayananBackOffice(KoneksiDB.dariFile(new File("db.properties"))));
    }

    public FormLogin(SistemKasir sistem, LayananBackOffice layanan) {
        this.sistem = sistem;
        this.layanan = layanan;
        setTitle("Login - Toko Sinar Mart");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setResizable(false);

        JPanel isi = new JPanel(new GridBagLayout());
        isi.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;

        JLabel judul = new JLabel("Toko Sinar Mart");
        judul.setFont(new Font("Segoe UI", Font.BOLD, 18));
        g.gridx = 0;
        g.gridy = 0;
        g.gridwidth = 2;
        isi.add(judul, g);
        g.gridy = 1;
        isi.add(new JLabel("Masuk sebagai kasir, admin gudang, pemilik, atau pemasok."), g);

        g.gridwidth = 1;
        g.gridy = 2;
        isi.add(new JLabel("Username"), g);
        g.gridx = 1;
        isi.add(txtUsername, g);
        g.gridx = 0;
        g.gridy = 3;
        isi.add(new JLabel("Password"), g);
        g.gridx = 1;
        isi.add(txtPassword, g);

        JButton btnMasuk = new JButton("Masuk");
        btnMasuk.addActionListener(e -> masuk());
        JButton btnKeluar = new JButton("Keluar");
        btnKeluar.addActionListener(e -> System.exit(0));
        JPanel tombol = new JPanel();
        tombol.add(btnKeluar);
        tombol.add(btnMasuk);

        getContentPane().add(isi, BorderLayout.CENTER);
        getContentPane().add(tombol, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(btnMasuk);
        pack();
        setLocationRelativeTo(null);
    }

    private void masuk() {
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());
        Pengguna p;
        try {
            p = layanan.masuk(username, password);
        } catch (KasirException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Login gagal", JOptionPane.ERROR_MESSAGE);
            txtPassword.setText("");
            txtPassword.requestFocus();
            return;
        } catch (IOException e) {
            // MySQL mati: kasir tetap bisa berjualan offline (transaksi dikirim saat online lagi)
            int pilih = JOptionPane.showConfirmDialog(this, e.getMessage()
                    + "\n\nLogin butuh database. Masuk mode OFFLINE khusus kasir?\n(Menu admin gudang, pemilik, dan pemasok tidak tersedia saat offline.)",
                    "Server tidak terhubung", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (pilih == JOptionPane.YES_OPTION) {
                new FormBukaShift(sistem).setVisible(true);
                dispose();
            }
            return;
        }
        if (p.isKasir()) {
            new FormBukaShift(sistem, p.getNama()).setVisible(true);
        } else {
            new FormBackOffice(sistem, layanan, p).setVisible(true);
        }
        dispose();
    }
}
