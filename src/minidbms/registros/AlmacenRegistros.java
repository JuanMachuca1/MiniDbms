/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms.registros;

import java.io.IOException;
import java.nio.ByteBuffer;
import minidbms.almacenamiento.ArchivoBinario;
import minidbms.almacenamiento.Encabezado;
import minidbms.comun.ErrorBD;
import minidbms.metadata.Metadata;
import minidbms.availlist.AvailList;

public class AlmacenRegistros {

    public static final byte ACTIVO = 'A';
    public static final byte BORRADO = '*';
    public static final int CABECERA = 9;     // tamTotal 4 + estado 1 + tamDatos 4
    public static final int COLA = 4;         // tamTotal repetido al final

    @FunctionalInterface
    public interface GuardarEncabezado {
        void guardar() throws IOException;
    }

    @FunctionalInterface
    public interface Visitante {
        void visitar(long offset, Object[] valores) throws Exception;
    }

    private final ArchivoBinario binario;
    private final Encabezado enc;
    private final Metadata meta;
    private final GuardarEncabezado guardarEncabezado;
    private final AvailList avail;

    public AlmacenRegistros(ArchivoBinario binario, Encabezado enc, Metadata meta,
            GuardarEncabezado guardarEncabezado) {
        this.binario = binario;
        this.enc = enc;
        this.meta = meta;
        this.guardarEncabezado = guardarEncabezado;
        this.avail = new AvailList(binario, enc);
    }

    public AvailList avail() {
        return avail;
    }
        // ---------- INSERTAR ----------

        public long insertar(Object[] valores) throws IOException, ErrorBD {
        byte[] datos = RegistroCodec.aBytes(meta.campos(), valores);
        int necesario = Math.max(Encabezado.HUECO_MINIMO_FISICO, CABECERA + datos.length + COLA);
        long offset;
        int tamTotal;
        long hueco = avail.buscarHueco(necesario);
        if (hueco == -1) {
            offset = enc.finDatos;
            tamTotal = necesario;
            enc.finDatos += tamTotal;
        } else {
            int tamHueco = avail.tamano(hueco);
            int sobrante = tamHueco - necesario;
            if (sobrante >= enc.tamMinHueco) {
                avail.achicar(hueco, sobrante);
                offset = hueco + sobrante;
                tamTotal = necesario;
            } else {
                avail.sacar(hueco);
                offset = hueco;
                tamTotal = tamHueco;
            }
        }
        escribirRegistro(offset, tamTotal, datos);
        enc.bytesRelleno += tamTotal - (CABECERA + datos.length + COLA);
        enc.registrosActivos++;
        guardarEncabezado.guardar();
        return offset;
    }

    private void escribirRegistro(long offset, int tamTotal, byte[] datos) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(tamTotal);
        b.putInt(tamTotal);
        b.put(ACTIVO);
        b.putInt(datos.length);
        b.put(datos);
        b.putInt(tamTotal - COLA, tamTotal);
        binario.escribir(offset, b.array());
    }
        // ---------- LEER ----------

    public Object[] leer(long offset) throws IOException, ErrorBD {
        ByteBuffer cab = leerCabecera(offset);
        int tamTotal = cab.getInt();
        byte estado = cab.get();
        int tamDatos = cab.getInt();
        if (estado != ACTIVO) {
            throw new ErrorBD("No hay un registro activo en el offset " + offset);
        }
        if (tamDatos < 0 || tamDatos > tamTotal - CABECERA - COLA) {
            throw new ErrorBD("Registro dañado en el offset " + offset);
        }
        byte[] datos = binario.leer(offset + CABECERA, tamDatos);
        return RegistroCodec.desdeBytes(meta.campos(), datos);
    }

    private ByteBuffer leerCabecera(long offset) throws IOException, ErrorBD {
        if (offset < enc.inicioDatos || offset > enc.finDatos - Encabezado.HUECO_MINIMO_FISICO) {
            throw new ErrorBD("Offset fuera de la zona de datos: " + offset);
        }
        ByteBuffer cab = ByteBuffer.wrap(binario.leer(offset, CABECERA));
        int tamTotal = cab.getInt(0);
        if (tamTotal < Encabezado.HUECO_MINIMO_FISICO || offset + tamTotal > enc.finDatos) {
            throw new ErrorBD("Registro dañado en el offset " + offset);
        }
        return cab;
    }
        // ---------- RECORRER ----------

    public void recorrer(Visitante visitante) throws Exception {
        recorrerDesde(enc.inicioDatos, Integer.MAX_VALUE, null, visitante);
    }

    // Recorre desde un offset hasta visitar "maximo" registros activos (para paginar).
    // Devuelve el offset donde seguiría la siguiente página, o -1 si se llegó al final.
    // Si recibe métricas, cuenta cada registro leído del disco.
    public long recorrerDesde(long desde, int maximo, minidbms.comun.Metricas m,
            Visitante visitante) throws Exception {
        long offset = desde;
        int visitados = 0;
        while (offset < enc.finDatos) {
            if (visitados == maximo) {
                return offset;
            }
            ByteBuffer cab = leerCabecera(offset);
            int tamTotal = cab.getInt();
            byte estado = cab.get();
            if (estado == ACTIVO) {
                if (m != null) {
                    m.registrosLeidos++;
                }
                visitante.visitar(offset, leer(offset));
                visitados++;
            }
            offset += tamTotal;
        }
        return -1;
    }

    // El archivo como una franja: cada bloque {offset, tamaño, 1 si es registro activo / 0 si es hueco}.
    // Para la vista "mapa del archivo". Si hay demasiados, se queda con los primeros "maximo".
    public java.util.List<long[]> mapa(int maximo) throws IOException, ErrorBD {
        java.util.List<long[]> bloques = new java.util.ArrayList<>();
        long offset = enc.inicioDatos;
        while (offset < enc.finDatos && bloques.size() < maximo) {
            ByteBuffer cab = leerCabecera(offset);
            int tamTotal = cab.getInt();
            byte estado = cab.get();
            bloques.add(new long[]{offset, tamTotal, estado == ACTIVO ? 1 : 0});
            offset += tamTotal;
        }
        return bloques;
    }

    // ---------- MODIFICAR ----------

    // Si el contenido nuevo cabe en el espacio actual, se escribe en el mismo lugar; el sobrante
    // pasa a la avail list si supera el tamaño mínimo de hueco (si no, queda como relleno).
    // Si no cabe, el registro se MUEVE: se inserta en un hueco o al final y su espacio viejo se libera.
    // Devuelve el offset final del registro (el mismo o uno nuevo).
    public long modificar(long offset, Object[] valores) throws IOException, ErrorBD {
        ByteBuffer cab = leerCabecera(offset);
        int tamTotal = cab.getInt();
        byte estado = cab.get();
        int tamDatosViejo = cab.getInt();
        if (estado != ACTIVO) {
            throw new ErrorBD("No hay un registro activo en el offset " + offset);
        }
        byte[] datos = RegistroCodec.aBytes(meta.campos(), valores);
        int necesario = Math.max(Encabezado.HUECO_MINIMO_FISICO, CABECERA + datos.length + COLA);
        if (necesario <= tamTotal) {
            enc.bytesRelleno -= tamTotal - (CABECERA + tamDatosViejo + COLA);
            int sobrante = tamTotal - necesario;
            if (sobrante >= enc.tamMinHueco) {
                escribirRegistro(offset, necesario, datos);
                enc.bytesRelleno += necesario - (CABECERA + datos.length + COLA);
                avail.liberar(offset + necesario, sobrante);
            } else {
                escribirRegistro(offset, tamTotal, datos);
                enc.bytesRelleno += tamTotal - (CABECERA + datos.length + COLA);
            }
            guardarEncabezado.guardar();
            return offset;
        }
        long nuevo = insertar(valores);
        borrar(offset);
        enc.registrosEliminados--;       // fue un movimiento, no un borrado
        guardarEncabezado.guardar();
        return nuevo;
    }

    // ---------- BORRAR ----------

       public void borrar(long offset) throws IOException, ErrorBD {
        ByteBuffer cab = leerCabecera(offset);
        int tamTotal = cab.getInt();
        byte estado = cab.get();
        int tamDatos = cab.getInt();
        if (estado != ACTIVO) {
            throw new ErrorBD("El registro del offset " + offset + " ya estaba borrado");
        }
        enc.bytesRelleno -= tamTotal - (CABECERA + tamDatos + COLA);
        avail.liberar(offset, tamTotal);
        enc.registrosActivos--;
        enc.registrosEliminados++;
        guardarEncabezado.guardar();
    }
}