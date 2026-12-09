package UI;

import aplikasikasir.AplikasiKasir;
import Layanan.LayananServer;
import Layanan.SistemKasir;
import Model.Barang;
import Model.DetailTransaksi;
import Model.Format;
import Model.KasirException;
import Model.NonTunai;
import Model.PengeluaranKas;
import Model.Pembayaran;
import Model.Shift;
import Model.Transaksi;
import Model.Tunai;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 *
 * @author Mikhael
 */
public class FormKasir extends javax.swing.JFrame {

    private static final DateTimeFormatter FMT_JAM = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Color HIJAU = new Color(30, 130, 60);
    private static final Color MERAH = new Color(190, 30, 30);

    private final SistemKasir sistem;
    private final Shift shift;
    private Transaksi transaksi;
    private DefaultTableModel modelKeranjang;
    private DefaultTableModel modelRiwayat;
    private List<Transaksi> riwayatTampil = new ArrayList<>();
    private final Timer timerKirim;
    private boolean siap = false;
    // pengeluaran tambahan dari laci yang dicatat di akhir tutup shift (menunggu persetujuan pemilik)
    private final List<PengeluaranKas> pengeluaran = new ArrayList<>();
    private final DefaultTableModel modelPengeluaran = new DefaultTableModel(new Object[]{"No", "Nominal", "Keperluan", "Keterangan"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tblPengeluaran = new JTable(modelPengeluaran);
    private final JButton btnTambahKeluar = new JButton("Tambah Pengeluaran");
    private final JButton btnHapusKeluar = new JButton("Hapus Pengeluaran");

    /**
     * Creates new form FormKasir
     */
    public FormKasir(SistemKasir sistem, Shift shift) {
        this.sistem = sistem;
        this.shift = shift;
        initComponents();

        setTitle("Kasir Toko Sinar Mart - " + shift.getKasir());
        lblInfo.setText("Kasir: " + shift.getKasir() + "   |   Buka: " + shift.getWaktuBuka().format(FMT_JAM)
                + "   |   " + sistem.getSumberBarang());
        modelKeranjang = (DefaultTableModel) tblKeranjang.getModel();
        modelRiwayat = (DefaultTableModel) tblRiwayat.getModel();
        tblKeranjang.getColumnModel().getColumn(0).setMaxWidth(35);
        tblKeranjang.getColumnModel().getColumn(3).setMaxWidth(45);
        cmbBarang.setRenderer(new RenderBarang());
        txtCari.getDocument().addDocumentListener(new Ubah(this::tampilkanBarang));
        txtBayar.getDocument().addDocumentListener(new Ubah(this::hitungKembalian));
        txtUangFisik.getDocument().addDocumentListener(new Ubah(this::hitungSelisih));
        buatPanelPengeluaran();
        // P5: kasir mengajukan retur pelanggan (bisa beberapa barang sekaligus)
        JButton btnRetur = new JButton("Retur Barang");
        btnRetur.addActionListener(e -> {
            int baris = tblRiwayat.getSelectedRow();
            String no = baris >= 0 ? riwayatTampil.get(baris).getNomor() : null;
            DialogRetur.tampilkan(this, shift.getKasir(), no);
        });
        pnlTombolRiwayat.add(btnRetur);

        setSize(950, 600);
        setLocationRelativeTo(null);

        tampilkanBarang();
        refreshKoneksi();
        refreshRiwayat();
        refreshTutupShift();
        if (!shift.isTerkunci()) {
            transaksiBaru();
        }
        gantiMetode();

        timerKirim = new Timer(5000, e -> {
            if (sistem.getServer().isOnline() && sistem.getAntrean().getJumlahMenunggu() > 0) {
                sistem.kirimAntrean();
                refreshKoneksi();
                refreshRiwayat();
            }
        });
        timerKirim.start();
        siap = true;
    }

    @Override
    public void dispose() {
        timerKirim.stop();
        super.dispose();
    }

    private void transaksiBaru() {
        try {
            transaksi = sistem.transaksiBaru(shift);
        } catch (KasirException ex) {
            pesan(ex.getMessage());
            return;
        }
        txtCari.setText("");
        txtBayar.setText("");
        chkLunas.setSelected(false);
        txtReferensi.setText("");
        cmbMetode.setSelectedIndex(0);
        spnJumlah.setValue(1);
        refreshKeranjang();
        txtCari.requestFocus();
    }

    private void tampilkanBarang() {
        cmbBarang.removeAllItems();
        for (Barang b : sistem.cariBarang(txtCari.getText())) {
            cmbBarang.addItem(b);
        }
    }

    private void tambahBarang() {
        Barang b = sistem.cariKode(txtCari.getText());
        if (b == null) {
            b = (Barang) cmbBarang.getSelectedItem();
        }
        if (b == null) {
            pesan("Barang \"" + txtCari.getText() + "\" tidak ditemukan.");
            return;
        }
        try {
            transaksi.tambahBarang(b, (Integer) spnJumlah.getValue());
            spnJumlah.setValue(1);
            txtCari.setText("");
            refreshKeranjang();
        } catch (KasirException ex) {
            pesan(ex.getMessage());
        }
    }

    private void gantiMetode() {
        boolean tunai = "Tunai".equals(cmbMetode.getSelectedItem());
        txtBayar.setEnabled(tunai);
        chkLunas.setEnabled(!tunai);
        txtReferensi.setEnabled(!tunai);
        if (tunai) {
            chkLunas.setSelected(false);
            txtReferensi.setText("");
        } else {
            txtBayar.setText("");
        }
        hitungKembalian();
    }

    private Pembayaran buatPembayaran() {
        String metode = (String) cmbMetode.getSelectedItem();
        if ("Tunai".equals(metode)) {
            return new Tunai(Format.bacaAngka(txtBayar.getText()));
        }
        return new NonTunai(metode, chkLunas.isSelected(), txtReferensi.getText());
    }

    private void hitungKembalian() {
        if (transaksi == null || !txtBayar.isEnabled() || txtBayar.getText().trim().isEmpty()) {
            lblKembalian.setText("-");
            lblKembalian.setForeground(Color.BLACK);
            return;
        }
        try {
            Pembayaran p = buatPembayaran();
            p.proses(transaksi.getTotal());
            lblKembalian.setText(Format.rupiah(p.getKembalian()));
            lblKembalian.setForeground(Color.BLACK);
        } catch (KasirException | NumberFormatException ex) {
            lblKembalian.setText("Uang kurang");
            lblKembalian.setForeground(MERAH);
        }
    }

    private void bayar() {
        Pembayaran p;
        try {
            p = buatPembayaran();
            sistem.bayar(transaksi, p, shift);
        } catch (NumberFormatException ex) {
            pesan("Nominal uang tidak valid.");
            return;
        } catch (KasirException ex) {
            pesan(ex.getMessage());
            return;
        }

        String status = Transaksi.TERKIRIM.equals(transaksi.getStatusKirim())
                ? "Terkirim ke server."
                : "Offline - disimpan lokal, dikirim otomatis saat online.";
        JOptionPane.showMessageDialog(this, "Pembayaran berhasil.\n" + transaksi.getNomor()
                + "\nKembalian: " + Format.rupiah(p.getKembalian()) + "\n\n" + status);
        new DialogStruk(this, sistem, transaksi).setVisible(true);

        tampilkanBarang();
        refreshKoneksi();
        refreshRiwayat();
        transaksiBaru();
    }

    private void refreshKeranjang() {
        modelKeranjang.setRowCount(0);
        int no = 1;
        for (DetailTransaksi d : transaksi.getDaftarItem()) {
            modelKeranjang.addRow(new Object[]{no++, d.getNamaBarang(), Format.angka(d.getHarga()),
                d.getJumlah(), Format.angka(d.getSubtotal())});
        }
        lblSubtotal.setText("Subtotal: " + Format.rupiah(transaksi.getSubtotal()));
        lblDiskon.setText("Diskon 5%: " + (transaksi.getDiskon() > 0 ? "-" + Format.rupiah(transaksi.getDiskon()) : "-"));
        lblTotal.setText(Format.rupiah(transaksi.getTotal()));
        hitungKembalian();
    }

    private void refreshKoneksi() {
        boolean online = sistem.getServer().isOnline();
        int antre = sistem.getAntrean().getJumlahMenunggu();
        lblKoneksi.setText((online ? "ONLINE" : "OFFLINE") + (antre > 0 ? "  (antre " + antre + ")" : ""));
        lblKoneksi.setBackground(online ? HIJAU : MERAH);
        btnKoneksi.setText(online ? "Putus Koneksi" : "Sambungkan");
    }

    private void refreshRiwayat() {
        riwayatTampil = new ArrayList<>(sistem.getRiwayat());
        Collections.reverse(riwayatTampil);
        modelRiwayat.setRowCount(0);
        for (Transaksi t : riwayatTampil) {
            modelRiwayat.addRow(new Object[]{t.getNomor(), t.getWaktu().format(FMT_JAM),
                Format.rupiah(t.getTotal()), t.getPembayaran().getMetode(), t.getStatusKirim()});
        }
        String pesanKirim = sistem.getAntrean().getPesanTerakhir();
        int diServer = sistem.getServer().getJumlahTransaksi();
        lblInfoServer.setText((diServer < 0 ? "MySQL tidak terhubung" : "Di MySQL: " + diServer + " transaksi") + "   |   Di kasir: "
                + sistem.getRiwayat().size() + (pesanKirim.isEmpty() ? "" : "   |   " + pesanKirim));
        chkResponHilang.setSelected(sistem.getServer().isHilangkanResponBerikutnya());
    }

    private Transaksi riwayatDipilih() {
        int baris = tblRiwayat.getSelectedRow();
        if (baris < 0) {
            pesan("Pilih transaksi di tabel dulu.");
            return null;
        }
        return riwayatTampil.get(baris);
    }

    /** Bagian akhir tutup shift: daftar pengeluaran tambahan dari laci (misal beli plastik, galon). */
    private void buatPanelPengeluaran() {
        JPanel p = new JPanel(new java.awt.BorderLayout(4, 4));
        p.setBorder(BorderFactory.createTitledBorder("Pengeluaran tambahan dari laci (dicatat sebelum tutup shift, menunggu persetujuan pemilik)"));
        tblPengeluaran.setRowHeight(22);
        tblPengeluaran.getColumnModel().getColumn(0).setMaxWidth(40);
        JScrollPane gulir = new JScrollPane(tblPengeluaran);
        gulir.setPreferredSize(new Dimension(600, 140));
        p.add(gulir, java.awt.BorderLayout.CENTER);
        JPanel tombol = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));
        btnTambahKeluar.addActionListener(e -> tambahPengeluaran());
        btnHapusKeluar.addActionListener(e -> hapusPengeluaran());
        tombol.add(btnTambahKeluar);
        tombol.add(btnHapusKeluar);
        p.add(tombol, java.awt.BorderLayout.SOUTH);
        pnlTutupShift.add(p, java.awt.BorderLayout.CENTER);
    }

    private void tambahPengeluaran() {
        String nominal = JOptionPane.showInputDialog(this, "Nominal pengeluaran (Rp):");
        if (nominal == null) {
            return;
        }
        String keperluan = JOptionPane.showInputDialog(this,
                "Keperluan: untuk apa, jam berapa, dan siapa yang mengizinkan\n(contoh: Beli kantong plastik 14.00, izin Pak Budi)");
        if (keperluan == null) {
            return;
        }
        try {
            pengeluaran.add(new PengeluaranKas(Format.bacaAngka(nominal), keperluan));
            refreshTutupShift();
            hitungSelisih();
        } catch (NumberFormatException ex) {
            pesan("Nominal tidak valid.");
        } catch (KasirException ex) {
            pesan(ex.getMessage());
        }
    }

    private void hapusPengeluaran() {
        int baris = tblPengeluaran.getSelectedRow();
        if (baris < 0) {
            pesan("Pilih pengeluaran yang mau dihapus.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Hapus pengeluaran " + modelPengeluaran.getValueAt(baris, 1) + " - "
                + modelPengeluaran.getValueAt(baris, 2) + "?", "Hapus Pengeluaran", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        pengeluaran.remove(baris);
        refreshTutupShift();
        hitungSelisih();
    }

    private void refreshPengeluaran() {
        modelPengeluaran.setRowCount(0);
        int no = 1;
        for (PengeluaranKas k : daftarPengeluaran()) {
            modelPengeluaran.addRow(new Object[]{no++, Format.rupiah(k.getNominal()), k.getKeperluan(),
                (k.isPerluKlarifikasi() ? "Perlu klarifikasi; " : "") + "Menunggu persetujuan pemilik"});
        }
    }

    private List<PengeluaranKas> daftarPengeluaran() {
        return shift.isTerkunci() ? shift.getPengeluaran() : pengeluaran;
    }

    private long totalPengeluaran() {
        long total = 0;
        for (PengeluaranKas k : daftarPengeluaran()) {
            total += k.getNominal();
        }
        return total;
    }

    private void refreshTutupShift() {
        lblRekap.setText("<html>Modal awal: " + Format.rupiah(shift.getModalAwal())
                + "<br>Tunai: " + Format.rupiah(shift.getTotalTunai())
                + " &nbsp; QRIS: " + Format.rupiah(shift.getTotalQris())
                + " &nbsp; Transfer: " + Format.rupiah(shift.getTotalTransfer())
                + "<br>Jumlah transaksi: " + shift.getJumlahTransaksi()
                + "<br><b>Uang seharusnya di laci: " + Format.rupiah(shift.getUangSeharusnya()) + "</b>"
                + (totalPengeluaran() > 0 ? "<br>Pengeluaran tambahan: " + Format.rupiah(totalPengeluaran())
                        + " &nbsp; (uang seharusnya setelah pengeluaran: " + Format.rupiah(shift.getUangSeharusnya() - totalPengeluaran()) + ")" : "")
                + (shift.isTerkunci() ? "<br><font color=red>SHIFT TERKUNCI (" + shift.getWaktuTutup().format(FMT_JAM) + ")</font>" : "")
                + "</html>");

        boolean kunci = shift.isTerkunci();
        txtUangFisik.setEnabled(!kunci);
        btnTutupShift.setEnabled(!kunci);
        btnShiftBaru.setEnabled(kunci);
        tab.setEnabledAt(0, !kunci);
        btnTambahKeluar.setEnabled(!kunci);
        btnHapusKeluar.setEnabled(!kunci);
        refreshPengeluaran();
        if (kunci) {
            txtUangFisik.setText(Format.angka(shift.getUangFisik()));
            tulisSelisih(shift.getSelisihSetelahPengeluaran());
        }
    }

    private void hitungSelisih() {
        if (shift.isTerkunci()) {
            return;
        }
        if (txtUangFisik.getText().trim().isEmpty()) {
            lblSelisih.setText("-");
            lblSelisih.setForeground(Color.BLACK);
            return;
        }
        try {
            // selisih dihitung setelah pengeluaran tambahan dari laci
            tulisSelisih(shift.hitungSelisih(Format.bacaAngka(txtUangFisik.getText())) + totalPengeluaran());
        } catch (NumberFormatException ex) {
            lblSelisih.setText("tidak valid");
        }
    }

    private void tulisSelisih(long selisih) {
        if (selisih == 0) {
            lblSelisih.setText("Rp0 (cocok)");
            lblSelisih.setForeground(HIJAU);
        } else if (selisih > 0) {
            lblSelisih.setText("+" + Format.rupiah(selisih) + " (lebih)");
            lblSelisih.setForeground(MERAH);
        } else {
            lblSelisih.setText("-" + Format.rupiah(-selisih) + " (kurang)");
            lblSelisih.setForeground(MERAH);
        }
    }

    private void pesan(String isi) {
        JOptionPane.showMessageDialog(this, isi, "Perhatian", JOptionPane.WARNING_MESSAGE);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        pnlAtas = new javax.swing.JPanel();
        lblInfo = new javax.swing.JLabel();
        pnlKoneksi = new javax.swing.JPanel();
        lblKoneksi = new javax.swing.JLabel();
        btnKoneksi = new javax.swing.JButton();
        tab = new javax.swing.JTabbedPane();
        pnlTransaksi = new javax.swing.JPanel();
        pnlCari = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        txtCari = new javax.swing.JTextField();
        cmbBarang = new javax.swing.JComboBox<>();
        jLabel2 = new javax.swing.JLabel();
        spnJumlah = new javax.swing.JSpinner();
        btnTambah = new javax.swing.JButton();
        pnlKeranjang = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        tblKeranjang = new javax.swing.JTable();
        pnlTombolKeranjang = new javax.swing.JPanel();
        btnUbah = new javax.swing.JButton();
        btnHapus = new javax.swing.JButton();
        btnBatal = new javax.swing.JButton();
        pnlBayarLuar = new javax.swing.JPanel();
        pnlBayar = new javax.swing.JPanel();
        lblSubtotal = new javax.swing.JLabel();
        lblDiskon = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        lblTotal = new javax.swing.JLabel();
        cmbMetode = new javax.swing.JComboBox<>();
        jLabel4 = new javax.swing.JLabel();
        txtBayar = new javax.swing.JTextField();
        chkLunas = new javax.swing.JCheckBox();
        lblReferensi = new javax.swing.JLabel();
        txtReferensi = new javax.swing.JTextField();
        jLabel5 = new javax.swing.JLabel();
        lblKembalian = new javax.swing.JLabel();
        btnBayar = new javax.swing.JButton();
        pnlRiwayat = new javax.swing.JPanel();
        pnlTombolRiwayat = new javax.swing.JPanel();
        btnKirim = new javax.swing.JButton();
        btnStruk = new javax.swing.JButton();
        btnHapusTrx = new javax.swing.JButton();
        btnServer = new javax.swing.JButton();
        chkResponHilang = new javax.swing.JCheckBox();
        jScrollPane2 = new javax.swing.JScrollPane();
        tblRiwayat = new javax.swing.JTable();
        lblInfoServer = new javax.swing.JLabel();
        pnlTutupShift = new javax.swing.JPanel();
        pnlShiftIsi = new javax.swing.JPanel();
        lblRekap = new javax.swing.JLabel();
        pnlUangFisik = new javax.swing.JPanel();
        jLabel6 = new javax.swing.JLabel();
        txtUangFisik = new javax.swing.JTextField();
        jLabel7 = new javax.swing.JLabel();
        lblSelisih = new javax.swing.JLabel();
        pnlTombolShift = new javax.swing.JPanel();
        btnTutupShift = new javax.swing.JButton();
        btnShiftBaru = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("Kasir Toko Sinar Mart");

        pnlAtas.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 10, 5, 10));
        pnlAtas.setLayout(new java.awt.BorderLayout());

        lblInfo.setText("Kasir:");
        pnlAtas.add(lblInfo, java.awt.BorderLayout.WEST);

        pnlKoneksi.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 5, 0));

        lblKoneksi.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lblKoneksi.setForeground(new java.awt.Color(255, 255, 255));
        lblKoneksi.setText("ONLINE");
        lblKoneksi.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 8, 3, 8));
        lblKoneksi.setOpaque(true);
        pnlKoneksi.add(lblKoneksi);

        btnKoneksi.setText("Disconnect");
        btnKoneksi.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnKoneksiActionPerformed(evt);
            }
        });
        pnlKoneksi.add(btnKoneksi);

        pnlAtas.add(pnlKoneksi, java.awt.BorderLayout.EAST);

        getContentPane().add(pnlAtas, java.awt.BorderLayout.NORTH);

        tab.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                tabStateChanged(evt);
            }
        });

        pnlTransaksi.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5));
        pnlTransaksi.setLayout(new java.awt.BorderLayout(8, 0));

        pnlCari.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        jLabel1.setText("Cari/Scan:");
        pnlCari.add(jLabel1);

        txtCari.setColumns(14);
        txtCari.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txtCariActionPerformed(evt);
            }
        });
        pnlCari.add(txtCari);

        cmbBarang.setPreferredSize(new java.awt.Dimension(300, 24));
        pnlCari.add(cmbBarang);

        jLabel2.setText("Qty:");
        pnlCari.add(jLabel2);

        spnJumlah.setModel(new javax.swing.SpinnerNumberModel(1, 1, 999, 1));
        pnlCari.add(spnJumlah);

        btnTambah.setText("Tambah");
        btnTambah.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnTambahActionPerformed(evt);
            }
        });
        pnlCari.add(btnTambah);

        pnlTransaksi.add(pnlCari, java.awt.BorderLayout.NORTH);

        pnlKeranjang.setLayout(new java.awt.BorderLayout());

        tblKeranjang.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "No", "Barang", "Harga", "Qty", "Subtotal"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane1.setViewportView(tblKeranjang);

        pnlKeranjang.add(jScrollPane1, java.awt.BorderLayout.CENTER);

        pnlTombolKeranjang.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        btnUbah.setText("Ubah Qty");
        btnUbah.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnUbahActionPerformed(evt);
            }
        });
        pnlTombolKeranjang.add(btnUbah);

        btnHapus.setText("Hapus Barang");
        btnHapus.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnHapusActionPerformed(evt);
            }
        });
        pnlTombolKeranjang.add(btnHapus);

        btnBatal.setText("Batal");
        btnBatal.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnBatalActionPerformed(evt);
            }
        });
        pnlTombolKeranjang.add(btnBatal);

        pnlKeranjang.add(pnlTombolKeranjang, java.awt.BorderLayout.SOUTH);

        pnlTransaksi.add(pnlKeranjang, java.awt.BorderLayout.CENTER);

        pnlBayarLuar.setLayout(new java.awt.BorderLayout());

        pnlBayar.setLayout(new java.awt.GridLayout(0, 1, 0, 3));

        lblSubtotal.setText("Subtotal: Rp0");
        pnlBayar.add(lblSubtotal);

        lblDiskon.setText("Diskon 5%: -");
        pnlBayar.add(lblDiskon);

        jLabel3.setText("TOTAL");
        pnlBayar.add(jLabel3);

        lblTotal.setFont(new java.awt.Font("Segoe UI", 1, 24)); // NOI18N
        lblTotal.setText("Rp0");
        pnlBayar.add(lblTotal);

        cmbMetode.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Tunai", "QRIS", "Transfer" }));
        cmbMetode.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmbMetodeActionPerformed(evt);
            }
        });
        pnlBayar.add(cmbMetode);

        jLabel4.setText("Uang diterima:");
        pnlBayar.add(jLabel4);

        txtBayar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txtBayarActionPerformed(evt);
            }
        });
        pnlBayar.add(txtBayar);

        chkLunas.setText("Sudah lunas (bukti diterima)");
        pnlBayar.add(chkLunas);

        lblReferensi.setText("No. referensi QRIS/transfer:");
        pnlBayar.add(lblReferensi);

        txtReferensi.setEnabled(false);
        pnlBayar.add(txtReferensi);

        jLabel5.setText("Kembalian:");
        pnlBayar.add(jLabel5);

        lblKembalian.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        lblKembalian.setText("-");
        pnlBayar.add(lblKembalian);

        btnBayar.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        btnBayar.setText("BAYAR");
        btnBayar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnBayarActionPerformed(evt);
            }
        });
        pnlBayar.add(btnBayar);

        pnlBayarLuar.add(pnlBayar, java.awt.BorderLayout.NORTH);

        pnlTransaksi.add(pnlBayarLuar, java.awt.BorderLayout.EAST);

        tab.addTab("Transaksi", pnlTransaksi);

        pnlRiwayat.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5));
        pnlRiwayat.setLayout(new java.awt.BorderLayout());

        pnlTombolRiwayat.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        btnKirim.setText("Kirim Ulang");
        btnKirim.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnKirimActionPerformed(evt);
            }
        });
        pnlTombolRiwayat.add(btnKirim);

        btnStruk.setText("Lihat Struk");
        btnStruk.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnStrukActionPerformed(evt);
            }
        });
        pnlTombolRiwayat.add(btnStruk);

        btnHapusTrx.setText("Hapus");
        btnHapusTrx.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnHapusTrxActionPerformed(evt);
            }
        });
        pnlTombolRiwayat.add(btnHapusTrx);

        btnServer.setText("Data Server");
        btnServer.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnServerActionPerformed(evt);
            }
        });
        pnlTombolRiwayat.add(btnServer);

        chkResponHilang.setText("Simulasi respons server hilang");
        chkResponHilang.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chkResponHilangActionPerformed(evt);
            }
        });
        pnlTombolRiwayat.add(chkResponHilang);

        pnlRiwayat.add(pnlTombolRiwayat, java.awt.BorderLayout.NORTH);

        tblRiwayat.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "No Transaksi", "Waktu", "Total", "Metode", "Status"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane2.setViewportView(tblRiwayat);

        pnlRiwayat.add(jScrollPane2, java.awt.BorderLayout.CENTER);

        lblInfoServer.setText(" ");
        pnlRiwayat.add(lblInfoServer, java.awt.BorderLayout.SOUTH);

        tab.addTab("Riwayat", pnlRiwayat);

        pnlTutupShift.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 10, 10, 10));
        pnlTutupShift.setLayout(new java.awt.BorderLayout());

        pnlShiftIsi.setLayout(new java.awt.BorderLayout());

        lblRekap.setText("Rekap shift");
        pnlShiftIsi.add(lblRekap, java.awt.BorderLayout.NORTH);

        pnlUangFisik.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        jLabel6.setText("Uang fisik di laci (Rp):");
        pnlUangFisik.add(jLabel6);

        txtUangFisik.setColumns(12);
        pnlUangFisik.add(txtUangFisik);

        jLabel7.setText("Selisih:");
        pnlUangFisik.add(jLabel7);

        lblSelisih.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        lblSelisih.setText("-");
        pnlUangFisik.add(lblSelisih);

        pnlShiftIsi.add(pnlUangFisik, java.awt.BorderLayout.CENTER);

        pnlTombolShift.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        btnTutupShift.setText("Tutup Shift");
        btnTutupShift.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnTutupShiftActionPerformed(evt);
            }
        });
        pnlTombolShift.add(btnTutupShift);

        btnShiftBaru.setText("Buka Shift Baru");
        btnShiftBaru.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnShiftBaruActionPerformed(evt);
            }
        });
        pnlTombolShift.add(btnShiftBaru);

        pnlShiftIsi.add(pnlTombolShift, java.awt.BorderLayout.SOUTH);

        pnlTutupShift.add(pnlShiftIsi, java.awt.BorderLayout.NORTH);

        tab.addTab("Tutup Shift", pnlTutupShift);

        getContentPane().add(tab, java.awt.BorderLayout.CENTER);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void btnKoneksiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnKoneksiActionPerformed
        LayananServer server = sistem.getServer();
        server.setOnline(!server.isOnline());
        if (server.isOnline()) {
            sistem.kirimAntrean();
        }
        refreshKoneksi();
        refreshRiwayat();
    }//GEN-LAST:event_btnKoneksiActionPerformed

    private void tabStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_tabStateChanged
        if (siap) {
            refreshRiwayat();
            refreshTutupShift();
        }
    }//GEN-LAST:event_tabStateChanged

    private void txtCariActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txtCariActionPerformed
        tambahBarang();
    }//GEN-LAST:event_txtCariActionPerformed

    private void btnTambahActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnTambahActionPerformed
        tambahBarang();
    }//GEN-LAST:event_btnTambahActionPerformed

    private void btnUbahActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnUbahActionPerformed
        int baris = tblKeranjang.getSelectedRow();
        if (baris < 0) {
            pesan("Pilih barang di keranjang dulu.");
            return;
        }
        DetailTransaksi d = transaksi.getDaftarItem().get(baris);
        String input = JOptionPane.showInputDialog(this, "Jumlah baru " + d.getNamaBarang() + ":", d.getJumlah());
        if (input == null) {
            return;
        }
        try {
            transaksi.ubahJumlah(baris, Integer.parseInt(input.trim()));
            refreshKeranjang();
        } catch (NumberFormatException ex) {
            pesan("Jumlah harus angka.");
        } catch (KasirException ex) {
            pesan(ex.getMessage());
        }
    }//GEN-LAST:event_btnUbahActionPerformed

    private void btnHapusActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnHapusActionPerformed
        try {
            transaksi.hapusBarang(tblKeranjang.getSelectedRow());
            refreshKeranjang();
        } catch (KasirException ex) {
            pesan(ex.getMessage());
        }
    }//GEN-LAST:event_btnHapusActionPerformed

    private void btnBatalActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBatalActionPerformed
        if (!transaksi.getDaftarItem().isEmpty()
                && JOptionPane.showConfirmDialog(this, "Kosongkan keranjang?", "Batal", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            transaksiBaru();
        }
    }//GEN-LAST:event_btnBatalActionPerformed

    private void cmbMetodeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmbMetodeActionPerformed
        gantiMetode();
    }//GEN-LAST:event_cmbMetodeActionPerformed

    private void txtBayarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txtBayarActionPerformed
        bayar();
    }//GEN-LAST:event_txtBayarActionPerformed

    private void btnBayarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBayarActionPerformed
        bayar();
    }//GEN-LAST:event_btnBayarActionPerformed

    private void btnKirimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnKirimActionPerformed
        if (!sistem.getServer().isOnline()) {
            pesan("Masih offline. Transaksi tetap aman di antrean.");
            return;
        }
        sistem.kirimAntrean();
        refreshKoneksi();
        refreshRiwayat();
    }//GEN-LAST:event_btnKirimActionPerformed

    private void btnStrukActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnStrukActionPerformed
        Transaksi t = riwayatDipilih();
        if (t != null) {
            new DialogStruk(this, sistem, t).setVisible(true);
        }
    }//GEN-LAST:event_btnStrukActionPerformed

    private void btnHapusTrxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnHapusTrxActionPerformed
        Transaksi t = riwayatDipilih();
        if (t == null) {
            return;
        }
        try {
            t.hapus();
        } catch (KasirException ex) {
            pesan(ex.getMessage());
        }
    }//GEN-LAST:event_btnHapusTrxActionPerformed

    private void btnServerActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnServerActionPerformed
        DefaultTableModel m = new DefaultTableModel(new String[]{"No Transaksi", "Waktu", "Total", "Metode", "Status", "Kunci Unik"}, 0);
        for (Map<String, Object> d : sistem.getServer().getSemuaTransaksi()) {
            m.addRow(new Object[]{d.get("nomor"), d.get("waktu"), Format.rupiah(((Number) d.get("total")).longValue()),
                d.get("metode"), d.get("status"), d.get("kunci")});
        }
        JTable tabel = new JTable(m);
        tabel.setEnabled(false);
        JScrollPane sp = new JScrollPane(tabel);
        sp.setPreferredSize(new Dimension(800, 300));
        JOptionPane.showMessageDialog(this, sp, "Data di " + sistem.getServer().getKeterangan() + ": " + m.getRowCount() + " transaksi", JOptionPane.PLAIN_MESSAGE);
    }//GEN-LAST:event_btnServerActionPerformed

    private void chkResponHilangActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chkResponHilangActionPerformed
        sistem.getServer().setHilangkanResponBerikutnya(chkResponHilang.isSelected());
    }//GEN-LAST:event_chkResponHilangActionPerformed

    private void btnTutupShiftActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnTutupShiftActionPerformed
        if (txtUangFisik.getText().trim().isEmpty()) {
            pesan("Isi jumlah uang fisik di laci dulu.");
            return;
        }
        if (transaksi != null && !transaksi.getDaftarItem().isEmpty()) {
            pesan("Keranjang masih berisi barang. Selesaikan atau batalkan dulu.");
            return;
        }
        long fisik;
        try {
            fisik = Format.bacaAngka(txtUangFisik.getText());
        } catch (NumberFormatException ex) {
            pesan("Uang fisik tidak valid.");
            return;
        }
        String ringkas = pengeluaran.isEmpty() ? "" : "\nPengeluaran tambahan: " + pengeluaran.size() + " catatan, total "
                + Format.rupiah(totalPengeluaran()) + " (menunggu persetujuan pemilik).";
        if (JOptionPane.showConfirmDialog(this, "Tutup shift? Rekap tidak bisa diubah lagi." + ringkas, "Tutup Shift",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            sistem.tutupShift(shift, fisik, new ArrayList<>(pengeluaran));
            refreshTutupShift();
        } catch (KasirException ex) {
            pesan(ex.getMessage());
        }
    }//GEN-LAST:event_btnTutupShiftActionPerformed

    private void btnShiftBaruActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnShiftBaruActionPerformed
        dispose();
        AplikasiKasir.mulai(sistem);
    }//GEN-LAST:event_btnShiftBaruActionPerformed

    private static class Ubah implements DocumentListener {

        private final Runnable aksi;

        Ubah(Runnable aksi) {
            this.aksi = aksi;
        }

        public void insertUpdate(DocumentEvent e) { aksi.run(); }
        public void removeUpdate(DocumentEvent e) { aksi.run(); }
        public void changedUpdate(DocumentEvent e) { aksi.run(); }
    }

    private static class RenderBarang extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof Barang) {
                Barang b = (Barang) value;
                setText(b.getNama() + " - " + Format.rupiah(b.getHargaJual()) + " (stok " + b.getStok() + ")");
                if (b.stokMenipis() && !isSelected) {
                    setForeground(MERAH);
                }
            }
            return this;
        }
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBatal;
    private javax.swing.JButton btnBayar;
    private javax.swing.JButton btnHapus;
    private javax.swing.JButton btnHapusTrx;
    private javax.swing.JButton btnKirim;
    private javax.swing.JButton btnKoneksi;
    private javax.swing.JButton btnServer;
    private javax.swing.JButton btnShiftBaru;
    private javax.swing.JButton btnStruk;
    private javax.swing.JButton btnTambah;
    private javax.swing.JButton btnTutupShift;
    private javax.swing.JButton btnUbah;
    private javax.swing.JCheckBox chkLunas;
    private javax.swing.JLabel lblReferensi;
    private javax.swing.JTextField txtReferensi;
    private javax.swing.JCheckBox chkResponHilang;
    private javax.swing.JComboBox<Model.Barang> cmbBarang;
    private javax.swing.JComboBox<String> cmbMetode;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JLabel lblDiskon;
    private javax.swing.JLabel lblInfo;
    private javax.swing.JLabel lblInfoServer;
    private javax.swing.JLabel lblKembalian;
    private javax.swing.JLabel lblKoneksi;
    private javax.swing.JLabel lblRekap;
    private javax.swing.JLabel lblSelisih;
    private javax.swing.JLabel lblSubtotal;
    private javax.swing.JLabel lblTotal;
    private javax.swing.JPanel pnlAtas;
    private javax.swing.JPanel pnlBayar;
    private javax.swing.JPanel pnlBayarLuar;
    private javax.swing.JPanel pnlCari;
    private javax.swing.JPanel pnlKeranjang;
    private javax.swing.JPanel pnlKoneksi;
    private javax.swing.JPanel pnlRiwayat;
    private javax.swing.JPanel pnlShiftIsi;
    private javax.swing.JPanel pnlTombolKeranjang;
    private javax.swing.JPanel pnlTombolRiwayat;
    private javax.swing.JPanel pnlTombolShift;
    private javax.swing.JPanel pnlTransaksi;
    private javax.swing.JPanel pnlTutupShift;
    private javax.swing.JPanel pnlUangFisik;
    private javax.swing.JSpinner spnJumlah;
    private javax.swing.JTabbedPane tab;
    private javax.swing.JTable tblKeranjang;
    private javax.swing.JTable tblRiwayat;
    private javax.swing.JTextField txtBayar;
    private javax.swing.JTextField txtCari;
    private javax.swing.JTextField txtUangFisik;
    // End of variables declaration//GEN-END:variables
}
