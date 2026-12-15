package ArbolB;

import java.util.ArrayList;
import java.util.List;

public class NodoB<T extends Comparable<T>> {
    private List<EntradaIndice<T>> llaves;
    private List<NodoB<T>> hijos;
    private boolean esHoja;
    public NodoB(boolean esHoja) {

        this.llaves = new ArrayList<>();
        this.hijos = new ArrayList<>();
        this.esHoja = esHoja;
    }
    public List<EntradaIndice<T>> getLlaves() {
        return llaves;
    }
    public List<NodoB<T>> getHijos() {
        return hijos;
    }
    public boolean esHoja() {
        return esHoja;
    }
    public void setEsHoja(boolean esHoja) {
        this.esHoja = esHoja;
    }
    public int cantidadLlaves() {
        return llaves.size();
    }
}

// Funcionamiento: NodoB representa cada nodo del árbol y mantiene sus
// llaves ordenadas junto con las referencias a sus hijos. La variable
// esHoja permite identificar si el nodo se encuentra al final del árbol.