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
