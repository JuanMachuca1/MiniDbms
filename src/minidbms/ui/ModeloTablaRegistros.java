package minidbms.ui;

import java.util.ArrayList;
import java.util.List;
import javax.swing.table.AbstractTableModel;
import minidbms.metadata.Valores;

// Le dice a una tabla qué mostrar: una página de registros (nunca el archivo completo).
// La primera columna es el offset del registro, su dirección en el archivo.
public class ModeloTablaRegistros extends AbstractTableModel {

    private List<String> columnas = new ArrayList<>();
    private List<Long> offsets = new ArrayList<>();
    private List<Object[]> filas = new ArrayList<>();

    public void mostrar(List<String> columnas, List<Long> offsets, List<Object[]> filas) {
        this.columnas = columnas;
        this.offsets = offsets;
        this.filas = filas;
        fireTableStructureChanged();
    }

    public long offsetEn(int fila) {
        return offsets.get(fila);
    }

    public Object[] valoresEn(int fila) {
        return filas.get(fila);
    }

    @Override
    public int getRowCount() {
        return filas.size();
    }

    @Override
    public int getColumnCount() {
        return columnas.size() + 1;
    }

    @Override
    public String getColumnName(int columna) {
        return columna == 0 ? "Offset" : columnas.get(columna - 1);
    }

    @Override
    public Object getValueAt(int fila, int columna) {
        if (columna == 0) {
            long off = offsets.get(fila);
            return off < 0 ? "—" : off;
        }
        Object[] v = filas.get(fila);
        return v == null || columna - 1 >= v.length ? "" : Valores.aTexto(v[columna - 1]);
    }
}
