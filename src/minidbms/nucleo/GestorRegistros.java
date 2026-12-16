package minidbms.nucleo;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import minidbms.comun.ErrorBD;
import minidbms.comun.Metricas;
import minidbms.indices.GestorIndices;
import minidbms.indices.Llave;
import minidbms.metadata.Campo;
import minidbms.metadata.LlaveForanea;
import minidbms.metadata.Metadata;
import minidbms.metadata.TipoDato;
import minidbms.registros.AlmacenRegistros;

// Las operaciones con registros de un archivo abierto, completas:
// valida los valores, la llave primaria única y las llaves foráneas, escribe en el archivo
// (AlmacenRegistros, con su avail list) y mantiene al día todos los índices (GestorIndices).
// La ventana de registros solo habla con esta clase.
public class GestorRegistros {

    // Una página de registros: sus offsets, sus valores y dónde sigue la próxima página (-1 = no hay).
    public record Pagina(List<Long> offsets, List<Object[]> valores, long siguiente) {
    }

    // El resultado de una búsqueda: los offsets encontrados y sus métricas.
    public record Resultado(List<Long> offsets, Metricas metricas, boolean conIndice) {
    }

    private final ArchivoBD archivo;
    private final Metadata meta;
    private final AlmacenRegistros almacen;
    private final GestorIndices indices;
    private final List<ArchivoBD> relacionados = new ArrayList<>();

    GestorRegistros(ArchivoBD archivo, AlmacenRegistros almacen, GestorIndices indices) {
        this.archivo = archivo;
        this.meta = archivo.metadata();
        this.almacen = almacen;
        this.indices = indices;
    }

    public Metadata metadata() {
        return meta;
    }

    public AlmacenRegistros almacen() {
        return almacen;
    }

    public GestorIndices indices() {
        return indices;
    }

    // ---------- INSERTAR, BORRAR, MODIFICAR ----------

    // Valida todo ANTES de escribir el primer byte; así una operación inválida nunca deja el archivo a medias.
    public long insertar(Object[] valores) throws Exception {
        Object[] v = preparar(valores);
        indices.sincronizar();
        indices.verificarUnicos(v, -1);
        validarForaneas(v);
        archivo.marcarSucio();
        long offset = almacen.insertar(v);
        indices.agregar(v, offset);
        return offset;
    }

    public void borrar(long offset) throws Exception {
        Object[] v = almacen.leer(offset);
        indices.sincronizar();
        validarNoReferenciado(v);
        archivo.marcarSucio();
        indices.quitar(v, offset);
        almacen.borrar(offset);
    }

    public long modificar(long offset, Object[] valores) throws Exception {
        Object[] viejos = almacen.leer(offset);
        Object[] nuevos = preparar(valores);
        indices.sincronizar();
        indices.verificarUnicos(nuevos, offset);
        validarForaneas(nuevos);
        int pk = posicion(meta.llavePrimaria().id());
        if (!Objects.equals(viejos[pk], nuevos[pk])) {
            validarNoReferenciado(viejos);      // cambiar la PK: nadie debe apuntar a la vieja
        }
        archivo.marcarSucio();
        long nuevo = almacen.modificar(offset, nuevos);
        indices.actualizar(viejos, offset, nuevos, nuevo);
        return nuevo;
    }

    public Object[] leer(long offset) throws Exception {
        return almacen.leer(offset);
    }

    // ---------- LISTAR Y BUSCAR ----------

    public long activos() {
        return archivo.encabezado().registrosActivos;
    }

    // Vuelve a construir todos los índices recorriendo el archivo de datos (opción "Reconstruir índices").
    public void reconstruirIndices() throws Exception {
        indices.abrir(false);
    }

    public long primerOffset() {
        return archivo.encabezado().inicioDatos;
    }

    // Una página: nunca hay más de "cantidad" registros en memoria.
    public Pagina pagina(long desde, int cantidad) throws Exception {
        List<Long> offsets = new ArrayList<>();
        List<Object[]> valores = new ArrayList<>();
        long siguiente = almacen.recorrerDesde(desde, cantidad, null, (off, v) -> {
            offsets.add(off);
            valores.add(v);
        });
        return new Pagina(offsets, valores, siguiente);
    }

    // Búsqueda exacta (desde = hasta) o por rango. Con índice si el campo lo tiene y se pide;
    // si no, recorrido secuencial del archivo, registro por registro.
    public Resultado buscar(int idCampo, Object desde, Object hasta, boolean usarIndice) throws Exception {
        indices.sincronizar();
        if (new Llave(desde).compareTo(new Llave(hasta)) > 0) {
            throw new ErrorBD("El inicio del rango no puede ser mayor que el final");
        }
        Metricas m = new Metricas();
        List<Long> offsets;
        boolean conIndice = usarIndice && indices.tieneIndice(idCampo);
        if (conIndice) {
            offsets = indices.buscar(idCampo, desde, hasta, m);
            m.registrosLeidos += offsets.size();     // cada resultado se lee del disco para mostrarlo
        } else {
            int pos = posicion(idCampo);
            Llave a = new Llave(desde);
            Llave b = new Llave(hasta);
            List<Long> encontrados = new ArrayList<>();
            almacen.recorrerDesde(primerOffset(), Integer.MAX_VALUE, m, (off, v) -> {
                if (v[pos] != null) {
                    Llave k = new Llave(v[pos]);
                    if (k.compareTo(a) >= 0 && k.compareTo(b) <= 0) {
                        encontrados.add(off);
                    }
                }
            });
            offsets = encontrados;
        }
        m.resultados = offsets.size();
        m.terminar();
        return new Resultado(offsets, m, conIndice);
    }

    // ---------- VALIDACIONES ----------

    // Aplica valores por defecto y revisa obligatorios, tipos y longitudes.
    private Object[] preparar(Object[] valores) throws ErrorBD {
        List<Campo> campos = meta.campos();
        if (valores.length != campos.size()) {
            throw new ErrorBD("El registro tiene " + valores.length + " valores y el archivo "
                    + campos.size() + " campos");
        }
        Object[] v = valores.clone();
        for (int i = 0; i < campos.size(); i++) {
            Campo c = campos.get(i);
            if (v[i] == null && c.valorPorDefecto() != null) {
                v[i] = c.valorPorDefecto();
            }
            if (v[i] == null) {
                if (c.obligatorio()) {
                    throw new ErrorBD("El campo " + c.nombre() + " es obligatorio");
                }
                continue;
            }
            if (!claseDe(c.tipo()).isInstance(v[i])) {
                throw new ErrorBD("El valor de " + c.nombre() + " no es de tipo " + c.tipo());
            }
            if (v[i] instanceof String s && s.codePointCount(0, s.length()) > c.longMax()) {
                throw new ErrorBD("El campo " + c.nombre() + " admite hasta " + c.longMax()
                        + " caracteres y tiene " + s.codePointCount(0, s.length()));
            }
        }
        return v;
    }

    private static Class<?> claseDe(TipoDato tipo) {
        return switch (tipo) {
            case ENTERO -> Long.class;
            case DECIMAL -> Double.class;
            case TEXTO -> String.class;
            case FECHA -> LocalDate.class;
            case BOOLEANO -> Boolean.class;
        };
    }

    // Integridad referencial al insertar o modificar: el valor debe existir en la PK del archivo referido.
    private void validarForaneas(Object[] v) throws Exception {
        for (LlaveForanea f : meta.foraneas()) {
            Object valor = v[posicion(f.idCampo())];
            if (valor == null) {
                continue;
            }
            GestorRegistros otro = relacionado(f.archivoReferido());
            int pkOtro = otro.meta.llavePrimaria().id();
            if (otro.indices.buscar(pkOtro, valor, valor, new Metricas()).isEmpty()) {
                throw new ErrorBD("No existe " + valor + " en " + f.archivoReferido()
                        + " (llave foránea " + meta.campoPorId(f.idCampo()).nombre() + ")");
            }
        }
    }

    // Integridad referencial al borrar (o cambiar la PK): ningún registro de otro archivo puede apuntarle.
    private void validarNoReferenciado(Object[] v) throws Exception {
        Object pk = v[posicion(meta.llavePrimaria().id())];
        for (String nombre : archivo.archivosDeLaCarpeta()) {
            ArchivoBD otroArchivo;
            try {
                otroArchivo = abrirRelacionado(nombre);
            } catch (Exception e) {
                continue;       // un archivo dañado o ajeno de la carpeta no puede apuntarnos
            }
            for (LlaveForanea f : otroArchivo.metadata().foraneas()) {
                if (!f.archivoReferido().equalsIgnoreCase(archivo.nombre())) {
                    continue;
                }
                GestorRegistros otro = relacionado(nombre);
                Resultado r = otro.buscar(f.idCampo(), pk, pk, true);
                if (!r.offsets().isEmpty()) {
                    throw new ErrorBD("No se puede: " + r.offsets().size() + " registro(s) de " + nombre
                            + " apuntan a " + pk + " (campo "
                            + otro.meta.campoPorId(f.idCampo()).nombre() + ")");
                }
            }
        }
    }

    // Abre (una sola vez) otro archivo de la misma carpeta, para validar llaves foráneas.
    GestorRegistros relacionado(String nombre) throws Exception {
        if (nombre.equalsIgnoreCase(archivo.nombre())) {
            return this;
        }
        try {
            return abrirRelacionado(nombre).datos();
        } catch (ErrorBD e) {
            throw new ErrorBD(nombre + ": " + e.getMessage());
        }
    }

    private ArchivoBD abrirRelacionado(String nombre) throws Exception {
        if (nombre.equalsIgnoreCase(archivo.nombre())) {
            return archivo;
        }
        for (ArchivoBD a : relacionados) {
            if (a.nombre().equalsIgnoreCase(nombre)) {
                return a;
            }
        }
        File f = new File(archivo.ruta().getAbsoluteFile().getParentFile(), nombre + ArchivoBD.EXTENSION);
        if (!f.isFile()) {
            throw new ErrorBD("No se encuentra el archivo referido " + nombre + " en la carpeta");
        }
        ArchivoBD a = ArchivoBD.abrir(f);
        relacionados.add(a);
        return a;
    }

    public int posicion(int idCampo) throws ErrorBD {
        List<Campo> campos = meta.campos();
        for (int p = 0; p < campos.size(); p++) {
            if (campos.get(p).id() == idCampo) {
                return p;
            }
        }
        throw new ErrorBD("No existe un campo con id " + idCampo);
    }

    // Al cerrar: guarda los índices de este archivo y cierra los archivos relacionados que abrió.
    void cerrar() throws Exception {
        for (ArchivoBD a : relacionados) {
            a.close();
        }
        relacionados.clear();
        if (indices.hayCambios()) {
            indices.guardar();
        }
    }
}
