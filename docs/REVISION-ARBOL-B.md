# Revisión del árbol B (commit "Corregir error con el primer Push")

> ✅ **Resuelto** en el commit "Segundo Intento de Push": las dos pruebas de `docs/pruebas-arbolb` pasan completas (órdenes 3, 4, 5, 6 y 8).

**Estado:** compila ✅. La inserción, la búsqueda exacta, la persistencia en `.midx` y `actualizarOffset` funcionan. Hay **dos errores** que hacen fallar la eliminación y la búsqueda por rango. Los dos se corrigen en `ArbolB.java`.

Se probó con 6,000 inserciones, búsquedas por rango, guardar y cargar, y eliminación de todas las llaves en orden aleatorio, con órdenes 3, 4, 5, 6 y 8, revisando `verificarIntegridad()` en el camino.

| Prueba | Antes | Después de corregir |
|---|---|---|
| Eliminar con orden 4, 6 y 8 | ✅ | ✅ |
| Eliminar con orden **3 y 5** | ❌ el árbol queda inválido en la 1.ª o 2.ª eliminación | ✅ |
| Rango 100..180 sobre las llaves 0..999 | ❌ devuelve 5 (orden 3) o 22 (orden 6) en vez de 81 | ✅ 81 |
| Rango con valores repetidos | ❌ devuelve 30 de 165 | ✅ 165 |

---

## Error 1: la eliminación falla con órdenes impares

**Por qué:** la eliminación actual es "de arriba hacia abajo": antes de bajar a un hijo que tiene el mínimo de llaves, lo **fusiona** con su hermano. Una fusión junta `mínimo + 1 + mínimo` llaves.

| Orden | Mínimo `⌈m/2⌉ − 1` | Fusión `2·mínimo + 1` | Máximo `m − 1` | ¿Cabe? |
|---|---|---|---|---|
| 4 | 1 | 3 | 3 | ✅ |
| 6 | 2 | 5 | 5 | ✅ |
| **3** | 1 | **3** | 2 | ❌ |
| **5** | 2 | **5** | 4 | ❌ |

Con orden impar, el nodo fusionado **tiene una llave de más**. El enunciado pide probar con orden 3, 4, 5, 6 u 8, así que hay que soportarlos todos.

**La corrección:** eliminar "de abajo hacia arriba": primero se quita la llave y, **al volver** de la recursión, si el hijo quedó con menos del mínimo, se repara (redistribución o fusión). Así la fusión junta `(mínimo − 1) + 1 + mínimo = 2·mínimo` llaves, que siempre cabe. Es exactamente lo que pide el enunciado: "redistribución con un hermano y fusión de nodos" cuando hay underflow.

Reemplazar **`eliminarRecursivo`** y **`eliminarDeNodoInterno`** por estos dos métodos (`asegurarEspacioEnHijo`, `redistribuir...` y `fusionarNodos` se quedan como están):

```java
    // ELIMINACION RECURSIVA (de abajo hacia arriba)
    // Baja hasta la llave, la quita y, al volver, repara el hijo que quedó
    // con menos llaves que el mínimo (redistribución o fusión).
    private boolean eliminarRecursivo(NodoB<T> nodo, EntradaIndice<T> entrada) {
        int posicion = 0;
        while (posicion < nodo.cantidadLlaves() && nodo.getLlaves().get(posicion).compareTo(entrada) < 0) {
            posicion++;
        }
        boolean estaAqui = posicion < nodo.cantidadLlaves()
                && nodo.getLlaves().get(posicion).compareTo(entrada) == 0;
        // CASO HOJA: se quita la llave si está.
        if (nodo.esHoja()) {
            if (estaAqui) {
                nodo.getLlaves().remove(posicion);
            }
            return estaAqui;
        }
        // CASO NODO INTERNO: se sustituye por su predecesor y se elimina el predecesor de la hoja.
        if (estaAqui) {
            EntradaIndice<T> predecesor = obtenerPredecesor(nodo.getHijos().get(posicion));
            nodo.getLlaves().set(posicion, predecesor);
            eliminarRecursivo(nodo.getHijos().get(posicion), predecesor);
            repararHijo(nodo, posicion);
            return true;
        }
        // NO ESTÁ AQUÍ: bajar al hijo correspondiente y reparar al volver.
        boolean eliminado = eliminarRecursivo(nodo.getHijos().get(posicion), entrada);
        if (eliminado) {
            repararHijo(nodo, posicion);
        }
        return eliminado;
    }

    // REPARAR UN HIJO CON UNDERFLOW
    // Si el hijo quedó con menos llaves que el mínimo, pide prestado a un hermano
    // o se fusiona con él (asegurarEspacioEnHijo ya hace las dos cosas).
    private void repararHijo(NodoB<T> padre, int posicion) {
        if (padre.getHijos().get(posicion).cantidadLlaves() >= obtenerMinimoLlaves()) {
            return;
        }
        asegurarEspacioEnHijo(padre, posicion);
    }
```

El decrecimiento de la raíz ya está bien en `eliminar(valor, offset)`: si la raíz queda con 0 llaves, su único hijo pasa a ser la raíz.

---

## Error 2: la búsqueda por rango salta hijos que sí tienen llaves del rango

**Por qué:** en `buscarRangoRecursivo`, la condición para entrar al **último hijo** compara con `valorInicial`, cuando debe compararse con `valorFinal`. El último hijo tiene llaves **mayores** que la última llave del nodo, así que hay que entrar si esa llave es `<= valorFinal`.

Además, para **visitar solo los nodos que intersectan el rango** (lo pide el enunciado), al hijo `i` hay que entrar solo si la llave `i` es `>= valorInicial` (si no, todo ese hijo es menor que el rango).

**La corrección**, dos líneas en `buscarRangoRecursivo`:

```java
// dentro del for, para el hijo izquierdo de la llave i:
boolean puedeContener = (i == 0 || nodo.getLlaves().get(i - 1).getValor().compareTo(valorFinal) <= 0)
        && entrada.getValor().compareTo(valorInicial) >= 0;
```

```java
// después del for, para el último hijo:
boolean puedeContener = nodo.getLlaves().get(cantidad - 1).getValor().compareTo(valorFinal) <= 0;
```

---

## Pendiente para la integración
1. **Paquete:** mover las clases de `ArbolB` a **`minidbms.indices`** (clic derecho en el paquete → Refactor → Rename). Un paquete con el mismo nombre que una clase confunde.
2. **`.DS_Store`:** son archivos de sistema de Mac. Ya están en el `.gitignore`; para quitarlos del repositorio: `git rm --cached .DS_Store src/.DS_Store`.
3. **Ramas:** trabajar en una rama (`git checkout -b indices`) y no directo en `main`.
4. **Métricas:** contar los **nodos visitados** en `buscar`, `buscarTodos` y `buscarPorRango` (lo pide la pantalla de comparación con y sin índice).
5. **Antes de cada commit:** Clean and Build debe decir **BUILD SUCCESSFUL**.
