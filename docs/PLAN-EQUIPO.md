# Plan de equipo — Mini DBMS (desde cero)

**Entrega y revisión final: jueves 17 de diciembre de 2026.**
Trabajo: del miércoles 9 al miércoles 16. Calendario reajustado el miércoles 9 (ver sección 4).

| | Persona |
|---|---|
| **A** | Juan |
| **B** | Compañero |

---

## 1. La decisión: empezar el código desde cero

El código anterior de la Parte 1 se borra de `main` (sigue existiendo en los commits viejos del historial de Git). Se empieza con el proyecto vacío y **cada línea se escribe entendiéndola**.

**Qué se conserva:** las *decisiones de diseño* ya probadas (archivo binario con encabezado de 128 bytes, metadata en una zona de 16 KB dentro del mismo archivo, big-endian, CRC). Se vuelven a estudiar y a escribir, pero no se vuelven a discutir: así se gana tiempo.

**El costo, dicho claro:** rehacer la Parte 1 le toma a A del miércoles 9 al viernes 11. Por eso B **empieza el árbol B sin esperar**, porque el árbol no depende de la Parte 1.

---

## 2. Cómo se reparte

Los dos módulos grandes del enunciado casi no se tocan. Cada uno avanza solo y se unen el **lunes 14**.

```
          A (Juan)                              B (Compañero)
   ┌───────────────────────┐            ┌───────────────────────┐
   │ Parte 1 desde cero    │            │ ÁRBOL B en memoria    │
   │ REGISTROS en el .mdat │            │ y archivo .midx       │
   │ y AVAIL LIST          │            │ CRUCE y EXPORTACIÓN   │
   └──────────┬────────────┘            └──────────┬────────────┘
              │       lunes 14: INTEGRACIÓN         │
              └─────────► cada registro ◄───────────┘
                          actualiza sus índices
```

### A — Juan: el archivo de datos
| Tema | Puntos del enunciado |
|---|---|
| Parte 1: menú Archivo, metadata, menú Campos | Revisión inicial + 10 |
| Registros: introducir, leer, listar paginado, borrar, modificar con movimiento | 15 |
| Avail list: first, best y worst-fit, división, fusión, compactación | 15 |
| Carga desde CSV en flujo | (dentro de registros) |
| Cambios de campos con registros existentes | (dentro de los 10 de campos) |
| Vistas: avail list y mapa del archivo | (dentro de los 10 de visualización) |

### B — Compañero: los índices y las consultas
| Tema | Puntos del enunciado |
|---|---|
| Árbol B: inserción, búsqueda exacta y por rango, orden configurable | 15 |
| Árbol B: eliminación completa, no únicos, actualizar offset, `.midx`, reconstrucción | 15 |
| Cruce de archivos e integridad referencial | 10 |
| Métricas y pantalla de comparación con y sin índice | (dentro de los 10 de métricas) |
| Vista del árbol B | (dentro de los 10 de visualización) |
| Exportación JSON y XML + XSD | 5 |
| Verificar integridad | (dentro de los 5 de robustez) |

### Archivos: cada uno tiene dueño
**Solo el dueño edita su archivo.** Si necesitas algo en uno del otro, se lo pides.

| Dueño | Paquetes |
|---|---|
| **A** | `almacenamiento`, `metadata`, `availlist`, `carga`, `nucleo`, `ui/FrmPrincipal` y las ventanas de campos y registros |
| **B** | `indices`, `consultas`, `exportacion`, `comun/Metricas`, `ui/FrmArbol`, `ui/FrmComparacion`, `ui/FrmCruce` |

> ⚠️ Los archivos `.form` de NetBeans casi no se pueden mezclar si dos personas los editan. `FrmPrincipal` es solo de A; las ventanas de B se abren desde un menú que A agrega el lunes 14.

---

## 3. El contrato: lo que cada uno le promete al otro

**B le entrega a A, `indices/ArbolB`.** El árbol no sabe de tipos de dato: recibe un *comparador* que sabe ordenar los valores. Así B puede empezar ya, probando con números, sin esperar la Parte 1.
```java
new ArbolB(int orden, Comparator<Object> comparador, boolean unico)
void insertar(Object valor, long offset) throws ErrorBD   // único: rechaza repetidos
boolean eliminar(Object valor, long offset)
List<Long> buscar(Object valor, Metricas m)                 // offsets con ese valor
void rango(Object desde, Object hasta, Metricas m, Consumer<Long> porCadaOffset)
void actualizarOffset(Object valor, long viejo, long nuevo)
void guardar(File archivo) / static ArbolB cargar(File archivo)
```

**A le entrega a B, `almacenamiento/AlmacenRegistros`:**
```java
long insertar(Object[] valores)                 // devuelve el offset
Object[] leer(long offset, Metricas m)          // valores en el orden de los campos
void borrar(long offset)
long modificar(long offset, Object[] nuevos)    // devuelve el offset (puede cambiar)
void recorrer(Metricas m, BiConsumer<Long, Object[]> porCadaRegistro)
```

**Compartido:**
- `comun/Metricas` (lo escribe B al empezar): registros leídos, nodos visitados, resultados, milisegundos.
- El comparador por tipo de dato se escribe el domingo 13, cuando `TipoDato` ya existe en `main`. Lo usan el árbol B y la búsqueda secuencial, **para que las dos den el mismo resultado**.

Un registro en memoria es un **`Object[]`** con un valor por campo, en el orden de la metadata. `null` = vacío.

---

## 4. Calendario

> **Reajuste del martes 15:** quedan dos días. Lo que no alcance se recorta en el orden de abajo; los **cambios de campos con registros** se limitan a archivos sin registros si no da el tiempo.
>
> **Reajuste del miércoles 9:** el lunes 7 se hizo la limpieza del repositorio; el martes 8 no hubo avance. Se recuperan los dos días comprimiendo la Parte 1 y moviendo la integración al **lunes 14**. No queda ningún día de sobra.

| Día | A — Juan | B — Compañero |
|---|---|---|
| ~~Lun 7~~ | ✅ Limpieza del repositorio | Instalar JDK 21 y NetBeans. Clonar. Conseguir las presentaciones de árbol B |
| ~~Mar 8~~ | — | — |
| **Mié 9** (noche) | **Clase 0:** el proyecto y Git. **Clase 1:** archivos binarios | `Metricas`. `NodoB`, búsqueda exacta, imprimir por niveles (probando con números) |
| **Jue 10** | **Clase 2:** tipos de dato y valores. **Clase 3:** campos, metadata y validaciones. **Clase 4:** encabezado y metadata en bytes | Inserción con división y crecimiento por la raíz |
| **Vie 11** | **Clase 5:** crear, abrir y guardar. **Clase 6:** la interfaz en el editor visual. ✅ **Parte 1 lista** | Búsqueda por rango. Índices no únicos (valor + offset) |
| **Sáb 12** | **Clase 7:** formato del registro. Insertar, leer, recorrer, listar paginado, borrar | Eliminación: hoja, nodo interno, redistribución |
| **Dom 13** | **Clase 8:** avail list. First, best y worst-fit, división y fusión con boundary tags | Eliminación: fusión y decrecimiento de la raíz. `.midx`. Orden configurable. Comparador por tipo |
| ~~Lun 14~~ | ✅ Registros (insertar, leer, recorrer, borrar). Merge con el árbol B | ✅ Primer árbol B subido (con 2 errores: eliminación con orden impar y rango) |
| **Mar 15** | ✅ Avail list (3 políticas, división, fusión). **Integración:** índices que se actualizan al insertar y borrar, búsqueda por índice o secuencial. Modificar con movimiento | Corregir los 2 errores (`docs/REVISION-ARBOL-B.md`) y correr `docs/pruebas-arbolb`. Contar nodos visitados. Integridad referencial |
| **Mié 16** | Ventana de registros (introducir, listar, buscar, borrar). **Carga CSV.** Compactación. Vistas sencillas de avail list y mapa | Cruce 1:1 y 1:N. Pantalla de comparación con y sin índice. Exportación JSON y XML + XSD. Vista del árbol |
| **Mié 16, noche** | **Juntos:** cargar los 4 archivos con los datos, las demostraciones mínimas del enunciado y **ensayo** de preguntas | **Juntos:** ídem |
| **Jue 17** | **Entrega y revisión** | **Entrega y revisión** |

### Si el tiempo no alcanza, se recorta en este orden
1. La prueba con 100,000 registros (es punto extra).
2. Detalles visuales de las vistas.
3. Carga en JSON (basta CSV, según lo que diga el docente).
4. De los cambios de campos con registros, dejar primero agregar y renombrar; después cambiar tipo, reducir longitud y borrar.

**Nunca se recorta:** árbol B completo, avail list con fusión, modificar con movimiento, integración con índices, cruce e integridad referencial.

---

## 5. Ritmo de cada día

| Momento | Qué |
|---|---|
| Inicio | `git pull` y repasar lo que hizo el otro ayer |
| Bloques de trabajo | Cada uno en su parte, con commits pequeños |
| **Fin del día (30 min)** | **Reunión:** cada uno **explica su código al otro** en pantalla. Se unen las ramas en `main` |

La reunión no es opcional: en la defensa **cada integrante responde sobre cualquier parte** y la penalización individual llega al 50 %.

---

## 6. Git
- Cada uno trabaja en **su rama**: A en `registros`, B en `indices`.
- Commits **pequeños y frecuentes**, con mensajes claros: `feat(availlist): fusion con boundary tags`.
- Cada noche: subir la rama y abrir un *Pull Request* hacia `main`, que **el otro revisa** y une.
- Cada mañana: traer lo de `main` a la propia rama.
- **Cada uno hace commits con su propio usuario**: la contribución se evalúa con el historial.

---

## 7. Cómo aprende A cada tema
Cada tema es una clase:
1. **Concepto** con un dibujo en texto: bytes, offsets, nodos.
2. **Por qué** se hace así y qué alternativa se descartó.
3. **Antes de ver el código**, A intenta decir qué debería hacer.
4. **Código en bloques pequeños**, escrito por A (no pegado), y explicado parte por parte.
5. **Prueba** que se ejecuta y se mira.
6. **Commit** con su mensaje.
7. **Preguntas tipo defensa**, respondidas sin mirar.

Las ventanas se arman con el **editor visual de NetBeans**, paso a paso.

---

## 8. Material que hay que conseguir
- [ ] Presentaciones de clase de **árbol B** (inserción y eliminación), para B.
- [ ] El **juego de datos** de la aerolínea, o al menos su formato.
- [ ] Respuestas del docente: CSV o JSON, formato de fecha, si `FechaSalida` trae hora, mayúsculas en búsquedas, filas con errores.
