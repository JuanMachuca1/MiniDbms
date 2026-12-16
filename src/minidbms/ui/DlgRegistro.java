/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms.ui;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import minidbms.comun.ErrorBD;
import minidbms.metadata.Campo;
import minidbms.metadata.Metadata;
import minidbms.metadata.TipoDato;
import minidbms.metadata.Valores;

// Formulario para introducir o modificar un registro. Se arma SOLO a partir de la metadata:
// una caja por campo. Por eso sirve para cualquier archivo que defina el usuario o el docente.
// Esta ventana se arma con código porque sus campos cambian según el archivo.
public class DlgRegistro extends JDialog {

    @FunctionalInterface
    public interface Destino {
        void aplicar(Object[] valores) throws Exception;
    }

    private final Metadata meta;
    private final List<JTextField> cajas = new ArrayList<>();
    private final Destino destino;

    private DlgRegistro(java.awt.Frame padre, String titulo, Metadata meta, Object[] iniciales, Destino destino) {
        super(padre, titulo, true);
        this.meta = meta;
        this.destino = destino;
        JPanel formulario = new JPanel(new GridLayout(0, 2, 6, 6));
        formulario.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        List<Campo> campos = meta.campos();
        for (int i = 0; i < campos.size(); i++) {
            Campo c = campos.get(i);
            String ayuda = switch (c.tipo()) {
                case TEXTO -> "texto, máx. " + c.longMax();
                case FECHA -> "AAAA-MM-DD";
                case BOOLEANO -> "Sí / No";
                default -> c.tipo().toString();
            };
            formulario.add(new JLabel(c.nombre() + (c.obligatorio() ? " *" : "") + "  (" + ayuda + ")"));
            JTextField caja = new JTextField(iniciales == null ? "" : Valores.aTexto(iniciales[i]), 25);
            cajas.add(caja);
            formulario.add(caja);
        }
        JButton aceptar = new JButton("Aceptar");
        JButton cancelar = new JButton("Cancelar");
        aceptar.addActionListener(e -> aceptar());
        cancelar.addActionListener(e -> dispose());
        JPanel botones = new JPanel();
        botones.add(aceptar);
        botones.add(cancelar);
        add(new JScrollPane(formulario), BorderLayout.CENTER);
        add(new JLabel("  * obligatorio"), BorderLayout.NORTH);
        add(botones, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(aceptar);
        pack();
        setSize(Math.min(getWidth() + 30, 900), Math.min(getHeight(), 650));
        setLocationRelativeTo(padre);
    }

    public static void mostrar(java.awt.Frame padre, String titulo, Metadata meta, Object[] iniciales, Destino destino) {
        new DlgRegistro(padre, titulo, meta, iniciales, destino).setVisible(true);
    }

    // Convierte cada caja al tipo de su campo y se lo entrega al destino (insertar o modificar).
    // Si algo está mal, avisa y la ventana sigue abierta con lo escrito.
    private void aceptar() {
        try {
            List<Campo> campos = meta.campos();
            Object[] valores = new Object[campos.size()];
            for (int i = 0; i < campos.size(); i++) {
                try {
                    valores[i] = Valores.convertir(campos.get(i).tipo(), cajas.get(i).getText());
                } catch (ErrorBD e) {
                    throw new ErrorBD(campos.get(i).nombre() + ": " + e.getMessage());
                }
            }
            destino.aplicar(valores);
            dispose();
        } catch (ErrorBD e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Revise el registro", JOptionPane.WARNING_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // Convierte el texto de una caja de búsqueda al tipo del campo (para buscar por valor o rango).
    static Object convertir(Campo c, String texto) throws ErrorBD {
        Object v = Valores.convertir(c.tipo(), texto);
        if (v == null) {
            throw new ErrorBD("Escriba un valor para buscar en " + c.nombre()
                    + (c.tipo() == TipoDato.FECHA ? " (AAAA-MM-DD)" : ""));
        }
        return v;
    }
}