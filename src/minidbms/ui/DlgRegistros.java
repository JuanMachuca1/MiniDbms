/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JDialog.java to edit this template
 */
package minidbms.ui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import minidbms.carga.CargaCSV;
import minidbms.comun.ErrorBD;
import minidbms.exportacion.Exportador;
import minidbms.metadata.Campo;
import minidbms.metadata.Metadata;
import minidbms.nucleo.GestorRegistros;

/**
 *
 * @author juand
 */
public class DlgRegistros extends javax.swing.JDialog {

    
    private static final int POR_PAGINA = 50;

    @FunctionalInterface
    private interface Accion {
        void ejecutar() throws Exception;
    }

    private java.awt.Frame padre;
    private GestorRegistros datos;
    private Metadata meta;
    private final ModeloTablaRegistros modelo = new ModeloTablaRegistros();
    private List<Long> resultados = null;
    private final List<Long> iniciosDePagina = new ArrayList<>();
    private int pagina = 0;
    private long siguiente = -1;

    public DlgRegistros(java.awt.Frame padre, GestorRegistros datos) {
        super(padre, true);
        initComponents();
        this.padre = padre;
        this.datos = datos;
        this.meta = datos.metadata();
        setTitle("Registros de " + meta.nombre());
        tabla.setModel(modelo);
        for (Campo c : meta.campos()) {
            cmbCampo.addItem(c.nombre() + (datos.indices().tieneIndice(c.id()) ? "  (índice)" : ""));
        }
        setLocationRelativeTo(padre);
        ejecutar(this::verTodos);
    }
    /**
     * Creates new form DlgRegistros
     */
    
    
    
    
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
            lblPagina.setText("Página " + (pagina + 1) + (siguiente < 0 ? " (última)" : ""));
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
            lblPagina.setText("Página " + (pagina + 1) + " de " + total + " · " + resultados.size() + " resultados");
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
        if (resultados != null) {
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
        }
        mostrarPagina();
    }
    // ---------- INTRODUCIR, MODIFICAR, BORRAR ----------
    
     private void introducir() throws Exception {
        DlgRegistro.mostrar(padre, "Introducir registro", meta, null, valores -> {
            long off = datos.insertar(valores);
            lblMetricas.setText("Registro guardado en el offset " + off);
        });
        refrescar();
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
                    : "No cabía: se movió del offset " + offset + " al " + nuevo + " y se actualizaron sus índices");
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
                    + "\nValidación del XML contra el XSD: " + (error == null ? "VÁLIDO" : "inválido: " + error);
        }
        JOptionPane.showMessageDialog(this, mensaje);
    }

    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        tabla = new javax.swing.JTable();
        cmbCampo = new javax.swing.JComboBox<>();
        jLabel1 = new javax.swing.JLabel();
        txtDesde = new javax.swing.JTextField();
        txtHasta = new javax.swing.JTextField();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        chkIndice = new javax.swing.JCheckBox();
        lblPagina = new javax.swing.JLabel();
        lblMetricas = new javax.swing.JLabel();
        jButton1 = new javax.swing.JButton();
        jButton2 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();
        jButton4 = new javax.swing.JButton();
        jButton5 = new javax.swing.JButton();
        jButton6 = new javax.swing.JButton();
        jButton7 = new javax.swing.JButton();
        jButton8 = new javax.swing.JButton();
        jButton9 = new javax.swing.JButton();
        jButton10 = new javax.swing.JButton();
        jButton11 = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        tabla.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4"
            }
        ));
        tabla.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
        jScrollPane1.setViewportView(tabla);

        jLabel1.setText("Buacar en");

        jLabel2.setText("Desde");

        jLabel3.setText("Hasta");

        chkIndice.setSelected(true);
        chkIndice.setText("Usar Indice");
        chkIndice.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chkIndiceActionPerformed(evt);
            }
        });

        jButton1.setText("Introducir");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        jButton2.setText("Modifficar");
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        jButton3.setText("Borrar");
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        jButton4.setText("Borrar todos los resultados");
        jButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton4ActionPerformed(evt);
            }
        });

        jButton5.setText("Cargar CSV");
        jButton5.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton5ActionPerformed(evt);
            }
        });

        jButton6.setText("Exportar");
        jButton6.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton6ActionPerformed(evt);
            }
        });

        jButton7.setText("Buscar");
        jButton7.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton7ActionPerformed(evt);
            }
        });

        jButton8.setText("Comparar con o sin indices");
        jButton8.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton8ActionPerformed(evt);
            }
        });

        jButton9.setText("Ver todos");
        jButton9.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton9ActionPerformed(evt);
            }
        });

        jButton10.setText("anterior");
        jButton10.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton10ActionPerformed(evt);
            }
        });

        jButton11.setText("siguiente");
        jButton11.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton11ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(113, 113, 113)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jButton1)
                            .addComponent(jButton5))
                        .addGap(48, 48, 48)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jButton6)
                            .addComponent(jButton2)))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(80, 80, 80)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(jButton10)
                                .addGap(18, 18, 18)
                                .addComponent(jButton11)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(lblPagina, javax.swing.GroupLayout.PREFERRED_SIZE, 70, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(157, 157, 157)
                                .addComponent(lblMetricas, javax.swing.GroupLayout.PREFERRED_SIZE, 84, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(25, 25, 25))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 602, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(0, 0, Short.MAX_VALUE))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGap(11, 11, 11)
                                .addComponent(jLabel1)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addGap(246, 246, 246)
                                        .addComponent(jButton3)
                                        .addGap(52, 52, 52)
                                        .addComponent(jButton4))
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addGap(42, 42, 42)
                                        .addComponent(cmbCampo, javax.swing.GroupLayout.PREFERRED_SIZE, 175, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(65, 65, 65)
                                        .addComponent(jLabel2)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                        .addComponent(txtDesde, javax.swing.GroupLayout.PREFERRED_SIZE, 53, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(jLabel3)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(txtHasta, javax.swing.GroupLayout.PREFERRED_SIZE, 88, javax.swing.GroupLayout.PREFERRED_SIZE)))))))
                .addContainerGap(84, Short.MAX_VALUE))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(136, 136, 136)
                .addComponent(chkIndice, javax.swing.GroupLayout.PREFERRED_SIZE, 84, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(89, 89, 89)
                .addComponent(jButton7)
                .addGap(18, 18, 18)
                .addComponent(jButton8)
                .addGap(18, 18, 18)
                .addComponent(jButton9)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(67, 67, 67)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jButton1)
                            .addComponent(jButton2)
                            .addComponent(jButton3)
                            .addComponent(jButton4))
                        .addGap(40, 40, 40)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jButton5)
                            .addComponent(jButton6))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 23, Short.MAX_VALUE)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtHasta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel3)
                            .addComponent(txtDesde, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel2)))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel1)
                            .addComponent(cmbCampo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addGap(29, 29, 29)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(chkIndice)
                    .addComponent(jButton7)
                    .addComponent(jButton8)
                    .addComponent(jButton9))
                .addGap(26, 26, 26)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 415, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                        .addComponent(lblMetricas, javax.swing.GroupLayout.DEFAULT_SIZE, 15, Short.MAX_VALUE)
                        .addComponent(lblPagina, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(jButton10)
                        .addComponent(jButton11)))
                .addContainerGap())
        );

        getContentPane().add(jPanel1, java.awt.BorderLayout.CENTER);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void chkIndiceActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chkIndiceActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_chkIndiceActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        ejecutar(this::introducir);
    }//GEN-LAST:event_jButton1ActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        ejecutar(this::modificar);
    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        ejecutar(this::borrar);
    }//GEN-LAST:event_jButton3ActionPerformed

    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
        ejecutar(this::borrarResultados);
    }//GEN-LAST:event_jButton4ActionPerformed

    private void jButton5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton5ActionPerformed
        ejecutar(this::cargarCSV);
    }//GEN-LAST:event_jButton5ActionPerformed

    private void jButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton6ActionPerformed
        ejecutar(this::exportar);
    }//GEN-LAST:event_jButton6ActionPerformed

    private void jButton7ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton7ActionPerformed
        ejecutar(this::buscar);
    }//GEN-LAST:event_jButton7ActionPerformed

    private void jButton8ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton8ActionPerformed
        ejecutar(this::comparar);
    }//GEN-LAST:event_jButton8ActionPerformed

    private void jButton9ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton9ActionPerformed
        ejecutar(this::verTodos);
    }//GEN-LAST:event_jButton9ActionPerformed

    private void jButton10ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton10ActionPerformed
        ejecutar(this::anterior);
    }//GEN-LAST:event_jButton10ActionPerformed

    private void jButton11ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton11ActionPerformed
        ejecutar(this::siguientePagina);
    }//GEN-LAST:event_jButton11ActionPerformed

    
    
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JCheckBox chkIndice;
    private javax.swing.JComboBox<String> cmbCampo;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton10;
    private javax.swing.JButton jButton11;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JButton jButton5;
    private javax.swing.JButton jButton6;
    private javax.swing.JButton jButton7;
    private javax.swing.JButton jButton8;
    private javax.swing.JButton jButton9;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JLabel lblMetricas;
    private javax.swing.JLabel lblPagina;
    private javax.swing.JTable tabla;
    private javax.swing.JTextField txtDesde;
    private javax.swing.JTextField txtHasta;
    // End of variables declaration//GEN-END:variables
}
