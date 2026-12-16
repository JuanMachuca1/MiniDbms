/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms.pruebas;

import java.io.File;
import minidbms.comun.Politica;
import minidbms.metadata.Campo;
import minidbms.metadata.TipoDato;
import minidbms.nucleo.ArchivoBD;
import minidbms.registros.AlmacenRegistros;

public class PruebaAvail {

    // Un registro de esta prueba mide 24 + largo de la nota:
    // cabecera 9 + mapa 1 + id 8 + prefijo 2 + nota + cola 4
    private static Object[] reg(long id, int largoNota) {
        return new Object[]{id, "x".repeat(largoNota)};
    }

    private static void mostrar(String paso, ArchivoBD a) throws Exception {
        StringBuilder s = new StringBuilder();
        for (long[] h : a.registros().avail().listar()) {
            s.append(h[0]).append("(").append(h[1]).append(") → ");
        }
        System.out.printf("%-34s lista: %s-1   libres=%d%n", paso, s, a.encabezado().bytesLibres);
    }

    public static void main(String[] args) throws Exception {
        File carpeta = new File("datos");
        carpeta.mkdirs();
        for (Politica politica : Politica.values()) {
            System.out.println("========== " + politica);
            new File(carpeta, "PruebaAvail.mdat").delete();
            try (ArchivoBD a = ArchivoBD.crear(carpeta, "PruebaAvail", politica, 32)) {
                a.metadata().agregarCampo(new Campo(0, "Id", TipoDato.ENTERO, 0, true, true, null));
                a.metadata().agregarCampo(new Campo(0, "Nota", TipoDato.TEXTO, 300, false, false, null));
                a.guardar();
                AlmacenRegistros r = a.registros();

                long r1 = r.insertar(reg(1, 26));   // 50 bytes
                long r2 = r.insertar(reg(2, 76));   // 100 bytes
                long r3 = r.insertar(reg(3, 26));   // 50
                long r4 = r.insertar(reg(4, 36));   // 60
                long r5 = r.insertar(reg(5, 26));   // 50
                long r6 = r.insertar(reg(6, 16));   // 40
                long r7 = r.insertar(reg(7, 26));   // 50
                System.out.println("registros en: " + r1 + " " + r2 + " " + r3 + " " + r4
                        + " " + r5 + " " + r6 + " " + r7);

                r.borrar(r7);
                mostrar("borrar R7 (50)", a);
                r.borrar(r2);
                mostrar("borrar R2 (100)", a);
                r.borrar(r4);
                mostrar("borrar R4 (60)", a);

                long nuevo = r.insertar(reg(8, 21));   // necesita 45
                mostrar("insertar R8 de 45 -> en " + nuevo, a);

                r.borrar(r3);
                mostrar("borrar R3 (50): fusión", a);
            }
        }
    }
}