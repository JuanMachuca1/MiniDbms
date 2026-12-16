package minidbms.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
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
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import minidbms.carga.CargaCSV;
import minidbms.comun.ErrorBD;
import minidbms.exportacion.Exportador;
import minidbms.metadata.Campo;
import minidbms.metadata.Metadata;
import minidbms.nucleo.GestorRegistros;

// La ventana de registros: introducir, modificar, borrar, listar paginado, buscar (exacta o por rango,
// con o sin índice), comparar con y sin índice, cargar CSV y exportar.
// Nunca hay más de una página de registros en memoria.
public class DlgRegistros extends JDialog {

    private static final int POR_PAGINA = 50;

    private final JFrame padre;
    private final GestorRegistros datos;
    private final Metadata meta;
    private final ModeloTablaRegistros modelo = new ModeloTablaRegistros();
    private final JTable tabla = new JTable(modelo);
    private final JComboBox<String> cmbCampo = new JComboBox<>();
    private final JTextField txtDesde = new JTextField(12);
    private final JTextField txtHasta = new JTextField(12);
    private final JCheckBox chkIndice = new JCheckBox("Usar índice", true);
    private final JLabel lblMetricas = new JLabel(" ");
    private final JLabel lblPagina = new JLabel(" ");

    // Estado de la paginación: o se listan TODOS (por offsets de inicio de página),
    // o se muestran los resultados de una búsqueda (por posición en la lista de offsets).
    private List<Long> resultados = null;                 // null = modo "todos"
    private final List<Long> iniciosDePagina = new ArrayList<>();
    private int pagina = 0;
    private long siguiente = -1;

    public DlgRegistros(JFrame padre, GestorRegistros datos) {
        super(padre, "Registros de " + datos.metadata().nombre(), true);
        this.padre = padre;
        this.datos = datos;
        this.meta = datos.metadata();
        for (Campo c : meta.campos()) {
            cmbCampo.addItem(c.nombre() + (datos.indices().tieneIndice(c.id()) ? "  (índice)" : ""));
        }

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.LEFT));
        boton(acciones, "Introducir", this::introducir);
        boton(acciones, "Modificar", this::modificar);
        boton(acciones, "Borrar", this::borrar);
        boton(acciones, "Borrar todos los resultados", this::borrarResultados);
        boton(acciones, "Cargar CSV...", this::cargarCSV);
        boton(acciones, "Exportar...", this::exportar);

        JPanel busqueda = new JPanel(new FlowLayout(FlowLayout.LEFT));
        busqueda.add(new JLabel("Buscar en"));
        busqueda.add(cmbCampo);
        busqueda.add(new JLabel("desde"));
        busqueda.add(txtDesde);
        busqueda.add(new JLabel("hasta (vacío = exacta)"));
        busqueda.add(txtHasta);
        busqueda.add(chkIndice);
        boton(busqueda, "Buscar", this::buscar);
        boton(busqueda, "Comparar con y sin índice", this::comparar);
        boton(busqueda, "Ver todos", this::verTodos);

        JPanel arriba = new JPanel(new GridLayout(2, 1));
        arriba.add(acciones);
        arriba.add(busqueda);

        JPanel abajo = new JPanel(new BorderLayout());
        JPanel paginas = new JPanel(new FlowLayout(FlowLayout.LEFT));
        boton(paginas, "< Anterior", this::anterior);
        boton(paginas, "Siguiente >", this::siguientePagina);
        paginas.add(lblPagina);
        abajo.add(paginas, BorderLayout.WEST);
        lblMetricas.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        abajo.add(lblMetricas, BorderLayout.SOUTH);

        add(arriba, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(abajo, BorderLayout.SOUTH);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        setSize(1200, 650);
        setLocationRelativeTo(padre);
        ejecutar(this::verTodos);
    }

    private interface Accion {
        void ejecutar() throws Exception;
    }

    private void boton(JPanel panel, String texto, Accion accion) {
        JButton b = new JButton(texto);
        b.addActionListener(e -> ejecutar(accion));
        panel.add(b);
    }

    // La misma red de seguridad de la ventana principal: ningún error tumba la aplicación.
    private void ejecutar(Accion accion) {
        try {
            accion.ejecutar();
        } catch (ErrorBD e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "No se pudo", JOptionPane.WARNING_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ---------- LISTAR (paginado) ----------

    private void verTodos() throws Exception {
        resultados = null;
        iniciosDePagina.clear();
        iniciosDePagina.add(datos.primerOffset());
        pagina = 0;
        lblMetricas.setText(String.format("Todos los registros · activos: %,d", datos.activos()));
        mostrarPagina();
    }

    private void mostrarPagina() throws Exception {
        List<String> columnas = new ArrayList<>();
        for (Campo c : meta.campos()) {
            columnas.add(c.nombre());
        }
        if (resultados == null) {
            GestorRegistros.Pagina p = datos.pagina(iniciosDePagina.get(pagina), POR_PAGINA);
            siguiente = p.siguiente();
            modelo.mostrar(columnas, p.offsets(), p.valores());
            lblPagina.setText("  Página " + (pagina + 1) + (siguiente < 0 ? " (última)" : ""));
        } else {
            List<Long> offs = new ArrayList<>();
            List<Object[]> filas = new ArrayList<>();
            int desde = pagina * POR_PAGINA;
            for (int i = desde; i < Math.min(desde + POR_PAGINA, resultados.size()); i++) {
                offs.add(resultados.get(i));
                filas.add(datos.leer(resultados.get(i)));
            }
            modelo.mostrar(columnas, offs, filas);
            int total = Math.max(1, (resultados.size() + POR_PAGINA - 1) / POR_PAGINA);
            lblPagina.setText("  Página " + (pagina + 1) + " de " + total + " · " + resultados.size() + " resultados");
        }
    }

    private void anterior() throws Exception {
        if (pagina > 0) {
            pagina--;
            mostrarPagina();
        }
    }

    private void siguientePagina() throws Exception {
        if (resultados == null) {
            if (siguiente >= 0) {
                if (iniciosDePagina.size() == pagina + 1) {
                    iniciosDePagina.add(siguiente);
                }
                pagina++;
                mostrarPagina();
            }
        } else if ((pagina + 1) * POR_PAGINA < resultados.size()) {
            pagina++;
            mostrarPagina();
        }
    }

    private void refrescar() throws Exception {
        if (resultados == null) {
            mostrarPagina();
        } else {
            resultados.removeIf(off -> {
                try {
                    datos.leer(off);
                    return false;
                } catch (Exception e) {
                    return true;
                }
            });
            if (pagina * POR_PAGINA >= Math.max(1, resultados.size())) {
                pagina = Math.max(0, pagina - 1);
            }
            mostrarPagina();
        }
    }

    // ---------- INTRODUCIR, MODIFICAR, BORRAR ----------

    private void introducir() {
        DlgRegistro.mostrar(padre, "Introducir registro", meta, null, valores -> {
            long off = datos.insertar(valores);
            lblMetricas.setText("Registro guardado en el offset " + off);
        });
        ejecutar(this::refrescar);
    }

    private int filaSeleccionada() throws ErrorBD {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            throw new ErrorBD("Seleccione un registro en la tabla");
        }
        return fila;
    }

    private void modificar() throws Exception {
        int fila = filaSeleccionada();
        long offset = modelo.offsetEn(fila);
        DlgRegistro.mostrar(padre, "Modificar registro", meta, modelo.valoresEn(fila), valores -> {
            long nuevo = datos.modificar(offset, valores);
            if (resultados != null && nuevo != offset) {
                resultados.set(resultados.indexOf(offset), nuevo);
            }
            lblMetricas.setText(nuevo == offset ? "Modificado en el mismo lugar (offset " + offset + ")"
                    : "El registro no cabía: se movió del offset " + offset + " al " + nuevo
                    + " y se actualizaron sus índices");
        });
        refrescar();
    }

    private void borrar() throws Exception {
        long offset = modelo.offsetEn(filaSeleccionada());
        if (JOptionPane.showConfirmDialog(this, "¿Borrar el registro del offset " + offset + "?",
                "Borrar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            datos.borrar(offset);
            lblMetricas.setText("Borrado: su espacio pasó a la avail list");
            refrescar();
        }
    }

    // Borrado masivo: borra todos los registros de la búsqueda actual (por ejemplo, las reservas canceladas).
    private void borrarResultados() throws Exception {
        if (resultados == null || resultados.isEmpty()) {
            throw new ErrorBD("Primero haga una búsqueda; se borrarán sus resultados");
        }
        if (JOptionPane.showConfirmDialog(this, "¿Borrar los " + resultados.size() + " registros encontrados?",
                "Borrado masivo", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        long inicio = System.nanoTime();
        int borrados = 0;
        List<String> rechazos = new ArrayList<>();
        for (long off : new ArrayList<>(resultados)) {
            try {
                datos.borrar(off);
                borrados++;
            } catch (ErrorBD e) {
                if (rechazos.size() < 5) {
                    rechazos.add(e.getMessage());
                }
            }
        }
        refrescar();
        lblMetricas.setText(String.format("Borrados %,d registros en %.1f s", borrados, (System.nanoTime() - inicio) / 1e9));
        if (!rechazos.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Algunos no se borraron:\n" + String.join("\n", rechazos));
        }
    }

    // ---------- BUSCAR Y COMPARAR ----------

    private Campo campoElegido() {
        return meta.campos().get(cmbCampo.getSelectedIndex());
    }

    private Object[] rango() throws ErrorBD {
        Campo c = campoElegido();
        Object desde = DlgRegistro.convertir(c, txtDesde.getText());
        Object hasta = txtHasta.getText().isBlank() ? desde : DlgRegistro.convertir(c, txtHasta.getText());
        return new Object[]{desde, hasta};
    }

    private void buscar() throws Exception {
        Object[] r = rango();
        GestorRegistros.Resultado res = datos.buscar(campoElegido().id(), r[0], r[1], chkIndice.isSelected());
        resultados = new ArrayList<>(res.offsets());
        pagina = 0;
        mostrarPagina();
        lblMetricas.setText((res.conIndice() ? "CON índice  ·  " : "SIN índice (secuencial)  ·  ") + res.metricas());
    }

    // La pantalla de comparación: la misma búsqueda con índice y sin índice, lado a lado.
    private void comparar() throws Exception {
        Campo c = campoElegido();
        if (!datos.indices().tieneIndice(c.id())) {
            throw new ErrorBD("El campo " + c.nombre() + " no tiene índice: defina uno en el menú Campos para comparar");
        }
        Object[] r = rango();
        GestorRegistros.Resultado con = datos.buscar(c.id(), r[0], r[1], true);
        GestorRegistros.Resultado sin = datos.buscar(c.id(), r[0], r[1], false);
        String t = String.format("<html><table cellpadding=6 border=1>"
                + "<tr><th></th><th>CON índice (árbol B)</th><th>SIN índice (secuencial)</th></tr>"
                + "<tr><td>Registros leídos</td><td>%,d</td><td>%,d</td></tr>"
                + "<tr><td>Nodos visitados</td><td>%,d</td><td>%,d</td></tr>"
                + "<tr><td>Resultados</td><td>%,d</td><td>%,d</td></tr>"
                + "<tr><td>Tiempo</td><td>%.2f ms</td><td>%.2f ms</td></tr></table>"
                + "<br>Búsqueda: %s entre %s y %s</html>",
                con.metricas().registrosLeidos, sin.metricas().registrosLeidos,
                con.metricas().nodosVisitados, sin.metricas().nodosVisitados,
                con.metricas().resultados, sin.metricas().resultados,
                con.metricas().milisegundos(), sin.metricas().milisegundos(),
                c.nombre(), r[0], r[1]);
        JOptionPane.showMessageDialog(this, t, "Comparación con y sin índice", JOptionPane.INFORMATION_MESSAGE);
        resultados = new ArrayList<>(con.offsets());
        pagina = 0;
        mostrarPagina();
    }

    // ---------- CARGAR Y EXPORTAR ----------

    private void cargarCSV() throws Exception {
        JFileChooser elegir = new JFileChooser(new File("datos"));
        elegir.setFileFilter(new FileNameExtensionFilter("Archivos CSV (*.csv)", "csv"));
        if (elegir.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        CargaCSV.Resultado r = CargaCSV.cargar(elegir.getSelectedFile(), datos);
        String texto = String.format("Cargados: %,d%nRechazados: %,d%nTiempo: %.1f s", r.cargados(), r.rechazados(), r.segundos());
        if (!r.errores().isEmpty()) {
            texto += "\n\nPrimeros rechazos:\n" + String.join("\n", r.errores().subList(0, Math.min(15, r.errores().size())));
        }
        JOptionPane.showMessageDialog(this, texto, "Carga de " + elegir.getSelectedFile().getName(), JOptionPane.INFORMATION_MESSAGE);
        verTodos();
    }

    // Exporta el archivo completo o los resultados de la búsqueda actual, en flujo.
    private void exportar() throws Exception {
        String[] formatos = {"JSON", "XML + XSD"};
        int f = JOptionPane.showOptionDialog(this, resultados == null ? "Se exportará el archivo completo."
                : "Se exportarán los " + resultados.size() + " resultados de la búsqueda.",
                "Exportar", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, formatos, formatos[0]);
        if (f < 0) {
            return;
        }
        Exportador.Formato formato = f == 0 ? Exportador.Formato.JSON : Exportador.Formato.XML;
        JFileChooser elegir = new JFileChooser(new File("datos"));
        elegir.setSelectedFile(new File(meta.nombre() + (f == 0 ? ".json" : ".xml")));
        if (elegir.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File destino = elegir.getSelectedFile();
        long escritos;
        try (Exportador ex = new Exportador(formato, meta, destino)) {
            if (resultados == null) {
                datos.almacen().recorrer((off, valores) -> ex.escribir(valores));
            } else {
                for (long off : resultados) {
                    ex.escribir(datos.leer(off));
                }
            }
            escritos = ex.escritos();
        }
        String mensaje = "Exportados " + escritos + " registros a " + destino.getName();
        if (formato == Exportador.Formato.XML) {
            String xsd = Exportador.generarXSD(meta);
            File archivoXsd = new File(destino.getParentFile(), meta.nombre() + ".xsd");
            java.nio.file.Files.writeString(archivoXsd.toPath(), xsd);
            String error = Exportador.validarXML(destino, xsd);
            mensaje += "\nEsquema: " + archivoXsd.getName()
                    + "\nValidación del XML contra el XSD: " + (error == null ? "VÁLIDO ✔" : "inválido: " + error);
        }
        JOptionPane.showMessageDialog(this, mensaje);
    }
}
