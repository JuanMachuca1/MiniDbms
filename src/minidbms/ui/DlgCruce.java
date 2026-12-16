package minidbms.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import minidbms.comun.ErrorBD;
import minidbms.consultas.Cruce;
import minidbms.exportacion.Exportador;
import minidbms.metadata.Campo;
import minidbms.metadata.Metadata;
import minidbms.nucleo.ArchivoBD;
import minidbms.nucleo.GestorRegistros;

// Cruce de archivos: el archivo abierto (A) con otro de la misma carpeta (B) por un campo común.
// Se recorre A y cada valor se busca en el índice del campo de B. Resultado paginado y exportable.
public class DlgCruce extends JDialog {

    private static final int POR_PAGINA = 50;

    private final ArchivoBD archivoA;
    private final GestorRegistros a;
    private ArchivoBD archivoB;            // se abre aparte y se cierra al salir
    private final JComboBox<String> cmbCampoA = new JComboBox<>();
    private final JComboBox<String> cmbArchivoB = new JComboBox<>();
    private final JComboBox<String> cmbCampoB = new JComboBox<>();
    private final JCheckBox chkTodos = new JCheckBox("Incluir los de A sin coincidencia");
    private final ModeloTablaRegistros modelo = new ModeloTablaRegistros();
    private final JLabel lblMetricas = new JLabel(" ");
    private final JLabel lblPagina = new JLabel(" ");
    private List<Cruce.Par> pares = new ArrayList<>();
    private int pagina = 0;

    public DlgCruce(JFrame padre, ArchivoBD archivoA) throws Exception {
        super(padre, "Cruzar " + archivoA.nombre() + " con otro archivo", true);
        this.archivoA = archivoA;
        this.a = archivoA.datos();
        for (Campo c : a.metadata().campos()) {
            cmbCampoA.addItem(c.nombre());
        }
        for (String n : archivoA.archivosDeLaCarpeta()) {
            cmbArchivoB.addItem(n);
        }
        cmbArchivoB.addActionListener(e -> ejecutar(this::abrirB));

        JPanel opciones = new JPanel(new FlowLayout(FlowLayout.LEFT));
        opciones.add(new JLabel(archivoA.nombre() + "."));
        opciones.add(cmbCampoA);
        opciones.add(new JLabel("  =  "));
        opciones.add(cmbArchivoB);
        opciones.add(new JLabel("."));
        opciones.add(cmbCampoB);
        opciones.add(chkTodos);
        JButton cruzar = new JButton("Cruzar");
        cruzar.addActionListener(e -> ejecutar(this::cruzar));
        opciones.add(cruzar);
        JButton exportar = new JButton("Exportar JSON...");
        exportar.addActionListener(e -> ejecutar(this::exportar));
        opciones.add(exportar);

        JPanel abajo = new JPanel(new BorderLayout());
        JPanel paginas = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton ant = new JButton("< Anterior");
        ant.addActionListener(e -> ejecutar(() -> mover(-1)));
        JButton sig = new JButton("Siguiente >");
        sig.addActionListener(e -> ejecutar(() -> mover(1)));
        paginas.add(ant);
        paginas.add(sig);
        paginas.add(lblPagina);
        abajo.add(paginas, BorderLayout.WEST);
        lblMetricas.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        abajo.add(lblMetricas, BorderLayout.SOUTH);

        JTable tabla = new JTable(modelo);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        add(opciones, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(abajo, BorderLayout.SOUTH);
        setSize(1250, 650);
        setLocationRelativeTo(padre);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                cerrarB();
            }
        });
        ejecutar(this::abrirB);
    }

    private interface Accion {
        void ejecutar() throws Exception;
    }

    private void ejecutar(Accion accion) {
        try {
            accion.ejecutar();
        } catch (ErrorBD e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "No se pudo", JOptionPane.WARNING_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private GestorRegistros b() throws Exception {
        return archivoB == null ? a : archivoB.datos();
    }

    private Metadata metaB() {
        return archivoB == null ? archivoA.metadata() : archivoB.metadata();
    }

    // Abre el segundo archivo elegido (si es el mismo que A, se usa A).
    private void abrirB() throws Exception {
        cerrarB();
        cmbCampoB.removeAllItems();
        String nombre = (String) cmbArchivoB.getSelectedItem();
        if (nombre == null) {
            return;
        }
        if (!nombre.equalsIgnoreCase(archivoA.nombre())) {
            archivoB = ArchivoBD.abrir(new File(archivoA.ruta().getAbsoluteFile().getParentFile(), nombre + ArchivoBD.EXTENSION));
        }
        for (Campo c : metaB().campos()) {
            cmbCampoB.addItem(c.nombre() + (b().indices().tieneIndice(c.id()) ? "  (índice)" : ""));
        }
    }

    private void cerrarB() {
        if (archivoB != null) {
            try {
                archivoB.close();
            } catch (Exception e) {
                // al cerrar no hay nada más que hacer
            }
            archivoB = null;
        }
    }

    private void cruzar() throws Exception {
        if (cmbCampoB.getSelectedIndex() < 0) {
            throw new ErrorBD("Elija el campo del segundo archivo");
        }
        Campo campoA = a.metadata().campos().get(cmbCampoA.getSelectedIndex());
        Campo campoB = metaB().campos().get(cmbCampoB.getSelectedIndex());
        GestorRegistros gb = b();
        if (!gb.indices().tieneIndice(campoB.id())) {
            int r = JOptionPane.showConfirmDialog(this, campoB.nombre() + " no tiene índice en " + metaB().nombre()
                    + ".\nEl cruce necesita buscar en un índice. ¿Crear el índice ahora?",
                    "Crear índice", JOptionPane.YES_NO_OPTION);
            if (r != JOptionPane.YES_OPTION) {
                return;
            }
            if (archivoB == null) {
                throw new ErrorBD("Defina el índice desde el menú Campos y guarde el archivo");
            }
            archivoB.metadata().definirIndice(campoB.id(), minidbms.metadata.Metadata.ORDEN_POR_DEFECTO, false);
            archivoB.guardar();
            gb.indices().sincronizar();
            int sel = cmbCampoB.getSelectedIndex();
            abrirBMismo(sel);
        }
        Cruce.Resultado r = Cruce.cruzar(a, campoA, b(), campoB, chkTodos.isSelected());
        pares = r.pares();
        pagina = 0;
        mostrar();
        lblMetricas.setText(r.metricas().toString());
    }

    private void abrirBMismo(int seleccion) throws Exception {
        cmbCampoB.removeAllItems();
        for (Campo c : metaB().campos()) {
            cmbCampoB.addItem(c.nombre() + (b().indices().tieneIndice(c.id()) ? "  (índice)" : ""));
        }
        cmbCampoB.setSelectedIndex(seleccion);
    }

    private void mover(int paso) throws Exception {
        int nueva = pagina + paso;
        if (nueva >= 0 && nueva * POR_PAGINA < Math.max(1, pares.size())) {
            pagina = nueva;
            mostrar();
        }
    }

    // Una página del cruce: lee del disco solo los registros de esa página.
    private void mostrar() throws Exception {
        List<String> columnas = new ArrayList<>();
        for (Campo c : a.metadata().campos()) {
            columnas.add(a.metadata().nombre() + "." + c.nombre());
        }
        columnas.add("Offset en " + metaB().nombre());
        for (Campo c : metaB().campos()) {
            columnas.add(metaB().nombre() + "." + c.nombre());
        }
        List<Long> offs = new ArrayList<>();
        List<Object[]> filas = new ArrayList<>();
        int nA = a.metadata().campos().size();
        int nB = metaB().campos().size();
        for (int i = pagina * POR_PAGINA; i < Math.min((pagina + 1) * POR_PAGINA, pares.size()); i++) {
            Cruce.Par p = pares.get(i);
            Object[] fila = new Object[nA + 1 + nB];
            System.arraycopy(a.leer(p.offsetA()), 0, fila, 0, nA);
            if (p.offsetB() >= 0) {
                fila[nA] = p.offsetB();
                System.arraycopy(b().leer(p.offsetB()), 0, fila, nA + 1, nB);
            } else {
                fila[nA] = "SIN COINCIDENCIA";
            }
            offs.add(p.offsetA());
            filas.add(fila);
        }
        modelo.mostrar(columnas, offs, filas);
        int total = Math.max(1, (pares.size() + POR_PAGINA - 1) / POR_PAGINA);
        lblPagina.setText("  Página " + (pagina + 1) + " de " + total + " · " + pares.size() + " filas");
    }

    // Exporta el resultado del cruce a JSON, en flujo: una fila (A + B) a la vez.
    private void exportar() throws Exception {
        if (pares.isEmpty()) {
            throw new ErrorBD("Primero haga un cruce");
        }
        JFileChooser elegir = new JFileChooser(new File("datos"));
        elegir.setSelectedFile(new File("cruce_" + a.metadata().nombre() + "_" + metaB().nombre() + ".json"));
        if (elegir.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Metadata combinada = new Metadata("Cruce");
        for (Campo c : a.metadata().campos()) {
            combinada.agregarCampo(new Campo(0, "A_" + c.nombre(), c.tipo(), c.longMax(), false, false, null));
        }
        for (Campo c : metaB().campos()) {
            combinada.agregarCampo(new Campo(0, "B_" + c.nombre(), c.tipo(), c.longMax(), false, false, null));
        }
        int nA = a.metadata().campos().size();
        int nB = metaB().campos().size();
        try (Exportador ex = new Exportador(Exportador.Formato.JSON, combinada, elegir.getSelectedFile())) {
            for (Cruce.Par p : pares) {
                Object[] fila = new Object[nA + nB];
                System.arraycopy(a.leer(p.offsetA()), 0, fila, 0, nA);
                if (p.offsetB() >= 0) {
                    System.arraycopy(b().leer(p.offsetB()), 0, fila, nA, nB);
                }
                ex.escribir(fila);
            }
        }
        JOptionPane.showMessageDialog(this, "Exportadas " + pares.size() + " filas");
    }
}
