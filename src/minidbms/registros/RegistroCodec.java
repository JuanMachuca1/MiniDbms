/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms.registros;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.List;
import minidbms.comun.ErrorBD;
import minidbms.metadata.Campo;
import minidbms.metadata.CodecValor;
import minidbms.metadata.TipoDato;

public final class RegistroCodec {

    private RegistroCodec() {
    }

    public static byte[] aBytes(List<Campo> campos, Object[] valores) throws IOException {
        ByteArrayOutputStream memoria = new ByteArrayOutputStream();
        DataOutputStream s = new DataOutputStream(memoria);
        byte[] mapa = new byte[(campos.size() + 7) / 8];
        for (int i = 0; i < campos.size(); i++) {
            if (valores[i] == null) {
                mapa[i / 8] |= (byte) (1 << (i % 8));
            }
        }
        s.write(mapa);
        for (int i = 0; i < campos.size(); i++) {
            if (valores[i] == null) {
                continue;
            }
            TipoDato tipo = campos.get(i).tipo();
            byte[] valor = CodecValor.aBytes(tipo, valores[i]);
            if (tipo == TipoDato.TEXTO) {
                s.writeShort(valor.length);
            }
            s.write(valor);
        }
        return memoria.toByteArray();
    }
        public static Object[] desdeBytes(List<Campo> campos, byte[] datos) throws ErrorBD {
        try {
            ByteBuffer b = ByteBuffer.wrap(datos);
            byte[] mapa = new byte[(campos.size() + 7) / 8];
            b.get(mapa);
            Object[] valores = new Object[campos.size()];
            for (int i = 0; i < campos.size(); i++) {
                boolean esNulo = (mapa[i / 8] & (1 << (i % 8))) != 0;
                if (esNulo) {
                    continue;
                }
                TipoDato tipo = campos.get(i).tipo();
                int tamano = tipo == TipoDato.TEXTO
                        ? Short.toUnsignedInt(b.getShort())
                        : tamanoFijo(tipo);
                byte[] valor = new byte[tamano];
                b.get(valor);
                valores[i] = CodecValor.desdeBytes(tipo, valor);
            }
            return valores;
        } catch (BufferUnderflowException e) {
            throw new ErrorBD("Registro dañado: faltan bytes");
        }
    }

    private static int tamanoFijo(TipoDato tipo) {
        return switch (tipo) {
            case ENTERO, DECIMAL -> 8;
            case FECHA -> 4;
            case BOOLEANO -> 1;
            case TEXTO -> 0;
        };
    }
}