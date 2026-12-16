// Prueba para el árbol B. Copiar al paquete ArbolB (o minidbms.indices) y ejecutar con Shift+F6.
// Si se mueve de paquete, cambiar la línea "package" de abajo.
package ArbolB;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

public class PruebaEstres {

    static final ConversorValor<Long> LONG = new ConversorValor<>() {
        public void escribir(DataOutput s, Long v) throws IOException { s.writeLong(v); }
        public Long leer(DataInput e) throws IOException { return e.readLong(); }
    };

    static int fallos = 0;

    static void check(boolean ok, String que) {
        if (!ok) {
            fallos++;
            if (fallos < 20) System.out.println("FALLO: " + que);
        }
    }

    public static void main(String[] a) throws Exception {
        for (int orden : new int[]{3, 4, 5, 6, 8}) {
            Random r = new Random(orden * 7919L);
            // ---- indice no unico: claves repetidas, llave compuesta (valor, offset)
            ArbolB<Long> arbol = new ArbolB<>(orden, false);
            TreeSet<String> ref = new TreeSet<>();
            List<long[]> vivos = new ArrayList<>();
            for (int i = 0; i < 6000; i++) {
                long v = r.nextInt(500), off = i;
                check(arbol.insertar(v, off), "insertar no unico " + v);
                vivos.add(new long[]{v, off});
                if (i % 997 == 0) check(arbol.verificarIntegridad(), "integridad tras insertar o=" + orden);
            }
            check(arbol.verificarIntegridad(), "integridad final insercion o=" + orden);
            // buscarTodos debe devolver exactamente las entradas de ese valor
            for (long v = 0; v < 500; v += 37) {
                long esperado = 0;
                for (long[] e : vivos) if (e[0] == v) esperado++;
                check(arbol.buscarTodos(v).size() == esperado, "buscarTodos(" + v + ") o=" + orden
                        + " dio " + arbol.buscarTodos(v).size() + " esperaba " + esperado);
            }
            // rango
            long esperadoRango = 0;
            for (long[] e : vivos) if (e[0] >= 100 && e[0] <= 180) esperadoRango++;
            check(arbol.buscarPorRango(100L, 180L).size() == esperadoRango, "rango o=" + orden);
            // actualizar offset
            long[] uno = vivos.get(123);
            check(arbol.actualizarOffset(uno[0], uno[1], 999999L), "actualizarOffset o=" + orden);
            check(arbol.contieneEntrada(uno[0], 999999L), "contiene tras actualizar o=" + orden);
            check(!arbol.contieneEntrada(uno[0], uno[1]), "ya no contiene el viejo o=" + orden);
            uno[1] = 999999L;
            check(arbol.verificarIntegridad(), "integridad tras actualizar o=" + orden);
            // persistencia
            Path p = Files.createTempFile("idx", ".midx");
            PersistenciaArbolB.guardar(p, arbol, LONG);
            ArbolB<Long> cargado = PersistenciaArbolB.cargar(p, LONG);
            check(cargado.buscarPorRango(0L, 500L).size() == vivos.size(), "persistencia tamaño o=" + orden);
            Files.delete(p);
            // eliminar todo en orden aleatorio
            Collections.shuffle(vivos, r);
            int k = 0;
            for (long[] e : vivos) {
                check(arbol.eliminar(e[0], e[1]), "eliminar " + e[0] + "/" + e[1] + " o=" + orden);
                if (++k % 251 == 0) check(arbol.verificarIntegridad(), "integridad tras eliminar " + k + " o=" + orden);
            }
            check(arbol.verificarIntegridad(), "integridad vacio o=" + orden);
            check(arbol.buscarPorRango(0L, 1000000L).isEmpty(), "vacio al final o=" + orden);
            check(!arbol.eliminar(5L, 5L), "eliminar inexistente o=" + orden);

            // ---- indice unico
            ArbolB<Long> unico = new ArbolB<>(orden, true);
            for (long i = 0; i < 3000; i++) check(unico.insertar(i * 3, i), "insertar unico");
            check(!unico.insertar(30L, 77L), "rechaza repetido en unico o=" + orden);
            check(unico.buscar(30L) != null && unico.buscar(31L) == null, "buscar unico o=" + orden);
            for (long i = 0; i < 3000; i += 2) check(unico.eliminar(i * 3), "eliminar unico " + i);
            check(unico.verificarIntegridad(), "integridad unico o=" + orden);
            check(unico.buscarPorRango(0L, 100000L).size() == 1500, "unico quedan 1500 o=" + orden);
            System.out.println("orden " + orden + " revisado");
        }
        System.out.println(fallos == 0 ? "TODO CORRECTO" : ("FALLOS: " + fallos));
    }
}
