/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms.pruebas;

import java.io.File;
import java.util.Arrays;
import minidbms.comun.ErrorBD;
import minidbms.comun.Politica;
import minidbms.metadata.Campo;
import minidbms.metadata.TipoDato;
import minidbms.nucleo.ArchivoBD;
import minidbms.registros.AlmacenRegistros;

public class PruebaAlmacen {

    public static void main(String[] args) throws Exception {
        File carpeta = new File("datos");
        carpeta.mkdirs();
        File ruta = new File(carpeta, "PruebaReg.mdat");
        ruta.delete();

        long segundo;
        try (ArchivoBD a = ArchivoBD.crear(carpeta, "PruebaReg", Politica.FIRST_FIT, 32)) {
            a.metadata().agregarCampo(new Campo(0, "VueloID", TipoDato.ENTERO, 0, true, true, null));
            a.metadata().agregarCampo(new Campo(0, "OrigenID", TipoDato.TEXTO, 3, true, false, null));
            a.metadata().agregarCampo(new Campo(0, "Observaciones", TipoDato.TEXTO, 300, false, false, null));
            a.guardar();

            AlmacenRegistros r = a.registros();
            long primero = r.insertar(new Object[]{501L, "TGU", null});
            segundo = r.insertar(new Object[]{502L, "SAP", "Vuelo con escala en Roatan"});
            r.insertar(new Object[]{503L, "RTB", null});
            System.out.println("Offsets: " + primero + ", " + segundo);
            System.out.println("Leer el segundo: " + Arrays.toString(r.leer(segundo)));

            r.borrar(segundo);
            try {
                r.leer(segundo);
            } catch (ErrorBD e) {
                System.out.println("Rechazado: " + e.getMessage());
            }
            try {
                r.leer(primero + 3);
            } catch (ErrorBD e) {
                System.out.println("Rechazado: " + e.getMessage());
            }
        }

        try (ArchivoBD a = ArchivoBD.abrir(ruta)) {
            System.out.println("Reabierto: activos=" + a.encabezado().registrosActivos
                    + " eliminados=" + a.encabezado().registrosEliminados
                    + " bytesLibres=" + a.encabezado().bytesLibres
                    + " finDatos=" + a.encabezado().finDatos);
            a.registros().recorrer((offset, valores)
                    -> System.out.println("  " + offset + " -> " + Arrays.toString(valores)));
        }
    }
}