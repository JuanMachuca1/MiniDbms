package ArbolB;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

public interface ConversorValor<T> {

    void escribir(DataOutput salida, T valor) throws IOException;

    T leer(DataInput entrada) throws IOException;
}

// Funcionamiento:
// Define cómo convertir una llave de tipo T a bytes y cómo recuperarla.
// Cada tipo de dato (entero, decimal, texto, fecha, etc.) podrá tener
// su propio conversor. Así evitamos depender de la serialización de objetos.