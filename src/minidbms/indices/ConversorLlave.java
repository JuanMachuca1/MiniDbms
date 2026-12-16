package minidbms.indices;

import ArbolB.ConversorValor;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import minidbms.comun.ErrorBD;
import minidbms.metadata.CodecValor;
import minidbms.metadata.TipoDato;

// Le dice a PersistenciaArbolB (de Elian) cómo guardar una Llave en el archivo .midx:
// 2 bytes con el largo y luego los bytes del valor, con el mismo CodecValor de los registros.
public class ConversorLlave implements ConversorValor<Llave> {

    private final TipoDato tipo;

    public ConversorLlave(TipoDato tipo) {
        this.tipo = tipo;
    }

    @Override
    public void escribir(DataOutput salida, Llave llave) throws IOException {
        byte[] bytes = CodecValor.aBytes(tipo, llave.valor());
        salida.writeShort(bytes.length);
        salida.write(bytes);
    }

    @Override
    public Llave leer(DataInput entrada) throws IOException {
        byte[] bytes = new byte[entrada.readUnsignedShort()];
        entrada.readFully(bytes);
        try {
            return new Llave(CodecValor.desdeBytes(tipo, bytes));
        } catch (ErrorBD e) {
            throw new IOException("Índice dañado: " + e.getMessage());
        }
    }
}
