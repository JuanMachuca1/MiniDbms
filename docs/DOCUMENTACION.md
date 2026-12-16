# Mini DBMS — Documentación técnica

Estructuras de Datos II · Proyecto final · Mini DBMS con árbol B y archivos de longitud variable.
Lenguaje: Java 21 (NetBeans, proyecto Ant, sin librerías externas).

---

## 1. Cómo ejecutarlo
1. Abrir la carpeta del proyecto en NetBeans (File → Open Project).
2. **F6** (ejecuta `minidbms.Main`). Requiere JDK 21.
3. Los archivos de datos se crean en la carpeta que elija el usuario (por defecto `datos/`, que se crea sola).

**Flujo de uso:** Archivo → Nuevo → definir campos (menú Campos) → Guardar → menú **Registros** → Ver, buscar y editar registros (introducir, cargar CSV, buscar, comparar, exportar), Cruzar archivos, Vistas, Compactar, Reconstruir índices, Verificar integridad.

**Datos de prueba:** `java generador/GeneradorDatos.java datos/csv-prueba 10000` crea los CSV de aeropuertos, vuelos, pasajeros y reservas (el último número es la cantidad de reservas). El generador es una herramienta aparte; los CSV se cargan con Registros → Cargar CSV.

Nada del caso de la aerolínea está escrito en el código: los archivos, campos, índices y llaves foráneas se definen desde la interfaz.

---

## 2. Módulos

| Paquete | Responsabilidad |
|---|---|
| `almacenamiento` | `ArchivoBinario` (leer y escribir bytes por offset) y `Encabezado` (los 128 bytes del inicio) |
| `metadata` | Tipos de dato, campos, índices definidos, llaves foráneas, validaciones y su formato binario |
| `registros` | `RegistroCodec` (datos de un registro ↔ bytes) y `AlmacenRegistros` (insertar, leer, recorrer, modificar, borrar) |
| `availlist` | `AvailList`: lista doblemente enlazada de huecos dentro del archivo, políticas, división y fusión |
| `ArbolB` | El árbol B (`ArbolB`, `NodoB`, `EntradaIndice`) y su archivo de índice (`PersistenciaArbolB`) |
| `indices` | `GestorIndices`: une los índices definidos en la metadata con los árboles B; `Llave` y `ConversorLlave` adaptan nuestros valores al árbol |
| `nucleo` | `ArchivoBD` (un archivo abierto: crear, abrir, guardar, cerrar, compactar) y `GestorRegistros` (operaciones completas con validaciones, integridad referencial e índices) |
| `carga` | `CargaCSV`: carga en flujo desde CSV |
| `consultas` | `Cruce`: cruce de dos archivos por un campo común |
| `exportacion` | `Exportador`: JSON y XML + XSD, en flujo |
| `ui` | Ventanas (Swing). No validan nada: llaman al núcleo y muestran el resultado o el error |
| `comun` | `ErrorBD` (errores con mensaje para el usuario), `Politica`, `Metricas` |

Ningún dato del usuario hace fallar la aplicación: toda acción de la interfaz pasa por un método `ejecutar` que convierte cualquier error en un mensaje.

---

## 3. Formato del archivo de datos (`.mdat`) — byte por byte

Todos los números en **big-endian**. Un `texto` = 2 bytes de longitud en bytes + UTF-8.

```
byte 0         128                          16512
├──────────────┼────────────────────────────┼─────────────────────────────
│ ENCABEZADO   │ METADATA │ (reservado)     │ registros y huecos intercalados
│ 128 bytes    │ zona de 16 KB              │
```

La metadata vive **en el mismo archivo** (no en uno aparte) para que datos y descripción nunca se separen. La zona reservada de 16 KB permite que crezca sin mover los registros. El encabezado (tamaño fijo) guarda lo que cambia en cada operación, como la cabeza de la avail list; la metadata (tamaño variable) guarda la estructura, que cambia rara vez.

### 3.1 Encabezado (128 bytes)
| Offset | Bytes | Campo |
|---|---|---|
| 0 | 4 | Número mágico `MDBU` (`4D 44 42 55`) |
| 4 | 2 | Versión del formato (1) |
| 6 | 2 | Banderas. Bit 0 = hay cambios en los datos sin índices guardados |
| 8 | 4 | Tamaño del encabezado (128) |
| 12 | 4 | Capacidad de la zona de metadata (16384) |
| 16 | 4 | Bytes usados por la metadata |
| 20 | 4 | CRC32 de la metadata |
| 24 | 8 | Inicio de los datos (16512) |
| 32 | 8 | Cabeza de la avail list (−1 = vacía) |
| 40 | 1 | Política: 1 first-fit, 2 best-fit, 3 worst-fit |
| 41 | 3 | Reservado |
| 44 | 4 | Tamaño mínimo de hueco (25 a 100000; 32 por defecto) |
| 48 | 8 | Registros activos |
| 56 | 8 | Registros eliminados |
| 64 | 8 | Bytes libres (suma de los huecos) |
| 72 | 4 | Cantidad de huecos |
| 76 | 4 | Siguiente id de campo |
| 80 | 8 | Fin de los datos |
| 88 | 8 | Fecha de creación (ms desde 1970) |
| 96 | 8 | Sello de cambios |
| 104 | 8 | Bytes de relleno (fragmentación interna) |
| 112 | 12 | Reservado |
| 124 | 4 | CRC32 de los bytes 0 a 123 |

**Al abrir** se valida en orden: tamaño ≥ 128 → magia (¿es nuestro?) → versión (¿lo entendemos?) → CRC del encabezado (¿está intacto?) → valores con sentido → no truncado → CRC de la metadata → reglas de la metadata. Cada caso tiene su propio mensaje.

### 3.2 Metadata (desde el byte 128)
```
texto  nombre del archivo
2      cantidad de campos
  por campo: 2 id · texto nombre · 1 tipo (1 entero, 2 decimal, 3 texto, 4 fecha, 5 booleano)
             · 2 longitud máxima (0 si no es texto) · 1 banderas (bit0 obligatorio, bit1 llave
             primaria, bit2 tiene valor por defecto) · [2 + n valor por defecto]
2      cantidad de índices
  por índice: 2 id del campo · 2 orden · 1 banderas (bit0 único, bit1 de la llave primaria,
              bit2 construido) · texto archivo del índice (<nombre>_c<id>.midx)
2      cantidad de llaves foráneas
  por llave foránea: 2 id del campo · texto archivo referido (siempre hacia su llave primaria)
```
Los índices y las llaves foráneas apuntan al **id** del campo, que nunca cambia ni se reutiliza: renombrar un campo solo cambia la metadata.

### 3.3 Valores
| Tipo | Bytes | Representación |
|---|---|---|
| Entero | 8 | `long` |
| Decimal | 8 | IEEE 754 (`double`) |
| Texto | n | UTF-8 (la longitud va aparte) |
| Fecha | 4 | Días desde el 1970-01-01 |
| Booleano | 1 | 1 / 0 |

### 3.4 Registro
```
┌──────────┬────────┬──────────┬─────────────────────────────┬─────────┬──────────┐
│ tamTotal │ estado │ tamDatos │ DATOS                       │ relleno │ tamTotal │
│ 4        │ 1 'A'  │ 4        │ mapa de nulos + valores     │ 0..n    │ 4        │
└──────────┴────────┴──────────┴─────────────────────────────┴─────────┴──────────┘
```
- **Datos:** un **mapa de nulos** (1 bit por campo, encendido = vacío; `(campos + 7) / 8` bytes) y luego, en el orden de los campos, el valor de cada campo no vacío. **Solo los textos llevan prefijo de longitud** (2 bytes); los demás tienen tamaño fijo. Con prefijo, ningún texto puede romper el registro.
- **Tamaño mínimo: 25 bytes**, lo que ocupa un hueco, para que todo registro pueda convertirse en hueco al borrarse.
- **`tamTotal` al final (boundary tag):** desde cualquier registro se sabe cuánto mide el anterior (los 4 bytes justo antes de su offset).
- El **offset** de un registro es su dirección: lo guardan los índices.

### 3.5 Hueco (registro borrado)
```
┌──────────┬───────┬───────────┬───────────┬─────────┬──────────┐
│ tamTotal │  '*'  │ anterior  │ siguiente │ basura  │ tamTotal │
│ 4        │  1    │ 8         │ 8         │ ...     │ 4        │   mínimo 25 bytes
└──────────┴───────┴───────────┴───────────┴─────────┴──────────┘
```
Los huecos forman una **lista doblemente enlazada** guardada dentro del propio archivo; el encabezado guarda la cabeza. Sobrevive al cerrar y abrir sin estructuras en memoria.

### 3.6 Archivo de índice (`.midx`, un archivo por índice)
| Bytes | Contenido |
|---|---|
| 4 | Identificador `0x41524231` |
| 4 | Versión (1) |
| 4 | Orden del árbol |
| 1 | Índice único (1) o no (0) |
| 4 | Cantidad total de llaves |
| … | Los nodos en **preorden**: por nodo, 1 byte "es hoja", 4 bytes cantidad de llaves *k*, *k* × (valor: 2 bytes de largo + bytes · 8 bytes offset), y si no es hoja, sus *k* + 1 hijos a continuación |

Al cargar se verifica el identificador, la versión, que la cantidad de llaves coincida y la estructura completa del árbol.

**Validez de los índices:** los árboles viven completos en memoria y se guardan al cerrar. Antes del primer cambio en los datos se enciende el bit 0 de las banderas del encabezado; al cerrar, después de guardar los `.midx`, se apaga. Si al abrir la bandera está encendida (el programa se cerró mal), o falta o está dañado un `.midx`, o cambió el orden o la clase del índice, ese índice se **reconstruye** recorriendo el archivo de datos.

---

## 4. Algoritmos

### 4.1 Insertar
1. Validar: valores por defecto, obligatorios, tipos, longitud de textos, llave primaria y demás índices únicos sin repetir, llaves foráneas existentes en el índice primario del archivo referido. **Nada se escribe si algo falla.**
2. Buscar un hueco con la política del archivo; si no hay, escribir al final.
3. Actualizar todos los índices con (valor, offset).

### 4.2 Avail list: políticas, división y fusión
- **First-fit:** el primer hueco de la lista donde cabe. **Best-fit:** el más pequeño donde cabe. **Worst-fit:** el más grande.
- **División:** si al usar un hueco sobran al menos *tamaño mínimo de hueco* bytes, el hueco se **achica** (conserva su lugar y sus enlaces; cambian sus dos `tamTotal`) y el registro se escribe en la **parte final** del hueco. Si sobra menos, el registro ocupa el hueco entero y el sobrante queda como **relleno** (fragmentación interna).
- **Borrar = liberar con fusión:** con el boundary tag se mira el vecino de la izquierda (`offset − 4` → su tamaño → su inicio) y con `offset + tamTotal` el de la derecha. Si alguno es hueco, se **saca de la lista** (gracias al doble enlace, sin recorrerla: `anterior.siguiente = siguiente`, `siguiente.anterior = anterior`) y se une. El hueco resultante entra al frente de la lista. Así nunca quedan dos huecos pegados.
- Orden de escritura: al agregar un hueco, primero se guarda la cabeza vieja como su siguiente y después se cambia la cabeza (al revés se formaría un ciclo). Una búsqueda que da más pasos que huecos existentes detecta un ciclo y se rechaza.

### 4.3 Modificar un registro que cambia de tamaño
- **Si cabe en su espacio:** se escribe en el mismo lugar. Si sobran al menos *mínimo* bytes, el sobrante pasa a la avail list (fusionándose con el vecino derecho si es hueco); si no, queda como relleno.
- **Si no cabe:** el registro se **mueve**: se inserta en un hueco o al final y su espacio viejo se libera. Todos los índices que apuntaban al offset viejo se actualizan (en cada índice se elimina la entrada vieja y se inserta la nueva, porque en un índice no único el offset es parte de la llave).
- Si cambia un campo indexado, su llave se elimina del árbol y se inserta la nueva. Si cambia la llave primaria, se valida que la nueva no exista y que ningún registro de otro archivo apunte a la vieja.

### 4.4 Árbol B de orden *m*
- Máximo *m − 1* llaves y *m* hijos por nodo; mínimo ⌈m/2⌉ − 1 llaves en un nodo que no es raíz. Cambiar el orden es cambiar el parámetro del índice y reconstruirlo.
- **Índices no únicos:** la llave es (valor, offset): toda entrada es única y buscar un valor es un rango sobre ese valor.
- **Inserción:** siempre en una hoja; si se desborda, se divide y la llave del medio sube al padre; si se divide la raíz, el árbol crece por arriba.
- **Búsqueda por rango:** recorrido en orden que entra solo a los hijos que pueden contener llaves del rango (hijo *i*: si la llave *i − 1* ≤ fin y la llave *i* ≥ inicio) y se detiene al pasar el final.
- **Eliminación (de abajo hacia arriba):** en una hoja se quita la llave; en un nodo interno se sustituye por su **predecesor** y se elimina el predecesor de la hoja. Al volver de la recursión, si un hijo quedó con menos del mínimo, se **redistribuye** con un hermano que tenga llaves de sobra (la llave gira a través del padre) o, si ninguno puede, se **fusiona** con un hermano junto con la llave separadora del padre. Si la raíz queda sin llaves, su único hijo pasa a ser la raíz (el árbol decrece). Este orden funciona con órdenes pares e impares: la fusión junta (mínimo − 1) + 1 + mínimo llaves, que siempre caben.

### 4.5 Cruce de archivos
Se recorre el primer archivo registro por registro y cada valor del campo común se busca en el **índice** del campo del segundo archivo (si no tiene índice, se ofrece crearlo). Nunca se carga ningún archivo completo: en memoria solo quedan los pares de offsets del resultado. Soporta 1:1 y 1:N, con dos modos: solo relacionados o todos los del primero marcando los que no tienen coincidencia.

### 4.6 Integridad referencial
Al introducir o modificar, cada llave foránea debe existir en el índice primario del archivo referido (de la misma carpeta; si no está, se rechaza). Al borrar o cambiar la llave primaria, se revisan los archivos de la carpeta que declaran una llave foránea hacia este archivo: si algún registro apunta al valor, se rechaza.

### 4.7 Compactación
Se reescribe el archivo registro por registro hacia `nombre.mdat.tmp`; solo si todo termina bien, el temporal reemplaza al original (si falla, el original queda intacto). Al reabrir, los índices se reconstruyen.

### 4.8 Cambios de campos con registros existentes
Con registros, la interfaz permite **renombrar** campos (solo cambia la metadata) y definir o quitar índices (se reconstruyen). Agregar, cambiar el tipo, reducir la longitud o borrar campos solo se permite cuando el archivo no tiene registros.

---

## 5. Resultados con el caso de prueba

Datos generados: 50 aeropuertos, 1,000 vuelos, 5,000 pasajeros y 10,000 reservas (con observaciones de largo variable), cargados desde CSV con todas las validaciones.

### 5.1 Búsqueda con y sin índice
| Búsqueda | Registros leídos | Nodos visitados | Resultados | Tiempo |
|---|---|---|---|---|
| Reservas del vuelo 500, **con índice** (árbol B, orden 6) | 11 | 10 | 11 | ~1 ms |
| Reservas del vuelo 500, **sin índice** (secuencial) | 10,000 | 0 | 11 | ~200 ms |
| Vuelos de marzo (rango de fechas), con índice | 85 | 31 | 85 | < 1 ms |
| Cruce Reservas × Vuelos (por VueloID) | 20,000 | 64,921 | 10,000 | ~230 ms |

Con índice se leen solo los registros que coinciden; sin índice se lee el archivo completo: el costo pasa de O(n) a la altura del árbol más los resultados.

### 5.2 Las tres políticas de la avail list
Misma secuencia de 4,000 inserciones y borrados aleatorios sobre el mismo archivo, mínimo de hueco 32:

| Política | Huecos al final | Bytes libres | Fin de los datos |
|---|---|---|---|
| First-fit | 122 | 6,255 | 90,469 |
| Best-fit | **8** | **438** | **84,096** |
| Worst-fit | 220 | 11,083 | 98,559 |

En esta secuencia best-fit dejó menos huecos y un archivo más chico; worst-fit gastó los huecos grandes y dejó más fragmentación externa. Ninguna política gana siempre: depende de la secuencia de tamaños. En todos los casos no quedó ningún par de huecos pegados (la fusión funciona) y la suma de los huecos coincide con los bytes libres del encabezado.

### 5.3 Borrado masivo y reutilización
Borrar las 3,290 reservas canceladas dejó 2,223 huecos (572,182 bytes libres, ya fusionados). Insertar 500 reservas nuevas después **no hizo crecer el archivo**: todas entraron en huecos.

---

## 6. Contribución
| Integrante | Partes |
|---|---|
| Juan | Formato del archivo, encabezado y metadata, menús Archivo y Campos, interfaz, registros de longitud variable, avail list (políticas, división y fusión), modificación con movimiento, compactación, integración de los registros con los índices, integridad referencial, cruce, carga CSV, exportación, vistas |
| Elian | Árbol B: inserción con división, búsqueda exacta y por rango, eliminación con redistribución y fusión, índices no únicos, actualización de offset, verificación de la estructura y archivo de índice `.midx` |

El historial de Git respalda la contribución de cada uno.
