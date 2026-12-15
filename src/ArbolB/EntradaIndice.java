package ArbolB;

public class EntradaIndice<T extends Comparable<T>>
        implements Comparable<EntradaIndice<T>> {
    private T valor;
    private long offset;
    public EntradaIndice(T valor, long offset) {
        this.valor = valor;
        this.offset = offset;
    }
    public T getValor() {
        return valor;
    }
    public void setValor(T valor) {
        this.valor = valor;
    }
    public long getOffset() {
        return offset;
    }
    public void setOffset(long offset) {
        this.offset = offset;
    }
    @Override
    public int compareTo(EntradaIndice<T> otra) {
        int comparacion = this.valor.compareTo(otra.valor);
        if (comparacion != 0) {
            return comparacion;
        }
        return Long.compare(this.offset, otra.offset);
    }
    @Override
    public String toString() {
        return "[" + valor + " | Offset: " + offset + "]";
    }
}

// Funcionamiento: esta clase almacena el valor de una llave y el offset
// de su registro. compareTo ordena primero por valor y después por offset.
// Esto permite manejar índices únicos y no únicos con la misma estructura.