/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms.pruebas;

import java.time.LocalDate;
import java.util.Arrays;
import minidbms.metadata.Campo;
import minidbms.metadata.Metadata;
import minidbms.metadata.TipoDato;
import minidbms.registros.RegistroCodec;

public class PruebaRegistro {

    public static void main(String[] args) throws Exception {
        Metadata m = new Metadata("Vuelos");
        m.agregarCampo(new Campo(0, "VueloID", TipoDato.ENTERO, 0, true, true, null));
        m.agregarCampo(new Campo(0, "OrigenID", TipoDato.TEXTO, 3, true, false, null));
        m.agregarCampo(new Campo(0, "FechaSalida", TipoDato.FECHA, 0, false, false, null));
        m.agregarCampo(new Campo(0, "TarifaBase", TipoDato.DECIMAL, 0, false, false, null));

        Object[] valores = {501L, "TGU", null, 2500.5};
        byte[] bytes = RegistroCodec.aBytes(m.campos(), valores);
        for (byte b : bytes) {
            System.out.printf("%02X ", b);
        }
        System.out.println("\nDatos: " + bytes.length + " bytes");

        Object[] leidos = RegistroCodec.desdeBytes(m.campos(), bytes);
        System.out.println("Leido: " + Arrays.toString(leidos));
        System.out.println("Iguales: " + Arrays.equals(valores, leidos));

        Object[] conFecha = {502L, "SAP", LocalDate.of(2026, 12, 15), null};
        System.out.println("Otro:  " + Arrays.toString(
                RegistroCodec.desdeBytes(m.campos(), RegistroCodec.aBytes(m.campos(), conFecha))));
    }
}