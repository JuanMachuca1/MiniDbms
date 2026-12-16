package minidbms.indices;

import java.util.Objects;

// Adaptador entre nuestros valores y el árbol B de Elian.
// El árbol pide un tipo T que se pueda comparar (Comparable). Nuestros valores son
// Long, Double, String, LocalDate o Boolean: todos se comparan, pero el árbol necesita
// UN solo tipo. Llave envuelve cualquiera de ellos y compara usando el valor de adentro.
// Los textos se comparan respetando mayúsculas (decisión de diseño: "Confirmada" ≠ "confirmada").
public final class Llave implements Comparable<Llave> {

    private final Object valor;

    public Llave(Object valor) {
        this.valor = Objects.requireNonNull(valor);
    }

    public Object valor() {
        return valor;
    }

    @Override
    @SuppressWarnings("unchecked")
    public int compareTo(Llave otra) {
        return ((Comparable<Object>) valor).compareTo(otra.valor);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Llave l && valor.equals(l.valor);
    }

    @Override
    public int hashCode() {
        return valor.hashCode();
    }

    @Override
    public String toString() {
        return String.valueOf(valor);
    }
}
