/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import minidbms.ui.FrmPrincipal;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                // si falla, se usa la apariencia por defecto
            }
            new FrmPrincipal().setVisible(true);
        });
    }
}
