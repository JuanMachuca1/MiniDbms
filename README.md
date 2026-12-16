# Mini DBMS con Árbol B y Archivos de Longitud Variable

Proyecto final de Estructuras de Datos II. Java 21, NetBeans (proyecto Ant), sin librerías externas.
Repositorio: https://github.com/JuanMachuca1/MiniDbms

## Requisitos
- JDK 21
- Apache NetBeans (probado con la versión 25)

## Compilar y ejecutar
1. Clonar el repositorio: `git clone https://github.com/JuanMachuca1/MiniDbms.git`
2. En NetBeans: **File → Open Project** → elegir la carpeta `MiniDbms`.
3. **Clean and Build** (Shift+F11) y **Run** (F6). La clase principal es `minidbms.Main`.

Sin NetBeans, desde la carpeta del proyecto (con Ant instalado): `ant clean jar` y luego `java -jar dist/MiniDbms.jar`.

## Generar los datos de prueba
El generador es una herramienta aparte (no forma parte del Mini DBMS). Desde la carpeta del proyecto:

```
java generador/GeneradorDatos.java datos/csv-prueba 10000
```

Crea `aeropuertos.csv`, `vuelos.csv`, `pasajeros.csv` y `reservas.csv` en `datos/csv-prueba`. El último número es la cantidad de reservas (por ejemplo 100000).

## Uso rápido
1. **Archivo → Nuevo**: nombre, política de la avail list y tamaño mínimo de hueco.
2. **Campos**: agregar los campos, marcar la llave primaria, definir índices y llaves foráneas. **Archivo → Guardar**.
3. **Registros → Ver, buscar y editar registros**: introducir, modificar, borrar, **Cargar CSV**, buscar (exacta o por rango, con o sin índice), comparar con y sin índice, exportar (JSON o XML + XSD).
4. **Registros → Cruzar archivos**, **Vistas** (avail list, mapa del archivo y árbol B), **Compactar**, **Reconstruir índices**, **Verificar integridad**.

Para el caso de prueba se definen, en este orden, Aeropuertos, Vuelos, Pasajeros y Reservas (las llaves foráneas exigen que el archivo referido ya esté guardado con su llave primaria), y luego se carga cada CSV.

## Documentación
- `docs/DOCUMENTACION.md`: formato del archivo, del registro, del hueco y del nodo del árbol byte por byte, algoritmos y resultados.
- `docs/CUADERNO-DEFENSA.md`: preguntas y respuestas para la defensa.
