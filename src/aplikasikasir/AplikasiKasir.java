/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Main.java to edit this template
 */
package aplikasikasir;

import UI.FormBukaShift;
import Layanan.SistemKasir;
import java.io.File;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 *
 * @author Mikhael
 */
public class AplikasiKasir {
    /**
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // kalau gagal pakai tampilan bawaan java saja
        }
        SistemKasir sistem = new SistemKasir(new File("data"));
        SwingUtilities.invokeLater(() -> mulai(sistem));
    }

    public static void mulai(SistemKasir sistem) {
        new FormBukaShift(sistem).setVisible(true);
    }
}
