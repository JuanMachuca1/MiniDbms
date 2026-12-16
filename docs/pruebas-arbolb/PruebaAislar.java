// Prueba para el árbol B. Copiar al paquete ArbolB (o minidbms.indices) y ejecutar con Shift+F6.
// Si se mueve de paquete, cambiar la línea "package" de abajo.
package ArbolB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class PruebaAislar {

    public static void main(String[] a) {
        // 1) eliminar con llaves UNICAS (sin repetidos), verificando tras cada una
        for (int orden : new int[]{3, 4, 5, 6, 8}) {
            ArbolB<Long> t = new ArbolB<>(orden, true);
            List<Long> vals = new ArrayList<>();
            for (long i = 0; i < 2000; i++) { t.insertar(i, i); vals.add(i); }
            Collections.shuffle(vals, new Random(orden));
            int paso = 0;
            String r = "ok";
            for (long v : vals) {
                paso++;
                if (!t.eliminar(v, v)) { r = "eliminar devolvio false en paso " + paso; break; }
                if (!t.verificarIntegridad()) { r = "integridad rota en paso " + paso + " (valor " + v + ")"; break; }
            }
            System.out.println("unico   orden " + orden + ": " + r);
        }
        // 2) eliminar con valores REPETIDOS (no unico)
        for (int orden : new int[]{3, 4, 5, 6, 8}) {
            ArbolB<Long> t = new ArbolB<>(orden, false);
            List<long[]> vivos = new ArrayList<>();
            Random rnd = new Random(orden);
            for (long i = 0; i < 2000; i++) { long v = rnd.nextInt(50); t.insertar(v, i); vivos.add(new long[]{v, i}); }
            Collections.shuffle(vivos, rnd);
            int paso = 0;
            String r = "ok";
            for (long[] e : vivos) {
                paso++;
                if (!t.eliminar(e[0], e[1])) { r = "eliminar devolvio false en paso " + paso; break; }
                if (!t.verificarIntegridad()) { r = "integridad rota en paso " + paso; break; }
            }
            System.out.println("repetido orden " + orden + ": " + r);
        }
        // 3) rango con valores unicos, comparando con la cuenta esperada
        for (int orden : new int[]{3, 6}) {
            ArbolB<Long> t = new ArbolB<>(orden, true);
            for (long i = 0; i < 1000; i++) t.insertar(i, i);
            int fallas = 0;
            for (long d = 0; d < 1000; d += 13) {
                for (long h = d; h < 1000; h += 97) {
                    int esperado = (int) (h - d + 1);
                    if (t.buscarPorRango(d, h).size() != esperado) fallas++;
                }
            }
            System.out.println("rango unico orden " + orden + ": " + (fallas == 0 ? "ok" : fallas + " rangos mal"));
            System.out.println("  ejemplo rango 100..180 -> " + t.buscarPorRango(100L, 180L).size() + " (esperado 81)");
        }
        // 4) rango con repetidos
        ArbolB<Long> t = new ArbolB<>(3, false);
        int esperado = 0;
        Random rnd = new Random(1);
        for (long i = 0; i < 3000; i++) { long v = rnd.nextInt(100); t.insertar(v, i); if (v >= 40 && v <= 45) esperado++; }
        System.out.println("rango repetidos 40..45 -> " + t.buscarPorRango(40L, 45L).size() + " (esperado " + esperado + ")");
    }
}
