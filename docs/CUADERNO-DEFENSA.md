# Cuaderno de defensa

Preguntas probables de la defensa, clase por clase, con su respuesta corta.
**Cómo usarlo:** tapa la respuesta, contesta en voz alta y compara. Diez minutos cada noche.

---

## Clase 0 — El proyecto y Git

**¿Qué es `build.xml` y por qué se sube a GitHub?**
La receta para compilar el proyecto con Ant. Sin ella nadie podría compilarlo en otra computadora.

**¿Por qué la carpeta `build` no se sube?**
Porque son los `.class` compilados y se vuelven a generar cada vez que se compila.

**¿Qué indica `main.class` en `nbproject/project.properties`?**
Por qué clase empieza el programa (`minidbms.Main`). Si apunta a una clase sin `main`, no arranca.

**¿Diferencia entre commit y push?**
El commit guarda los cambios en el historial de mi computadora. El push los sube a GitHub; solo entonces los ve mi compañero.

---

## Clase 1 — Archivos binarios

**¿Qué es un offset?**
La posición de un byte dentro del archivo, contada desde 0.

**¿Por qué guardar el número 1000 en binario y no como texto?**
En binario siempre ocupa lo mismo (8 bytes para un entero, valga 7 o 1000). Así sé cuántos bytes leer y dónde empieza el siguiente dato.

**¿Qué es endianness y cuál usamos?**
El orden de los bytes de un número. Usamos big-endian (el byte más importante primero), que es el de Java. Lo importante es no cambiarlo nunca.

**¿Cómo se guarda un texto?**
2 bytes con su longitud en bytes y luego sus letras en UTF-8. "Peña" = `00 05 50 65 C3 B1 61` (la ñ ocupa 2 bytes). Con el prefijo, ningún carácter puede romper la lectura.

**¿Por qué el constructor de `ArchivoBinario` es privado?**
Porque `new RandomAccessFile(ruta, "rw")` crea el archivo vacío si no existe. Con el constructor privado, todos entran por `crear` (que no pisa uno existente) o `abrir` (que exige que exista).

**¿Por qué `leer` valida antes de crear el arreglo?**
Para no pedir una cantidad absurda de memoria si los datos están dañados. Es programación defensiva.

---

## Clase 2 — Tipos de dato y valores

**¿Qué tipos de dato existen y cuánto ocupa cada uno?**
Entero 8 bytes, decimal 8, fecha 4 (días desde 1970), booleano 1, texto variable (prefijo + letras).

**¿Por qué `TipoDato` tiene un código numérico?**
Al disco va el código (1 byte), que nunca cambia. La etiqueta es para el usuario y se puede cambiar sin romper archivos viejos.

**Si agrego un tipo nuevo, ¿qué me avisa si olvido un `switch`?**
El compilador: un `switch` sobre un `enum` que no cubre todos los casos no compila.

**¿Por qué un campo vacío se convierte en `null` y no en 0?**
Porque 0 es un valor real y vacío es "no hay valor". Con `null` se puede detectar un obligatorio vacío o aplicar el valor por defecto.

**¿Qué hace `Valores.convertir`?**
Convierte el texto que escribe el usuario en un valor del tipo correcto, o lo rechaza con un `ErrorBD` claro.

---

## Clase 3 — Campos, metadata y validaciones

**¿Qué es la metadata?**
La descripción del archivo: su nombre y tres listas, campos, índices y llaves foráneas.

**¿Para qué sirve el id de cada campo?**
Los índices y las llaves foráneas apuntan al id, no al nombre. Así renombrar un campo no rompe nada. El id nunca cambia ni se reutiliza.

**¿Dónde se valida la llave primaria?**
En el `Validador`, en dos momentos: `validarCampo` impide dos (al agregar o modificar) y `validarTodo` exige exactamente una (al guardar y al abrir). El cero se permite mientras se definen los campos.

**¿Por qué `campos()` devuelve una lista no modificable?**
Para que nadie agregue campos saltándose al `Validador`.

**¿Por qué `Campo` es un `record`?**
Porque sus datos no cambian. Para modificar se crea un campo nuevo, se valida y solo entonces reemplaza al viejo.

**¿Qué hace `sincronizarPrimaria`?**
Mantiene el índice único automático de la llave primaria que pide el enunciado: lo crea, lo mueve o lo convierte en único.

---

## Clase 4 — Encabezado y metadata en bytes

**¿La metadata está en el mismo archivo o en otro?**
En el mismo archivo de datos: encabezado de 128 bytes y, desde el byte 128, una zona reservada de 16 KB para la metadata. Así nunca se separan.

**¿Por qué separar encabezado y metadata?**
Por qué tan seguido cambian. El encabezado (tamaño fijo) guarda lo que cambia en cada operación, como la cabeza de la avail list en el byte 32. La metadata (tamaño variable) cambia rara vez.

**¿Magia, versión y CRC?**
Magia = ¿es nuestro? Versión = ¿lo entendemos? CRC = ¿está intacto? Un archivo nuestro dañado pasa la magia; lo atrapa el CRC.

**¿Qué es el CRC?**
Una huella de 4 bytes calculada con todos los bytes. Si cambia uno, la huella cambia. Se calcula al guardar y se compara al abrir.

**¿Por qué el CRC del encabezado va al final, en el byte 124?**
Porque se calcula con todos los demás bytes del encabezado: primero hay que escribirlos.

**¿Por qué la metadata se empaca con `ByteArrayOutputStream` y no con `ByteBuffer`?**
Porque no sabemos de antemano cuánto medirá; esa caja crece sola. El encabezado sí mide siempre 128.

**¿Cómo se guarda un campo?**
id (2) · nombre (2 + letras) · tipo (1) · longitud máxima (2) · banderas (1) · valor por defecto (solo si existe).

**¿Qué es el byte de banderas?**
Varios sí/no en un solo byte, un bit cada uno: obligatorio = 1, llave primaria = 2, valor por defecto = 4. Obligatorio + llave primaria = 3.

**¿Cómo sabe el programa cuántos bytes de metadata leer?**
El encabezado guarda `tamMeta` (cuántos bytes mide) y `crcMeta` (su huella).

**¿Por qué `long` en las posiciones?**
Un `int` solo llega a unos 2 GB y se volvería negativo. Para números pequeños, como `tamMeta`, basta `int`.

---

## Clase 5 — Crear, abrir y guardar

**¿Qué hace `ArchivoBD`?**
Representa un archivo abierto y une el disco (`ArchivoBinario`), el encabezado y la metadata. La ventana solo habla con ella.

**¿Qué pasa si `crear` falla a la mitad?**
Cierra y borra el archivo a medias, y vuelve a lanzar el error. Nunca queda un archivo incompleto.

**¿Por qué `crear` escribe 16512 ceros?**
Para que el archivo ya mida el encabezado más la zona de metadata y nunca sea más corto de lo que dice ser.

**¿Qué revisa `abrir`, en orden?**
1) Que mida al menos 128 bytes. 2-4) Magia, versión y CRC del encabezado (`Encabezado.desdeBytes`). 5) Que no esté truncado (largo ≥ `finDatos`). 6) El CRC de la metadata. 7) Las reglas (`validarTodo`). Si algo falla, cierra el archivo.

**¿Por qué se lee primero el encabezado?**
Porque dice cuántos bytes mide la metadata (`tamMeta`) y cuál es su huella (`crcMeta`).

**¿Qué pasa al guardar, en orden?**
Validar todo (exactamente una llave primaria) → metadata a bytes → ¿cabe en 16 KB? → tamaño y CRC al encabezado → escribir la metadata en el byte 128 → escribir el encabezado en el byte 0 → guardar las copias.

**¿Por qué el encabezado se escribe después de la metadata?**
Porque describe a la metadata (lleva su tamaño y su CRC): primero lo descrito, al final la descripción.

**¿Cómo sabe el programa que hay cambios sin guardar?**
`hayCambios` convierte la metadata y el encabezado actuales a bytes y los compara con las copias de lo que hay en disco.

**¿Cómo se valida una llave foránea?**
Se abre el archivo referido (en la misma carpeta), se lee su llave primaria y se exige el mismo tipo.

---

## Clase 6 — La interfaz

**¿La ventana valida algo?**
No. Pide datos y llama a `ArchivoBD` o `Metadata`, que validan. La ventana solo muestra el resultado o el error.

**¿Por qué ningún error tumba la aplicación?**
Todas las opciones del menú pasan por `ejecutar`, que atrapa `ErrorBD` (aviso), `IOException` (disco) y cualquier otra `Exception`, muestra un mensaje y refresca la pantalla.

**¿Qué hace `soltarArchivo`?**
Antes de abrir, crear, cerrar o salir: si hay cambios pregunta si guardar. Sí → guarda (si falla, el archivo sigue abierto). No → cierra sin guardar. Cancelar → no hace nada.

**¿Por qué el filtro `.mdat` del diálogo de abrir no es una seguridad?**
Porque el usuario puede elegir "Todos los archivos" y cualquiera puede renombrar un archivo. La seguridad real es la magia.

**¿Qué es un modelo de tabla?**
El `JTable` no guarda datos: le pregunta al modelo cuántas filas hay y qué va en cada celda. `ModeloTablaCampos` lee de la metadata.

**¿Qué es un diálogo modal?**
Bloquea la ventana principal mientras está abierto, y `setVisible(true)` espera a que se cierre.

**Si el docente pide un tipo de dato nuevo, ¿hay que cambiar la ventana?**
No: el combo de tipos se llena desde el `enum TipoDato`.

---

## Clase 7 — Registros de longitud variable

**¿Por qué registros de longitud variable y no fijos?**
El enunciado pide que cada registro ocupe solo lo que necesita. Con registros fijos se desperdicia espacio (fragmentación interna) y se cortan los textos largos.

**¿Qué se pierde con registros variables?**
El acceso directo por RRN: la posición ya no se calcula (`encabezado + RRN × tamaño`), hay que guardarla. Por eso los índices guardan el offset de cada registro.

**¿Cómo es un registro en el archivo?**
`tamTotal (4) · estado (1: 'A' activo, '*' borrado) · tamDatos (4) · datos · relleno · tamTotal (4)`. Mide como mínimo 25 bytes, para que al borrarlo quepan los datos de un hueco.

**¿Qué son los datos de un registro?**
Un mapa de nulos (un bit por campo) y después los valores de los campos que no están vacíos, en el orden de la metadata. Solo los textos llevan prefijo de longitud; los demás tipos tienen tamaño fijo.

**¿Qué es el mapa de nulos y para qué sirve?**
Un bit por campo, encendido si el campo está vacío. Así un vacío no se confunde con un 0 y no ocupa espacio.

**¿Por qué se repite `tamTotal` al final del registro?**
Es el boundary tag: desde cualquier registro se puede saber cuánto mide el anterior y llegar a él. Se usa para fusionar huecos vecinos.

**¿Qué es el relleno?**
Bytes que sobran dentro del espacio de un registro (por el mínimo de 25 o por reutilizar un hueco más grande). Es fragmentación interna; `tamDatos` dice cuánto es dato de verdad.

**¿Cómo se borra un registro?**
Se cambia su estado de 'A' a '*' y se actualizan los contadores del encabezado. Su espacio queda como hueco (la avail list lo enlaza en la Clase 8).

**¿Cómo se recorren todos los registros sin cargarlos en memoria?**
Desde `inicioDatos`, se lee la cabecera de cada registro, se procesa si está activo y se salta `tamTotal` bytes hasta llegar a `finDatos`. En memoria solo hay un registro a la vez.

**¿Por qué el encabezado se guarda después de cada inserción o borrado?**
Porque los registros se escriben al disco en el momento; si el encabezado no se actualizara (fin de datos, contadores), al reabrir no se sabría dónde terminan los datos.

---

## Clase 8 — La avail list

**¿Qué es la avail list?**
La lista de los huecos que dejan los registros borrados, guardada dentro del propio archivo, para reutilizarlos al insertar. El encabezado guarda la cabeza (−1 = vacía).

**¿Cómo es un hueco?**
`tamTotal (4) · '*' (1) · anterior (8) · siguiente (8) · basura · tamTotal (4)`: mínimo 25 bytes. Por eso un registro mide como mínimo 25.

**First-fit, best-fit y worst-fit?**
El primero de la lista donde cabe; el más pequeño donde cabe; el más grande. Ninguna gana siempre. En nuestra prueba de 4,000 operaciones, best-fit dejó 8 huecos y worst-fit 220.

**¿Qué es dividir un hueco?**
Si sobran al menos "tamaño mínimo de hueco" bytes, el hueco se achica y el registro va en su parte final. Así el hueco no se mueve ni cambian sus enlaces. Si sobra menos, se usa entero y el sobrante queda como relleno (fragmentación interna).

**¿Fragmentación interna y externa?**
Interna: espacio desperdiciado dentro de un registro (el relleno). Externa: huecos tan pequeños entre registros que nadie usa.

**¿Cómo se fusionan los huecos?**
Al borrar, el boundary tag (los 4 bytes antes del offset) dice cuánto mide el vecino izquierdo; `offset + tamTotal` es el derecho. Si alguno es hueco, se saca de la lista y se une. Nunca quedan dos huecos pegados.

**¿Para qué la lista doblemente enlazada?**
Para sacar a un vecino de en medio sin recorrer la lista: `anterior.siguiente = siguiente` y `siguiente.anterior = anterior`.

**¿Por qué al agregar un hueco se guarda primero la cabeza vieja?**
Si se cambiara primero la cabeza, el hueco se apuntaría a sí mismo: ciclo.

**¿Cómo se detecta un ciclo?**
Si al recorrer la lista se dan más pasos que huecos existentes (`cantidadHuecos`), la lista está dañada.

**¿Qué es la compactación?**
Reescribir el archivo sin huecos, registro por registro, hacia un archivo temporal que reemplaza al original solo si todo salió bien. Cambian todos los offsets, así que se reconstruyen los índices.

---

## Integración con el árbol B

**¿Cómo se conectan los registros con el árbol B?**
`GestorIndices` tiene un árbol por cada índice definido. En cada insertar se agrega (valor, offset); en cada borrar se quita; al modificar, si cambió el valor o el offset, se elimina la entrada vieja y se inserta la nueva.

**¿Qué guarda cada llave del árbol?**
El valor del campo y el offset del registro. En un índice no único la llave es (valor, offset), así cada entrada es única y buscar un valor es un rango.

**¿Los índices están en memoria o en disco?**
Completos en memoria mientras el archivo está abierto (lo permite el enunciado). Se guardan en su `.midx` al cerrar. Los registros nunca se cargan completos.

**¿Qué pasa si el programa se cae antes de guardar los índices?**
Antes del primer cambio en los datos se enciende un bit en las banderas del encabezado. Al cerrar bien, se guardan los `.midx` y se apaga. Si al abrir sigue encendido, los índices se reconstruyen recorriendo el archivo de datos.

**¿Cómo se cambia el orden de un índice?**
Se cambia el orden en el menú Campos → Definir índice y se guarda: el índice se reconstruye solo con el orden nuevo.

**¿Cómo funciona la búsqueda sin índice?**
Recorrido secuencial: se lee registro por registro desde el inicio de los datos, saltando con `tamTotal`. Lee los 10,000 registros para encontrar 11; con índice lee solo esos 11.

**¿Cómo se valida una llave foránea al insertar?**
El valor se busca en el índice primario del archivo referido (abierto de la misma carpeta). Si no está, se rechaza. Al borrar, se revisan los archivos que apuntan a este: si alguno usa el valor, se rechaza.

**¿Cómo funciona el cruce?**
Se recorre el primer archivo y cada valor del campo común se busca en el índice del segundo. 10,000 reservas × vuelos: 20,000 registros leídos, no 10 millones.

**¿Qué pasa cuando un registro modificado no cabe en su espacio?**
Se mueve: se inserta en un hueco o al final, su espacio viejo se libera a la avail list, y TODOS sus índices pasan al offset nuevo, aunque solo haya cambiado un campo sin índice.
