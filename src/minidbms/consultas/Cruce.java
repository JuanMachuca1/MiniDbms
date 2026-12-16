package minidbms.consultas;

import java.util.ArrayList;
import java.util.List;
import minidbms.comun.ErrorBD;
import minidbms.comun.Metricas;
import minidbms.metadata.Campo;
import minidbms.nucleo.GestorRegistros;

// Cruce de dos archivos por un campo común, SIN cargar ninguno completo en memoria:
// se recorre el PRIMER archivo registro por registro y cada valor se busca en el ÍNDICE del
// campo común del SEGUNDO archivo. Soporta 1:1 y 1:N (un vuelo con muchas reservas).
// En memoria solo quedan los pares de offsets del resultado, nunca los registros.
public final class Cruce {

    // Un par del resultado: el offset en el primer archivo y en el segundo (-1 = sin coincidencia).
    public record Par(long offsetA, long offsetB) {
    }

    public record Resultado(List<Par> pares, Metricas metricas) {
    }

    private Cruce() {
    }

    public static Resultado cruzar(GestorRegistros a, Campo campoA, GestorRegistros b, Campo campoB,
            boolean incluirSinCoincidencia) throws Exception {
        if (campoA.tipo() != campoB.tipo()) {
            throw new ErrorBD("Tipos incompatibles: " + campoA.nombre() + " es " + campoA.tipo()
                    + " y " + campoB.nombre() + " es " + campoB.tipo());
        }
        if (!b.indices().tieneIndice(campoB.id())) {
            throw new ErrorBD("SIN_INDICE");
        }
        int posA = a.posicion(campoA.id());
        Metricas m = new Metricas();
        List<Par> pares = new ArrayList<>();
        a.almacen().recorrerDesde(a.primerOffset(), Integer.MAX_VALUE, m, (offA, valores) -> {
            Object v = valores[posA];
            List<Long> encontrados = v == null ? List.of() : b.indices().buscar(campoB.id(), v, v, m);
            for (long offB : encontrados) {
                pares.add(new Par(offA, offB));
            }
            if (encontrados.isEmpty() && incluirSinCoincidencia) {
                pares.add(new Par(offA, -1));
            }
        });
        m.registrosLeidos += pares.stream().filter(p -> p.offsetB() >= 0).count();
        m.resultados = pares.size();
        m.terminar();
        return new Resultado(pares, m);
    }
}
