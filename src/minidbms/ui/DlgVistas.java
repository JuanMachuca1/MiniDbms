package minidbms.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import minidbms.almacenamiento.Encabezado;
import minidbms.nucleo.ArchivoBD;
import minidbms.nucleo.GestorRegistros;

// Las tres vistas del enunciado, más los indicadores de espacio:
// - Avail list: los huecos en el orden de la lista, con posición y tamaño.
// - Mapa del archivo: el archivo como una franja, con registros activos y huecos en su posición real.
// - Árbol B: los nodos por nivel con sus llaves (los primeros niveles).
public class DlgVistas extends JDialog {

    public DlgVistas(JFrame padre, ArchivoBD archivo) throws Exception {
        super(padre, "Vistas de " + archivo.nombre(), true);
        GestorRegistros datos = archivo.datos();
        Encabezado e = archivo.encabezado();
        JTabbedPane pestanas = new JTabbedPane();

        // Indicadores de espacio
        long zona = e.finDatos - e.inicioDatos;
        double fragmentacion = zona == 0 ? 0 : 100.0 * (e.bytesLibres + e.bytesRelleno) / zona;
        JLabel indicadores = new JLabel(String.format(
                "  Tamaño total: %,d bytes  ·  Registros activos: %,d  ·  Huecos: %,d  ·  Bytes libres: %,d"
                + "  ·  Relleno: %,d  ·  Fragmentación: %.1f %%  ·  Política: %s (mínimo %d)",
                archivo.ruta().length(), e.registrosActivos, e.cantidadHuecos, e.bytesLibres,
                e.bytesRelleno, fragmentacion, e.politica, e.tamMinHueco));

        // Avail list
        StringBuilder lista = new StringBuilder("Cabeza: ").append(e.cabezaAvail).append("\n\n");
        List<long[]> huecos = datos.almacen().avail().listar();
        int n = 0;
        for (long[] h : huecos) {
            lista.append(String.format("%4d. offset %,12d   tamaño %,8d bytes%n", ++n, h[0], h[1]));
            if (n == 2000) {
                lista.append("… (").append(huecos.size() - n).append(" más)\n");
                break;
            }
        }
        if (huecos.isEmpty()) {
            lista.append("(vacía: no hay huecos)\n");
        }
        pestanas.addTab("Avail list", new JScrollPane(texto(lista.toString())));

        // Mapa del archivo
        List<long[]> bloques = datos.almacen().mapa(20000);
        pestanas.addTab("Mapa del archivo", new JScrollPane(new Mapa(bloques, e.inicioDatos, e.finDatos)));

        // Árbol B
        JPanel arbol = new JPanel(new BorderLayout());
        JComboBox<String> cmb = new JComboBox<>();
        for (String s : datos.indices().nombresIndices()) {
            cmb.addItem(s);
        }
        JTextArea dibujo = texto("");
        cmb.addActionListener(ev -> dibujo.setText(cmb.getSelectedIndex() < 0 ? ""
                : datos.indices().dibujar(cmb.getSelectedIndex(), 6)));
        if (cmb.getItemCount() > 0) {
            cmb.setSelectedIndex(0);
        }
        arbol.add(cmb, BorderLayout.NORTH);
        arbol.add(new JScrollPane(dibujo), BorderLayout.CENTER);
        pestanas.addTab("Árbol B", arbol);

        add(indicadores, BorderLayout.NORTH);
        add(pestanas, BorderLayout.CENTER);
        setSize(1100, 600);
        setLocationRelativeTo(padre);
    }

    private static JTextArea texto(String s) {
        JTextArea t = new JTextArea(s);
        t.setEditable(false);
        t.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        return t;
    }

    // Dibuja el archivo como franjas de 1,000 píxeles: verde = registro activo, rojo = hueco.
    // El ancho de cada bloque es proporcional a su tamaño real en bytes.
    private static final class Mapa extends JPanel {

        private static final int ANCHO = 1000;
        private static final int ALTO_FILA = 22;
        private final List<long[]> bloques;
        private final long inicio;
        private final double bytesPorPixel;
        private final int filas;

        Mapa(List<long[]> bloques, long inicio, long fin) {
            this.bloques = bloques;
            this.inicio = inicio;
            long total = Math.max(1, fin - inicio);
            this.filas = (int) Math.min(20, Math.max(1, total / 20000 + 1));
            this.bytesPorPixel = (double) total / (ANCHO * filas);
            setPreferredSize(new Dimension(ANCHO + 20, filas * (ALTO_FILA + 6) + 40));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            for (long[] b : bloques) {
                double x0 = (b[0] - inicio) / bytesPorPixel;
                double x1 = (b[0] + b[1] - inicio) / bytesPorPixel;
                for (int f = 0; f < filas; f++) {
                    double a = Math.max(x0, f * ANCHO);
                    double z = Math.min(x1, (f + 1) * ANCHO);
                    if (z > a) {
                        g.setColor(b[2] == 1 ? new Color(46, 139, 87) : new Color(200, 50, 50));
                        g.fillRect(10 + (int) (a - f * ANCHO), 10 + f * (ALTO_FILA + 6),
                                Math.max(1, (int) Math.ceil(z - a)), ALTO_FILA);
                    }
                }
            }
            g.setColor(Color.DARK_GRAY);
            g.drawString(String.format("Verde: registro activo · Rojo: hueco · %,.0f bytes por píxel · %d bloques",
                    bytesPorPixel, bloques.size()), 10, filas * (ALTO_FILA + 6) + 28);
        }
    }
}
