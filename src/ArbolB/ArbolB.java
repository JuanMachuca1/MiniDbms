package ArbolB;

import java.util.Queue;
import java.util.LinkedList;
import java.util.ArrayList;
import java.util.List;

public class ArbolB<T extends Comparable<T>> {

    private NodoB<T> raiz;

    private int orden;
    private int maximoLlaves;

    private boolean indiceUnico;

    public ArbolB(int orden, boolean indiceUnico) {

        if (orden < 3) {
            throw new IllegalArgumentException(
                "El orden debe ser como minimo 3."
            );
        }

        this.orden = orden;
        this.maximoLlaves = orden - 1;
        this.indiceUnico = indiceUnico;

        this.raiz = new NodoB<>(true);
    }

    // INSERTAR UNA LLAVE Y SU OFFSET

    public boolean insertar(T valor, long offset) {

        if (valor == null) {
            throw new IllegalArgumentException(
                "La llave no puede ser nula."
            );
        }

        if (offset < 0) {
            throw new IllegalArgumentException(
                "El offset no puede ser negativo."
            );
        }

        if (indiceUnico && buscar(valor) != null) {
            return false;
        }

        EntradaIndice<T> nuevaEntrada = new EntradaIndice<>(valor, offset);

        ResultadoDivision<T> resultado = insertarRecursivo(raiz, nuevaEntrada);

        if (resultado != null) {

            NodoB<T> nuevaRaiz = new NodoB<>(false);

            nuevaRaiz.getLlaves().add(resultado.llavePromovida);

            nuevaRaiz.getHijos().add(raiz);
            nuevaRaiz.getHijos().add(resultado.nuevoHijo);

            raiz = nuevaRaiz;
        }

        return true;
    }

    // INSERTAR RECURSIVAMENTE EN EL NODO CORRESPONDIENTE

    private ResultadoDivision<T> insertarRecursivo( NodoB<T> nodo, EntradaIndice<T> entrada) {
        int posicion = 0;
        while (posicion < nodo.cantidadLlaves() && nodo.getLlaves().get(posicion).compareTo(entrada) < 0) {
            posicion++;
        }
        if (nodo.esHoja()) {
            if (posicion < nodo.cantidadLlaves() && nodo.getLlaves().get(posicion).compareTo(entrada) == 0) {
                return null;
            }
            nodo.getLlaves().add(posicion, entrada);
        } else {
            ResultadoDivision<T> resultadoHijo =
                insertarRecursivo(nodo.getHijos().get(posicion),entrada);
            if (resultadoHijo != null) {
                nodo.getLlaves().add(posicion, resultadoHijo.llavePromovida
                );
                nodo.getHijos().add(posicion + 1, resultadoHijo.nuevoHijo);
            }
        }
        if (nodo.cantidadLlaves() > maximoLlaves) {
            return dividirNodo(nodo);
        }
        return null;
    }

    // DIVIDIR UN NODO QUE SUPERA SU MAXIMO DE LLAVES

    private ResultadoDivision<T> dividirNodo(NodoB<T> nodo) {
        int posicionCentral = (orden - 1) / 2;
        EntradaIndice<T> llavePromovida = nodo.getLlaves().get(posicionCentral);
        NodoB<T> nuevoHijo = new NodoB<>(nodo.esHoja());
        // Mover las llaves que quedan a la derecha del centro.
        while (nodo.cantidadLlaves() > posicionCentral + 1) {
            nuevoHijo.getLlaves().add(nodo.getLlaves().remove(posicionCentral + 1));
        }
        // Eliminar la llave central del nodo original.
        nodo.getLlaves().remove(posicionCentral);
        // Si no es hoja, también se redistribuyen sus hijos.
        if (!nodo.esHoja()) {
            while (nodo.getHijos().size() > posicionCentral + 1) {
                nuevoHijo.getHijos().add(nodo.getHijos().remove(posicionCentral + 1));
            }
        }
        return new ResultadoDivision<>(llavePromovida, nuevoHijo);
    }
    // CLASE AUXILIAR PARA DEVOLVER EL RESULTADO DE UNA DIVISION
    private static class ResultadoDivision<T extends Comparable<T>> {
        private EntradaIndice<T> llavePromovida;
        private NodoB<T> nuevoHijo;
        public ResultadoDivision(EntradaIndice<T> llavePromovida, NodoB<T> nuevoHijo) {
            this.llavePromovida = llavePromovida;
            this.nuevoHijo = nuevoHijo;
        }
    }
    // BUSQUEDA EXACTA: DEVUELVE EL OFFSET DE LA PRIMERA COINCIDENCIA
    public Long buscar(T valor) {
        if (valor == null) {
            return null;
        }
        return buscarRecursivo(raiz, valor);
    }

    private Long buscarRecursivo(NodoB<T> nodo, T valor) {
        int posicion = 0;
        while (posicion < nodo.cantidadLlaves() && nodo.getLlaves().get(posicion).getValor().compareTo(valor) < 0) {
            posicion++;
        }
        if (posicion < nodo.cantidadLlaves() && nodo.getLlaves().get(posicion).getValor().compareTo(valor) == 0) {
            return nodo.getLlaves().get(posicion).getOffset();
        }
        if (nodo.esHoja()) {
            return null;
        }
        return buscarRecursivo(nodo.getHijos().get(posicion), valor);
    }
    // BUSCAR TODAS LAS ENTRADAS QUE TENGAN UN MISMO VALOR
    public List<EntradaIndice<T>> buscarTodos(T valor) {
        return buscarPorRango(valor, valor);
    }
    // BUSQUEDA POR RANGO
    public List<EntradaIndice<T>> buscarPorRango(T valorInicial, T valorFinal) {
        if (valorInicial == null || valorFinal == null) {
            throw new IllegalArgumentException("Los limites del rango no pueden ser nulos.");
        }
        if (valorInicial.compareTo(valorFinal) > 0) {
            throw new IllegalArgumentException("El limite inicial no puede ser mayor al final.");
        }
        List<EntradaIndice<T>> resultados = new ArrayList<>();
        buscarRangoRecursivo(raiz, valorInicial, valorFinal, resultados);
        return resultados;
    }

    private void buscarRangoRecursivo(NodoB<T> nodo, T valorInicial, T valorFinal, List<EntradaIndice<T>> resultados) {

        int cantidad = nodo.cantidadLlaves();

        // PROTEGER EL CASO DE UN NODO SIN LLAVES.
        if (cantidad == 0) {
            if (!nodo.esHoja() && !nodo.getHijos().isEmpty()) {
                buscarRangoRecursivo(
                        nodo.getHijos().get(0),
                        valorInicial,
                        valorFinal,
                        resultados);
            }
            return;
        }

        for (int i = 0; i < cantidad; i++) {
            EntradaIndice<T> entrada = nodo.getLlaves().get(i);

            // REVISAR SI EL HIJO IZQUIERDO PUEDE INTERSECTAR EL RANGO.
            if (!nodo.esHoja()) {
                boolean puedeContener =
                        (i == 0
                        || nodo.getLlaves().get(i - 1)
                                .getValor().compareTo(valorFinal) <= 0)
                        && entrada.getValor().compareTo(valorInicial) >= 0;

                if (puedeContener) {
                    buscarRangoRecursivo(
                            nodo.getHijos().get(i),
                            valorInicial,
                            valorFinal,
                            resultados);
                }
            }

            // AGREGAR LA LLAVE SI ESTÁ DENTRO DEL RANGO.
            if (entrada.getValor().compareTo(valorInicial) >= 0
                    && entrada.getValor().compareTo(valorFinal) <= 0) {
                resultados.add(entrada);
            }
        }

        // REVISAR EL ÚLTIMO HIJO.
        if (!nodo.esHoja()) {
            boolean puedeContener =
                    nodo.getLlaves().get(cantidad - 1)
                            .getValor().compareTo(valorFinal) <= 0;

            if (puedeContener) {
                buscarRangoRecursivo(
                        nodo.getHijos().get(cantidad),
                        valorInicial,
                        valorFinal,
                        resultados);
            }
        }
    }

    // DEVOLVER EL ORDEN CONFIGURADO DEL ARBOL
    public int getOrden() {
        return orden;
    }
    // INDICAR SI EL INDICE ES UNICO
    public boolean esIndiceUnico() {
        return indiceUnico;
    }

    // OBTENER LA RAIZ PARA FUTURAS OPERACIONES DE VISUALIZACION
    public NodoB<T> getRaiz() {
        return raiz;
    }
    
    // -------------
    // ELIMINACIONES
    // -------------
    
    // ELIMINAR UNA LLAVE POR SU VALOR
    // Este método elimina una coincidencia del valor solicitado.
    // Es especialmente útil para índices únicos.
    public boolean eliminar(T valor) {
        if (valor == null) {
            return false;
        }
        Long offset = buscar(valor);
        if (offset == null) {
            return false;
        }
        return eliminar(valor, offset);
    }

    // ELIMINAR UNA ENTRADA POR SU VALOR Y OFFSET
    // Permite eliminar una entrada específica incluso cuando existen
    // varias llaves con el mismo valor en un índice no único.

    public boolean eliminar(T valor, long offset) {
        if (valor == null || offset < 0) {
            return false;
        }
        EntradaIndice<T> entrada = new EntradaIndice<>(valor, offset);
        boolean eliminado = eliminarRecursivo(raiz, entrada);
        // Si la raíz queda vacía, el árbol debe reducir su altura.
        if (raiz.cantidadLlaves() == 0) {
            if (raiz.esHoja()) {
                raiz = new NodoB<>(true);
            } else {
                raiz = raiz.getHijos().get(0);
            }
        }
        return eliminado;
    }

    // CALCULAR EL MINIMO DE LLAVES PERMITIDO
    // Se utiliza la fórmula: ceil(orden / 2) - 1.
    private int obtenerMinimoLlaves() {
        return (orden + 1) / 2 - 1;
    }

    // ELIMINACION RECURSIVA
    // Busca la entrada y determina cuál de los casos de eliminación
    // corresponde aplicar según la posición de la llave.
    private boolean eliminarRecursivo(NodoB<T> nodo, EntradaIndice<T> entrada) {
        int posicion = 0;

        while (posicion < nodo.cantidadLlaves()
                && nodo.getLlaves().get(posicion).compareTo(entrada) < 0) {
            posicion++;
        }

        boolean estaAqui = posicion < nodo.cantidadLlaves()
                && nodo.getLlaves().get(posicion).compareTo(entrada) == 0;

        // CASO 1: EL NODO ES UNA HOJA.
        if (nodo.esHoja()) {
            if (estaAqui) {
                nodo.getLlaves().remove(posicion);
            }
            return estaAqui;
        }

        // CASO 2: LA LLAVE ESTÁ EN UN NODO INTERNO.
        if (estaAqui) {
            EntradaIndice<T> predecesor =
                    obtenerPredecesor(nodo.getHijos().get(posicion));

            nodo.getLlaves().set(posicion, predecesor);

            eliminarRecursivo(nodo.getHijos().get(posicion), predecesor);

            repararHijo(nodo, posicion);

            return true;
        }

        // CASO 3: LA LLAVE DEBE BUSCARSE EN UNO DE LOS HIJOS.
        boolean eliminado = eliminarRecursivo(nodo.getHijos().get(posicion), entrada);

        if (eliminado) {
            repararHijo(nodo, posicion);
        }

        return eliminado;
    }

    
    private void repararHijo(NodoB<T> padre, int posicion) {
        if (padre.getHijos().get(posicion).cantidadLlaves()
                >= obtenerMinimoLlaves()) {
            return;
        }

        asegurarEspacioEnHijo(padre, posicion);
    }

    // ELIMINAR UNA LLAVE QUE SE ENCUENTRA EN UN NODO INTERNO
    // Se utiliza el predecesor si el hijo izquierdo tiene suficientes
    // llaves; de lo contrario, se utiliza el sucesor si es posible.
    // Si ninguno puede prestar, se fusionan los dos hijos.
    /*
    private void eliminarDeNodoInterno(NodoB<T> nodo, int posicion) {
        EntradaIndice<T> entradaEliminar = nodo.getLlaves().get(posicion);
        NodoB<T> hijoIzquierdo = nodo.getHijos().get(posicion);
        NodoB<T> hijoDerecho = nodo.getHijos().get(posicion + 1);
        int minimo = obtenerMinimoLlaves();
        // CASO 1: EL HIJO IZQUIERDO PUEDE PROPORCIONAR
        // EL PREDECESOR.
        if (hijoIzquierdo.cantidadLlaves() > minimo) {
            EntradaIndice<T> predecesor = obtenerPredecesor(hijoIzquierdo);
            nodo.getLlaves().set(posicion, predecesor);
            eliminarRecursivo(hijoIzquierdo, predecesor);
        }
        // CASO 2: EL HIJO DERECHO PUEDE PROPORCIONAR
        // EL SUCESOR.
        else if (hijoDerecho.cantidadLlaves() > minimo) {
            EntradaIndice<T> sucesor = obtenerSucesor(hijoDerecho);
            nodo.getLlaves().set(posicion, sucesor);
            eliminarRecursivo(hijoDerecho, sucesor);
        }
        // CASO 3: NINGUNO PUEDE PRESTAR.
        // SE FUSIONAN AMBOS HIJOS CON LA LLAVE DEL PADRE.
        else {
            NodoB<T> hijoFusionado = fusionarNodos(nodo, posicion);
            eliminarRecursivo(hijoFusionado, entradaEliminar);
        }
    }
*/
    
    // OBTENER EL PREDECESOR DE UNA LLAVE
    // El predecesor es la llave de mayor valor que se encuentra
    // en el subárbol izquierdo.
    private EntradaIndice<T> obtenerPredecesor(NodoB<T> nodo) {
        while (!nodo.esHoja()) {
            nodo = nodo.getHijos().get(nodo.getHijos().size() - 1);
        }
        return nodo.getLlaves().get(nodo.cantidadLlaves() - 1);
    }

    // OBTENER EL SUCESOR DE UNA LLAVE
    // El sucesor es la llave de menor valor que se encuentra
    // en el subárbol derecho.
    private EntradaIndice<T> obtenerSucesor(NodoB<T> nodo) {
        while (!nodo.esHoja()) {
            nodo = nodo.getHijos().get(0);
        }
        return nodo.getLlaves().get(0);
    }


    // ASEGURAR QUE UN HIJO TENGA SUFICIENTES LLAVES
    // Si tiene el mínimo, se intenta pedir una llave prestada.
    // Si ningún hermano puede prestar, se realiza una fusión.
    private void asegurarEspacioEnHijo(NodoB<T> padre, int posicion) {
        int minimo = obtenerMinimoLlaves();
        NodoB<T> hijo = padre.getHijos().get(posicion);
        // INTENTAR PEDIR PRESTADO AL HERMANO IZQUIERDO.
        if (posicion > 0) {
            NodoB<T> hermanoIzquierdo = padre.getHijos().get(posicion - 1);
            if (hermanoIzquierdo.cantidadLlaves() > minimo) {
                redistribuirDesdeIzquierda(padre, posicion);
                return;
            }
        }
        // INTENTAR PEDIR PRESTADO AL HERMANO DERECHO.
        if (posicion < padre.cantidadLlaves()) {
            NodoB<T> hermanoDerecho = padre.getHijos().get(posicion + 1);
            if (hermanoDerecho.cantidadLlaves() > minimo) {
                redistribuirDesdeDerecha(padre, posicion);
                return;
            }
        }

        // SI NINGUN HERMANO PUEDE PRESTAR, FUSIONAR.
        if (posicion < padre.cantidadLlaves()) {
            fusionarNodos(padre, posicion);
        } else {
            fusionarNodos(padre, posicion - 1);
        }
    }

    // REDISTRIBUCION DESDE EL HERMANO IZQUIERDO
    // La llave del padre baja al hijo y la última llave del
    // hermano izquierdo sube para ocupar su lugar.
    private void redistribuirDesdeIzquierda( NodoB<T> padre, int posicion) {
        NodoB<T> hijo = padre.getHijos().get(posicion);
        NodoB<T> hermano = padre.getHijos().get(posicion - 1);
        // La llave del padre pasa al inicio del hijo.
        hijo.getLlaves().add(0, padre.getLlaves().get(posicion - 1));
        // La última llave del hermano sustituye la llave del padre.
        padre.getLlaves().set(posicion - 1, hermano.getLlaves().remove(hermano.cantidadLlaves() - 1));
        // Si los nodos no son hojas, también se transfiere un hijo.
        if (!hermano.esHoja()) {
            hijo.getHijos().add(0, hermano.getHijos().remove(hermano.getHijos().size() - 1));
        }
    }


    // REDISTRIBUCION DESDE EL HERMANO DERECHO
    // La llave del padre baja al final del hijo y la primera
    // llave del hermano derecho sube al padre.
    private void redistribuirDesdeDerecha(NodoB<T> padre, int posicion) {
        NodoB<T> hijo = padre.getHijos().get(posicion);
        NodoB<T> hermano = padre.getHijos().get(posicion + 1);
        // La llave del padre pasa al final del hijo.
        hijo.getLlaves().add(padre.getLlaves().get(posicion));
        // La primera llave del hermano sustituye la llave del padre.
        padre.getLlaves().set(posicion, hermano.getLlaves().remove(0));
        // Si los nodos no son hojas, también se transfiere un hijo.
        if (!hermano.esHoja()) {
            hijo.getHijos().add(hermano.getHijos().remove(0));
        }
    }

    // FUSIONAR DOS NODOS
    // El nodo izquierdo recibe la llave del padre y todas las llaves
    // y los hijos del nodo derecho. El nodo derecho desaparece del padre.
    private NodoB<T> fusionarNodos(NodoB<T> padre, int posicion) {
        NodoB<T> hijoIzquierdo = padre.getHijos().get(posicion);
        NodoB<T> hijoDerecho = padre.getHijos().get(posicion + 1);
        // Bajar la llave separadora del padre al nodo izquierdo.
        hijoIzquierdo.getLlaves().add( padre.getLlaves().remove(posicion));
        // Transferir todas las llaves del nodo derecho.
        hijoIzquierdo.getLlaves().addAll(hijoDerecho.getLlaves());
        // Transferir los hijos si ambos nodos son internos.
        if (!hijoDerecho.esHoja()) {
            hijoIzquierdo.getHijos().addAll(hijoDerecho.getHijos());
        }
        // Eliminar la referencia al nodo derecho del padre.
        padre.getHijos().remove(posicion + 1);
        return hijoIzquierdo;
    }
    // la eliminación utiliza el mínimo de llaves
    // permitido para decidir cuándo redistribuir o fusionar. Las llaves
    // internas se sustituyen por su predecesor o sucesor. La redistribución
    // mueve llaves entre hermanos mediante el padre y la fusión combina
    // dos hermanos utilizando la llave separadora del padre. El método
    // eliminar también reduce la altura cuando la raíz queda vacía.
    
    //Mostrar por Niveles
    // MOSTRAR EL ARBOL B POR NIVELES
    // Utiliza una cola para recorrer todos los nodos de izquierda
    // a derecha, mostrando primero la raiz y después sus niveles.

    public void mostrarPorNiveles() {
        System.out.println("\n========== ARBOL B ==========");
        // Si la raíz no tiene llaves, el árbol está vacío.
        if (raiz.cantidadLlaves() == 0) {
            System.out.println("El arbol esta vacio.");
            System.out.println("==============================");
            return;
        }
        Queue<NodoB<T>> cola = new LinkedList<>();
        // Comenzamos introduciendo la raíz en la cola.
        cola.add(raiz);
        int nivel = 0;
        while (!cola.isEmpty()) {
            // Guardar cuántos nodos pertenecen al nivel actual.
            int cantidadNodos = cola.size();
            System.out.println("\nNivel " + nivel + ":");
            for (int i = 0; i < cantidadNodos; i++) {
                NodoB<T> nodoActual = cola.poll();
                System.out.print("[");
                // Mostrar todas las llaves del nodo.
                for (int j = 0; j < nodoActual.cantidadLlaves(); j++) {
                    System.out.print(nodoActual.getLlaves().get(j).getValor());
                    if (j < nodoActual.cantidadLlaves() - 1) {
                        System.out.print(" | ");
                    }
                }
                System.out.print("]    ");
                // Agregar los hijos a la cola para visitar
                // el siguiente nivel.
                if (!nodoActual.esHoja()) {
                    for (NodoB<T> hijo : nodoActual.getHijos()) {
                        cola.add(hijo);
                    }
                }
            }
            System.out.println();
            nivel++;
        }
        System.out.println("\n==============================");
    }

    // recorre el árbol utilizando una cola FIFO.
    // Primero muestra la raíz y después procesa todos sus hijos.
    // El tamaño de la cola permite identificar dónde termina cada nivel.
    
    //
    //VERIFICADOR DEL ARBOL
    //
    // VERIFICAR LA INTEGRIDAD COMPLETA DEL ARBOL
    // Devuelve true si todas las reglas del árbol B se cumplen.
    public boolean verificarIntegridad() {
        // Comprobar que la raíz exista.
        if (raiz == null) {
            return false;
        }
        // Si el árbol está vacío, debe ser una raíz hoja sin hijos.
        if (raiz.cantidadLlaves() == 0) {
            return raiz.esHoja() && raiz.getHijos().isEmpty();
        }
        // Comenzar la verificación recursiva.
        return verificarNodo(raiz, true, null, null, 0, new int[]{-1});
    }

    // VERIFICAR CADA NODO RECURSIVAMENTE
    // Comprueba las reglas del nodo actual y las de todos sus descendientes.
    private boolean verificarNodo(NodoB<T> nodo, boolean esRaiz, EntradaIndice<T> limiteInferior, EntradaIndice<T> limiteSuperior, int profundidad, int[] profundidadHojas) {
        int cantidad = nodo.cantidadLlaves();
        // REGLA 1: MAXIMO DE LLAVES.
        if (cantidad > maximoLlaves) {
            return false;
        }
        // REGLA 2: MINIMO DE LLAVES.
        if (!esRaiz && cantidad < obtenerMinimoLlaves()) {
            return false;
        }
        // La raíz interna no puede estar vacía.
        if (esRaiz && !nodo.esHoja() && cantidad == 0) {
            return false;
        }
        // REGLA 3: ORDEN DE LAS LLAVES Y SUS LIMITES.
        for (int i = 0; i < cantidad; i++) {
            EntradaIndice<T> llave = nodo.getLlaves().get(i);
            // Las llaves no pueden estar desordenadas.
            if (i > 0) {
                if (nodo.getLlaves().get(i - 1).compareTo(llave) >= 0) {
                    return false;
                }
            }
            // Comprobar el límite inferior.
            if (limiteInferior != null && llave.compareTo(limiteInferior) <= 0) {
                return false;
            }
            // Comprobar el límite superior.
            if (limiteSuperior != null && llave.compareTo(limiteSuperior) >= 0) {
                return false;
            }
        }
        // REGLA 4: LOS NODOS HOJA NO DEBEN TENER HIJOS.
        if (nodo.esHoja()) {
            if (!nodo.getHijos().isEmpty()) {
                return false;
            }
            // Todas las hojas deben estar a la misma profundidad.
            if (profundidadHojas[0] == -1) {
                profundidadHojas[0] = profundidad;
            } else if (profundidadHojas[0] != profundidad) {
                return false;
            }
            return true;
        }
        // REGLA 5: CANTIDAD CORRECTA DE HIJOS.
        if (nodo.getHijos().size() != cantidad + 1) {
            return false;
        }
        // Un nodo interno no puede superar el máximo de hijos.
        if (nodo.getHijos().size() > orden) {
            return false;
        }
        // Un nodo interno que no sea raíz debe tener al menos
        // el mínimo de hijos permitido.
        if (!esRaiz) {
            int minimoHijos = (orden + 1) / 2;
            if (nodo.getHijos().size() < minimoHijos) {
                return false;
            }
        }

        // REGLA 6: VERIFICAR RECURSIVAMENTE CADA HIJO.
        for (int i = 0; i < nodo.getHijos().size(); i++) {
            EntradaIndice<T> nuevoLimiteInferior = (i == 0) ? limiteInferior : nodo.getLlaves().get(i - 1);
            EntradaIndice<T> nuevoLimiteSuperior = (i == cantidad) ? limiteSuperior : nodo.getLlaves().get(i);
            boolean hijoValido = verificarNodo(nodo.getHijos().get(i), false, nuevoLimiteInferior, nuevoLimiteSuperior, profundidad + 1, profundidadHojas);
            if (!hijoValido) {
                return false;
            }
        }
        return true;
    }
    // verifica recursivamente todos los nodos del árbol.
    // Comprueba límites, cantidad y orden de llaves, cantidad de hijos
    // y profundidad uniforme de las hojas. También valida las reglas
    // especiales de la raíz. Devuelve false al encontrar una irregularidad.
    
    //
    //ACTUALIZAR OFFSETS
    //
    
    // COMPROBAR SI EXISTE UNA ENTRADA ESPECIFICA
    // Busca una combinación exacta de llave y offset.
    // Es necesario para distinguir registros que comparten una llave
    // cuando trabajamos con índices no únicos.
    public boolean contieneEntrada(T valor, long offset) {
        if (valor == null || offset < 0) {
            return false;
        }
        EntradaIndice<T> entrada = new EntradaIndice<>(valor, offset);
        return contieneEntradaRecursivo(raiz, entrada);
    }
    
    // BUSQUEDA RECURSIVA DE UNA ENTRADA
    // Utiliza compareTo para localizar la combinación exacta
    // de valor y offset dentro del árbol.
    private boolean contieneEntradaRecursivo(NodoB<T> nodo, EntradaIndice<T> entrada) {
        int posicion = 0;
        // Buscar la posición donde debería encontrarse la entrada.
        while (posicion < nodo.cantidadLlaves() && nodo.getLlaves().get(posicion).compareTo(entrada) < 0) {
            posicion++;
        }
        // Comprobar si encontramos exactamente la entrada.
        if (posicion < nodo.cantidadLlaves() && nodo.getLlaves().get(posicion).compareTo(entrada) == 0) {
            return true;
        }
        // Si llegamos a una hoja, la entrada no existe.
        if (nodo.esHoja()) {
            return false;
        }
        // Continuar la búsqueda en el hijo correspondiente.
        return contieneEntradaRecursivo(nodo.getHijos().get(posicion), entrada);
    }

    // permite comprobar la existencia de una entrada
    // utilizando tanto su llave como su offset. A diferencia de buscar(),
    // no devuelve simplemente la primera coincidencia de una llave.
    // ACTUALIZAR EL OFFSET DE UNA ENTRADA
    // Sustituye el offset anterior por uno nuevo sin modificar la llave.
    
    public boolean actualizarOffset( T valor, long offsetAnterior, long offsetNuevo) {
        // Validar los parámetros recibidos.
        if (valor == null || offsetAnterior < 0 || offsetNuevo < 0) {
            return false;
        }
        // Si ambos offsets son iguales, no necesitamos modificar nada.
        if (offsetAnterior == offsetNuevo) {
            return contieneEntrada(valor, offsetAnterior);
        }
        // Comprobar que la entrada original exista.
        if (!contieneEntrada(valor, offsetAnterior)) {
            return false;
        }
        // Evitar insertar una entrada que ya exista.
        if (contieneEntrada(valor, offsetNuevo)) {
            return false;
        }
        // Si el índice es único, verificar que la llave
        // corresponda al offset que queremos actualizar.
        if (indiceUnico) {
            Long offsetActual = buscar(valor);
            if (offsetActual == null || offsetActual.longValue() != offsetAnterior) {
                return false;
            }
        }
        // Eliminar la entrada utilizando su llave y offset anterior.
        boolean eliminado = eliminar(valor, offsetAnterior);
        if (!eliminado) {
            return false;
        }
        // Insertar nuevamente la misma llave con el nuevo offset.
        return insertar(valor, offsetNuevo);
    }

    // primero valida que la entrada original exista
    // y que el nuevo offset no genere una entrada duplicada. Después
    // elimina la entrada anterior y la inserta nuevamente con su nuevo
    // offset, conservando el orden y las propiedades del árbol B.
    
    //
    //Persistencia del Arbol
    //
    void establecerRaiz(NodoB<T> raiz) {
        if (raiz == null) {
            throw new IllegalArgumentException("La raíz no puede ser nula.");
        }
        this.raiz = raiz;
    }

    // Permite que otra clase del mismo paquete restaure la raíz del árbol.
    // No es público porque su uso está destinado a la persistencia interna.
}

// Funcionamiento: ArbolB administra la estructura completa. La insercion
// coloca cada entrada ordenadamente y divide los nodos que superan el
// maximo permitido, promoviendo una llave al padre. Si se divide la raiz,
// crea una nueva raiz. La busqueda exacta devuelve un offset y la busqueda
// por rango devuelve todas las entradas comprendidas entre ambos limites.