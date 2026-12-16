package minidbms.comun;

// Lo que mide cada búsqueda, cruce u operación de índice, como pide el enunciado:
// registros leídos del disco, nodos del árbol visitados, resultados y tiempo.
public class Metricas {

    private final long inicio = System.nanoTime();
    private long fin = -1;
    public long registrosLeidos = 0;
    public long nodosVisitados = 0;
    public long resultados = 0;

    // Se llama al terminar la operación; a partir de ahí el tiempo queda fijo.
    public Metricas terminar() {
        fin = System.nanoTime();
        return this;
    }

    public double milisegundos() {
        long hasta = fin < 0 ? System.nanoTime() : fin;
        return (hasta - inicio) / 1_000_000.0;
    }

    @Override
    public String toString() {
        return String.format("Registros leídos: %,d  ·  Nodos visitados: %,d  ·  Resultados: %,d  ·  Tiempo: %.2f ms",
                registrosLeidos, nodosVisitados, resultados, milisegundos());
    }
}
