/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms.availlist;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import minidbms.almacenamiento.ArchivoBinario;
import minidbms.almacenamiento.Encabezado;
import minidbms.comun.ErrorBD;

public class AvailList {

    public static final byte HUECO = '*';

    private final ArchivoBinario binario;
    private final Encabezado enc;

    public AvailList(ArchivoBinario binario, Encabezado enc) {
        this.binario = binario;
        this.enc = enc;
    }

    // ---------- LEER Y ESCRIBIR LAS PARTES DE UN HUECO ----------

    public int tamano(long offset) throws IOException {
        return ByteBuffer.wrap(binario.leer(offset, 4)).getInt();
    }

    private long anterior(long offset) throws IOException {
        return ByteBuffer.wrap(binario.leer(offset + 5, 8)).getLong();
    }

    private long siguiente(long offset) throws IOException {
        return ByteBuffer.wrap(binario.leer(offset + 13, 8)).getLong();
    }

    private void escribirAnterior(long offset, long valor) throws IOException {
        binario.escribir(offset + 5, ByteBuffer.allocate(8).putLong(valor).array());
    }

    private void escribirSiguiente(long offset, long valor) throws IOException {
        binario.escribir(offset + 13, ByteBuffer.allocate(8).putLong(valor).array());
    }

    private void escribirTamano(long offset, int tam) throws IOException {
        byte[] t = ByteBuffer.allocate(4).putInt(tam).array();
        binario.escribir(offset, t);
        binario.escribir(offset + tam - 4, t);
    }

    private boolean esHueco(long offset) throws IOException {
        return binario.leer(offset + 4, 1)[0] == HUECO;
    }
        // ---------- METER Y SACAR DE LA LISTA ----------

    public void agregar(long offset, int tam) throws IOException {
        long viejaCabeza = enc.cabezaAvail;
        ByteBuffer b = ByteBuffer.allocate(21);
        b.putInt(tam);
        b.put(HUECO);
        b.putLong(-1);
        b.putLong(viejaCabeza);
        binario.escribir(offset, b.array());
        escribirTamano(offset, tam);
        if (viejaCabeza != -1) {
            escribirAnterior(viejaCabeza, offset);
        }
        enc.cabezaAvail = offset;
        enc.cantidadHuecos++;
        enc.bytesLibres += tam;
    }

    public void sacar(long offset) throws IOException {
        long ant = anterior(offset);
        long sig = siguiente(offset);
        if (ant == -1) {
            enc.cabezaAvail = sig;
        } else {
            escribirSiguiente(ant, sig);
        }
        if (sig != -1) {
            escribirAnterior(sig, ant);
        }
        enc.cantidadHuecos--;
        enc.bytesLibres -= tamano(offset);
    }

    public void achicar(long offset, int nuevoTam) throws IOException {
        enc.bytesLibres -= tamano(offset) - nuevoTam;
        escribirTamano(offset, nuevoTam);
    }
        // ---------- BUSCAR UN HUECO SEGÚN LA POLÍTICA ----------

    public long buscarHueco(int necesario) throws IOException, ErrorBD {
        long elegido = -1;
        int tamElegido = 0;
        long actual = enc.cabezaAvail;
        int pasos = 0;
        while (actual != -1) {
            pasos++;
            if (pasos > enc.cantidadHuecos) {
                throw new ErrorBD("La avail list está dañada: tiene un ciclo");
            }
            int tam = tamano(actual);
            if (tam >= necesario) {
                switch (enc.politica) {
                    case FIRST_FIT -> {
                        return actual;
                    }
                    case BEST_FIT -> {
                        if (elegido == -1 || tam < tamElegido) {
                            elegido = actual;
                            tamElegido = tam;
                        }
                    }
                    case WORST_FIT -> {
                        if (elegido == -1 || tam > tamElegido) {
                            elegido = actual;
                            tamElegido = tam;
                        }
                    }
                }
            }
            actual = siguiente(actual);
        }
        return elegido;
    }
        // ---------- LIBERAR UN ESPACIO, CON FUSIÓN ----------

    public void liberar(long offset, int tam) throws IOException {
        if (offset > enc.inicioDatos) {
            int tamIzq = ByteBuffer.wrap(binario.leer(offset - 4, 4)).getInt();
            long izq = offset - tamIzq;
            if (tamIzq >= Encabezado.HUECO_MINIMO_FISICO && izq >= enc.inicioDatos && esHueco(izq)) {
                sacar(izq);
                offset = izq;
                tam += tamIzq;
            }
        }
        long der = offset + tam;
        if (der < enc.finDatos && esHueco(der)) {
            int tamDer = tamano(der);
            sacar(der);
            tam += tamDer;
        }
        agregar(offset, tam);
    }
        // ---------- PARA MOSTRARLA ----------

    public List<long[]> listar() throws IOException, ErrorBD {
        List<long[]> huecos = new ArrayList<>();
        long actual = enc.cabezaAvail;
        while (actual != -1) {
            if (huecos.size() >= enc.cantidadHuecos) {
                throw new ErrorBD("La avail list está dañada: tiene un ciclo");
            }
            huecos.add(new long[]{actual, tamano(actual)});
            actual = siguiente(actual);
        }
        return huecos;
    }
}

   
    
    