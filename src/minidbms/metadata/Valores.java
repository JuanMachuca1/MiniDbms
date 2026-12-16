/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package minidbms.metadata;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import minidbms.comun.ErrorBD;

public final class Valores {

    private Valores() {
    }

    public static Object convertir(TipoDato tipo, String texto) throws ErrorBD {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String t = texto.strip();
        try {
            return switch (tipo) {
                case ENTERO -> Long.valueOf(t);
                case DECIMAL -> convertirDecimal(t);
                case TEXTO -> t;
                case FECHA -> convertirFecha(t);
                case BOOLEANO -> convertirBooleano(t);
            };
        } catch (NumberFormatException | DateTimeException e) {
            throw new ErrorBD("\"" + t + "\" no es un valor válido de tipo " + tipo
                    + (tipo == TipoDato.FECHA ? " (use AAAA-MM-DD)" : ""));
        }
    } 
  private static Double convertirDecimal(String t) throws ErrorBD {
        if (t.indexOf(',') >= 0 && t.indexOf('.') < 0) {
            t = t.replace(',', '.');        // acepta 2500,50 además de 2500.50
        }
        double d = new BigDecimal(t).doubleValue();
        if (!Double.isFinite(d)) {
            throw new ErrorBD("El número es demasiado grande: " + t);
        }
        return d;
    }

    // Acepta AAAA-MM-DD (el formato principal), AAAA/MM/DD y DD/MM/AAAA.
    // Si trae hora ("2026-12-15 14:30" o "2026-12-15T14:30"), se queda con la fecha.
    private static LocalDate convertirFecha(String t) throws ErrorBD {
        String soloFecha = t.split("[ T]")[0];
        String patron = soloFecha.contains("/")
                ? (soloFecha.indexOf('/') == 4 ? "uuuu/M/d" : "d/M/uuuu")
                : "uuuu-M-d";
        LocalDate fecha = LocalDate.parse(soloFecha, java.time.format.DateTimeFormatter.ofPattern(patron)
                .withResolverStyle(java.time.format.ResolverStyle.STRICT));
        if (fecha.getYear() < 1 || fecha.getYear() > 9999) {
            throw new ErrorBD("El año debe estar entre 0001 y 9999");
        }
        return fecha;
    }

    private static Boolean convertirBooleano(String t) throws ErrorBD {
        return switch (t.toLowerCase()) {
            case "true", "si", "sí", "verdadero", "1" -> true;
            case "false", "no", "falso", "0" -> false;
            default -> throw new ErrorBD("\"" + t + "\" no es Sí ni No");
        };
    }

    public static String aTexto(Object valor) {
        if (valor == null) {
            return "";
        }
        if (valor instanceof Boolean b) {
            return b ? "Sí" : "No";
        }
        if (valor instanceof Double d) {
            return BigDecimal.valueOf(d).toPlainString();
        }
        return valor.toString();
    }
}