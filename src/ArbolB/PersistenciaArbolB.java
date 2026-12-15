package ArbolB;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class PersistenciaArbolB {
    private static final int IDENTIFICADOR = 0x41524231;
    private static final int VERSION = 1;
    public static <T extends Comparable<T>> void guardar(Path ruta, ArbolB<T> arbol, ConversorValor<T> conversor) throws IOException {
        if (ruta == null || arbol == null || conversor == null) {
            throw new IllegalArgumentException("Los parámetros no pueden ser nulos.");
        }
        if (!arbol.verificarIntegridad()) {
            throw new IOException("No se puede guardar un árbol con estructura inválida.");
        }
        int cantidadLlaves = contarLlaves(arbol.getRaiz());
        try (DataOutputStream salida = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(ruta)))) {
            salida.writeInt(IDENTIFICADOR);
            salida.writeInt(VERSION);
            salida.writeInt(arbol.getOrden());
            salida.writeBoolean(arbol.esIndiceUnico());
            salida.writeInt(cantidadLlaves);
            escribirNodo(salida, arbol.getRaiz(), conversor);
        }
    }

    public static <T extends Comparable<T>> ArbolB<T> cargar(Path ruta, ConversorValor<T> conversor) throws IOException {
        if (ruta == null || conversor == null) {
            throw new IllegalArgumentException("Los parámetros no pueden ser nulos.");
        }
        try (DataInputStream entrada = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(ruta)))) {
            int identificador = entrada.readInt();
            if (identificador != IDENTIFICADOR) {
                throw new IOException("El archivo no es un índice B válido.");
            }
            int version = entrada.readInt();
            if (version != VERSION) {
                throw new IOException("Versión de archivo de índice no compatible.");
            }
            int orden = entrada.readInt();
            boolean indiceUnico = entrada.readBoolean();
            int cantidadEsperada = entrada.readInt();
            if (orden < 3 || cantidadEsperada < 0) {
                throw new IOException("La información del encabezado es inválida.");
            }
            ArbolB<T> arbol = new ArbolB<>(orden, indiceUnico);
            int[] cantidadLeida = {0};
            NodoB<T> raiz = leerNodo(entrada, conversor, orden, cantidadLeida);
            if (cantidadLeida[0] != cantidadEsperada) {
                throw new IOException("La cantidad de llaves no coincide con el encabezado.");
            }
            arbol.establecerRaiz(raiz);
            if (!arbol.verificarIntegridad()) {
                throw new IOException("El árbol recuperado tiene una estructura inválida.");
            }
            if (entrada.read() != -1) {
                throw new IOException("El archivo contiene datos adicionales inesperados.");
            }
            return arbol;
        }
    }

    private static <T extends Comparable<T>> void escribirNodo(DataOutputStream salida, NodoB<T> nodo, ConversorValor<T> conversor) throws IOException {
        salida.writeBoolean(nodo.esHoja());
        salida.writeInt(nodo.cantidadLlaves());
        for (EntradaIndice<T> llave : nodo.getLlaves()) {
            conversor.escribir(salida, llave.getValor());
            salida.writeLong(llave.getOffset());
        }
        if (!nodo.esHoja()) {
            for (NodoB<T> hijo : nodo.getHijos()) {
                escribirNodo(salida, hijo, conversor);
            }
        }
    }

    private static <T extends Comparable<T>> NodoB<T> leerNodo(DataInputStream entrada, ConversorValor<T> conversor, int orden, int[] cantidadLeida) throws IOException {
        boolean esHoja = entrada.readBoolean();
        int cantidadLlaves = entrada.readInt();
        if (cantidadLlaves < 0 || cantidadLlaves >= orden) {
            throw new IOException("Cantidad de llaves inválida en un nodo.");
        }
        NodoB<T> nodo = new NodoB<>(esHoja);
        for (int i = 0; i < cantidadLlaves; i++) {
            T valor = conversor.leer(entrada);
            long offset = entrada.readLong();
            if (valor == null || offset < 0) {
                throw new IOException("Se encontró una llave o un offset inválido.");
            }
            nodo.getLlaves().add(new EntradaIndice<>(valor, offset));
            cantidadLeida[0]++;
        }
        if (!esHoja) {
            for (int i = 0; i <= cantidadLlaves; i++) {
                NodoB<T> hijo = leerNodo(
                        entrada,
                        conversor,
                        orden,
                        cantidadLeida
                );
                nodo.getHijos().add(hijo);
            }
        }
        return nodo;
    }

    private static <T extends Comparable<T>> int contarLlaves(NodoB<T> nodo) {
        int cantidad = nodo.cantidadLlaves();
        if (!nodo.esHoja()) {
            for (NodoB<T> hijo : nodo.getHijos()) {
                cantidad += contarLlaves(hijo);
            }
        }
        return cantidad;
    }
}

// Funcionamiento:
// guardar(): escribe el encabezado y todos los nodos del árbol en un archivo binario.
// cargar(): lee el encabezado, reconstruye los nodos y verifica la integridad.
// escribirNodo(): guarda recursivamente las llaves, offsets y los hijos.
// leerNodo(): recupera recursivamente la estructura original del árbol.
// contarLlaves(): calcula cuántas entradas contiene el árbol para guardarlas en el encabezado.