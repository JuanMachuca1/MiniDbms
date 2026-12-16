package minidbms.indices;

import ArbolB.ArbolB;
import ArbolB.EntradaIndice;
import ArbolB.NodoB;
import ArbolB.PersistenciaArbolB;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import minidbms.comun.ErrorBD;
import minidbms.comun.Metricas;
import minidbms.metadata.Campo;
import minidbms.metadata.DefIndice;
import minidbms.metadata.Metadata;
import minidbms.registros.AlmacenRegistros;

// Une los índices definidos en la metadata (DefIndice) con los árboles B de Elian.
// - Al abrir: carga cada árbol de su archivo .midx o, si no se puede confiar en él, lo reconstruye
//   recorriendo el archivo de datos.
// - En cada insertar, borrar o modificar: actualiza todos los árboles.
// - Al cerrar: guarda cada árbol en su .midx.
// Los árboles completos viven en memoria (lo permite el enunciado); los registros no.
public class GestorIndices {

    // Un índice abierto: su definición y su árbol.
    private static final class Indice {
        final DefIndice def;
        final int posicion;          // posición del campo dentro del registro
        final ArbolB<Llave> arbol;

        Indice(DefIndice def, int posicion, ArbolB<Llave> arbol) {
            this.def = def;
            this.posicion = posicion;
            this.arbol = arbol;
        }
    }

    private final File carpeta;
    private final Metadata meta;
    private final AlmacenRegistros almacen;
    private final List<Indice> indices = new ArrayList<>();
    private boolean cambiados = false;

    public GestorIndices(File carpeta, Metadata meta, AlmacenRegistros almacen) {
        this.carpeta = carpeta;
        this.meta = meta;
        this.almacen = almacen;
    }

    // ---------- ABRIR, RECONSTRUIR Y GUARDAR ----------

    // confiarEnArchivos = false cuando el archivo se cerró mal (bandera "sucio"):
    // entonces todos los índices se reconstruyen desde los datos.
    public void abrir(boolean confiarEnArchivos) throws Exception {
        indices.clear();
        for (DefIndice def : meta.indices()) {
            ArbolB<Llave> arbol = null;
            File f = new File(carpeta, def.archivo());
            if (confiarEnArchivos && f.isFile()) {
                try {
                    arbol = PersistenciaArbolB.cargar(f.toPath(), conversor(def));
                    if (arbol.getOrden() != def.orden() || arbol.esIndiceUnico() != def.unico()) {
                        arbol = null;   // cambiaron el orden o la clase del índice: reconstruir
                    }
                } catch (IOException e) {
                    arbol = null;       // .midx dañado o ajeno: reconstruir
                }
            }
            if (arbol == null) {
                arbol = reconstruir(def);
                cambiados = true;
            }
            indices.add(new Indice(def, posicionDe(def.idCampo()), arbol));
        }
    }

    // Vuelve a crear un árbol recorriendo el archivo de datos, registro por registro.
    private ArbolB<Llave> reconstruir(DefIndice def) throws Exception {
        ArbolB<Llave> arbol = new ArbolB<>(def.orden(), def.unico());
        int pos = posicionDe(def.idCampo());
        String campo = meta.campoPorId(def.idCampo()).nombre();
        almacen.recorrer((offset, valores) -> {
            if (valores[pos] != null && !arbol.insertar(new Llave(valores[pos]), offset)) {
                throw new ErrorBD("No se puede crear el índice único de " + campo
                        + ": el valor " + valores[pos] + " está repetido");
            }
        });
        return arbol;
    }

    // Si la metadata cambió (índice nuevo, quitado, otro orden), se pone al día.
    public void sincronizar() throws Exception {
        boolean igual = indices.size() == meta.indices().size();
        for (int i = 0; igual && i < indices.size(); i++) {
            igual = indices.get(i).def.equals(meta.indices().get(i));
        }
        if (!igual) {
            List<Indice> viejos = new ArrayList<>(indices);
            indices.clear();
            for (DefIndice def : meta.indices()) {
                Indice previo = null;
                for (Indice v : viejos) {
                    if (v.def.equals(def)) {
                        previo = v;
                    }
                }
                indices.add(previo != null ? previo
                        : new Indice(def, posicionDe(def.idCampo()), reconstruir(def)));
            }
            cambiados = true;
        }
        // Si se agregaron o quitaron campos (solo se permite sin registros), la posición del campo
        // dentro del registro pudo cambiar: se recalcula.
        for (int i = 0; i < indices.size(); i++) {
            Indice x = indices.get(i);
            int pos = posicionDe(x.def.idCampo());
            if (pos != x.posicion) {
                indices.set(i, new Indice(x.def, pos, x.arbol));
            }
        }
    }

    public void guardar() throws IOException, ErrorBD {
        for (Indice i : indices) {
            PersistenciaArbolB.guardar(new File(carpeta, i.def.archivo()).toPath(), i.arbol, conversor(i.def));
        }
        cambiados = false;
    }

    public boolean hayCambios() {
        return cambiados;
    }

    // ---------- MANTENER LOS ÍNDICES AL DÍA ----------

    // Antes de escribir: ningún índice único puede quedar con un valor repetido.
    public void verificarUnicos(Object[] valores, long offsetPropio) throws ErrorBD {
        for (Indice i : indices) {
            Object v = valores[i.posicion];
            if (i.def.unico() && v != null) {
                for (long off : buscar(i, v, v, new Metricas())) {
                    if (off != offsetPropio) {
                        throw new ErrorBD("Ya existe un registro con " + nombreCampo(i) + " = " + v);
                    }
                }
            }
        }
    }

    public void agregar(Object[] valores, long offset) {
        for (Indice i : indices) {
            if (valores[i.posicion] != null) {
                i.arbol.insertar(new Llave(valores[i.posicion]), offset);
            }
        }
        cambiados = true;
    }

    public void quitar(Object[] valores, long offset) {
        for (Indice i : indices) {
            if (valores[i.posicion] != null) {
                i.arbol.eliminar(new Llave(valores[i.posicion]), offset);
            }
        }
        cambiados = true;
    }

    // Un registro cambió de valores o de lugar: en cada índice, si cambió el valor o el offset,
    // se elimina la entrada vieja y se inserta la nueva (en un índice no único el offset es parte de la llave).
    public void actualizar(Object[] viejos, long offsetViejo, Object[] nuevos, long offsetNuevo) {
        for (Indice i : indices) {
            Object a = viejos[i.posicion];
            Object b = nuevos[i.posicion];
            boolean mismoValor = a == null ? b == null : a.equals(b);
            if (mismoValor && offsetViejo == offsetNuevo) {
                continue;
            }
            if (a != null) {
                i.arbol.eliminar(new Llave(a), offsetViejo);
            }
            if (b != null) {
                i.arbol.insertar(new Llave(b), offsetNuevo);
            }
        }
        cambiados = true;
    }

    // ---------- BUSCAR ----------

    public boolean tieneIndice(int idCampo) {
        return indice(idCampo) != null;
    }

    // Búsqueda exacta (desde = hasta) o por rango sobre un campo indexado.
    // Devuelve los offsets en orden, y cuenta los nodos visitados.
    public List<Long> buscar(int idCampo, Object desde, Object hasta, Metricas m) throws ErrorBD {
        Indice i = indice(idCampo);
        if (i == null) {
            throw new ErrorBD("El campo no tiene índice");
        }
        return buscar(i, desde, hasta, m);
    }

    private List<Long> buscar(Indice i, Object desde, Object hasta, Metricas m) {
        List<Long> offsets = new ArrayList<>();
        rango(i.arbol.getRaiz(), new Llave(desde), new Llave(hasta), m, offsets);
        return offsets;
    }

    // Recorrido en orden que entra SOLO a los hijos que pueden tener llaves del rango.
    // Hijo i: llaves entre la llave i-1 y la llave i. Se entra si la llave i-1 <= hasta y la llave i >= desde.
    private void rango(NodoB<Llave> nodo, Llave desde, Llave hasta, Metricas m, List<Long> salida) {
        m.nodosVisitados++;
        List<EntradaIndice<Llave>> llaves = nodo.getLlaves();
        int n = llaves.size();
        for (int k = 0; k <= n; k++) {
            if (!nodo.esHoja()) {
                boolean izquierdaOk = k == 0 || llaves.get(k - 1).getValor().compareTo(hasta) <= 0;
                boolean derechaOk = k == n || llaves.get(k).getValor().compareTo(desde) >= 0;
                if (izquierdaOk && derechaOk) {
                    rango(nodo.getHijos().get(k), desde, hasta, m, salida);
                }
            }
            if (k < n) {
                Llave v = llaves.get(k).getValor();
                if (v.compareTo(desde) >= 0 && v.compareTo(hasta) <= 0) {
                    salida.add(llaves.get(k).getOffset());
                }
                if (v.compareTo(hasta) > 0) {
                    return;     // el resto del nodo es mayor que el rango
                }
            }
        }
    }

    // ---------- PARA LA VISTA Y LA VERIFICACIÓN ----------

    public List<String> nombresIndices() throws ErrorBD {
        List<String> nombres = new ArrayList<>();
        for (Indice i : indices) {
            nombres.add(nombreCampo(i) + " (orden " + i.def.orden() + (i.def.unico() ? ", único)" : ", no único)"));
        }
        return nombres;
    }

    // El árbol por niveles, como texto (los primeros "maxNiveles" niveles).
    public String dibujar(int numero, int maxNiveles) {
        Indice i = indices.get(numero);
        StringBuilder s = new StringBuilder();
        List<NodoB<Llave>> nivel = List.of(i.arbol.getRaiz());
        for (int n = 1; n <= maxNiveles && !nivel.isEmpty(); n++) {
            s.append("Nivel ").append(n).append(" (").append(nivel.size()).append(" nodos): ");
            List<NodoB<Llave>> siguiente = new ArrayList<>();
            int mostrados = 0;
            for (NodoB<Llave> nodo : nivel) {
                if (mostrados++ < 12) {
                    s.append("[");
                    for (int k = 0; k < nodo.cantidadLlaves(); k++) {
                        s.append(k > 0 ? " " : "").append(nodo.getLlaves().get(k).getValor());
                    }
                    s.append("] ");
                }
                if (!nodo.esHoja()) {
                    siguiente.addAll(nodo.getHijos());
                }
            }
            if (nivel.size() > 12) {
                s.append("… (").append(nivel.size() - 12).append(" nodos más)");
            }
            s.append("\n");
            nivel = siguiente;
        }
        return s.toString();
    }

    // Verificar integridad: cada entrada de cada índice debe apuntar a un registro activo con esa llave.
    public String verificar() throws Exception {
        StringBuilder s = new StringBuilder();
        int errores = 0;
        for (Indice i : indices) {
            List<EntradaIndice<Llave>> entradas = new ArrayList<>();
            juntar(i.arbol.getRaiz(), entradas);
            int malos = 0;
            for (EntradaIndice<Llave> e : entradas) {
                try {
                    Object[] valores = almacen.leer(e.getOffset());
                    if (!e.getValor().valor().equals(valores[i.posicion])) {
                        malos++;
                    }
                } catch (ErrorBD ex) {
                    malos++;
                }
            }
            errores += malos;
            s.append(nombreCampo(i)).append(": ").append(entradas.size()).append(" entradas, ")
                    .append(malos == 0 ? "todas correctas" : malos + " incorrectas")
                    .append(i.arbol.verificarIntegridad() ? "; estructura del árbol correcta" : "; ¡estructura del árbol inválida!")
                    .append("\n");
        }
        return (errores == 0 ? "✔ Integridad correcta\n\n" : "✘ Se encontraron " + errores + " problemas\n\n") + s;
    }

    private void juntar(NodoB<Llave> nodo, List<EntradaIndice<Llave>> salida) {
        salida.addAll(nodo.getLlaves());
        if (!nodo.esHoja()) {
            for (NodoB<Llave> h : nodo.getHijos()) {
                juntar(h, salida);
            }
        }
    }

    // ---------- AYUDANTES ----------

    private Indice indice(int idCampo) {
        for (Indice i : indices) {
            if (i.def.idCampo() == idCampo) {
                return i;
            }
        }
        return null;
    }

    private int posicionDe(int idCampo) throws ErrorBD {
        List<Campo> campos = meta.campos();
        for (int p = 0; p < campos.size(); p++) {
            if (campos.get(p).id() == idCampo) {
                return p;
            }
        }
        throw new ErrorBD("No existe un campo con id " + idCampo);
    }

    private String nombreCampo(Indice i) throws ErrorBD {
        return meta.campoPorId(i.def.idCampo()).nombre();
    }

    private ConversorLlave conversor(DefIndice def) throws ErrorBD {
        return new ConversorLlave(meta.campoPorId(def.idCampo()).tipo());
    }
}
