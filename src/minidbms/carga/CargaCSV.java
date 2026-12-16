package minidbms.carga;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import minidbms.comun.ErrorBD;
import minidbms.metadata.Campo;
import minidbms.metadata.Valores;
import minidbms.nucleo.GestorRegistros;

// Carga registros desde un archivo CSV, LÍNEA POR LÍNEA: nunca tiene el CSV completo en memoria.
// - La primera línea son los nombres de las columnas; se unen con los campos por nombre (sin
//   importar mayúsculas). Las columnas que no son campos se ignoran; los campos sin columna quedan vacíos.
// - El separador puede ser coma o punto y coma (se detecta en la primera línea).
// - Respeta comillas: "Col. Kennedy, Bloque 5" es un solo valor, y "" dentro de comillas es una comilla.
// - Cada fila pasa por las MISMAS validaciones que "Introducir". Una fila mala se cuenta y se reporta
//   con su número, y la carga sigue con la siguiente.
public final class CargaCSV {

    public record Resultado(int cargados, int rechazados, List<String> errores, double segundos) {
    }

    private CargaCSV() {
    }

    public static Resultado cargar(File csv, GestorRegistros destino) throws IOException, ErrorBD {
        long inicio = System.nanoTime();
        List<Campo> campos = destino.metadata().campos();
        int cargados = 0;
        int rechazados = 0;
        List<String> errores = new ArrayList<>();
        try (BufferedReader lector = Files.newBufferedReader(csv.toPath(), StandardCharsets.UTF_8)) {
            String encabezado = lector.readLine();
            if (encabezado == null) {
                throw new ErrorBD("El CSV está vacío");
            }
            encabezado = encabezado.replace("﻿", "");      // quita la marca BOM de Excel
            char separador = encabezado.indexOf(';') >= 0 && encabezado.indexOf(',') < 0 ? ';' : ',';
            List<String> columnas = dividir(encabezado, separador);
            int[] campoDeColumna = new int[columnas.size()];
            int unidas = 0;
            for (int c = 0; c < columnas.size(); c++) {
                campoDeColumna[c] = -1;
                for (int i = 0; i < campos.size(); i++) {
                    if (campos.get(i).nombre().equalsIgnoreCase(columnas.get(c).strip())) {
                        campoDeColumna[c] = i;
                        unidas++;
                    }
                }
            }
            if (unidas == 0) {
                throw new ErrorBD("Ninguna columna del CSV coincide con los campos del archivo."
                        + " La primera línea debe tener los nombres de los campos.");
            }
            String linea;
            int numero = 1;
            while ((linea = lector.readLine()) != null) {
                numero++;
                if (linea.isBlank()) {
                    continue;
                }
                try {
                    List<String> textos = dividir(linea, separador);
                    Object[] valores = new Object[campos.size()];
                    for (int c = 0; c < columnas.size() && c < textos.size(); c++) {
                        int i = campoDeColumna[c];
                        if (i >= 0) {
                            Campo campo = campos.get(i);
                            try {
                                valores[i] = Valores.convertir(campo.tipo(), textos.get(c));
                            } catch (ErrorBD e) {
                                throw new ErrorBD(campo.nombre() + ": " + e.getMessage());
                            }
                        }
                    }
                    destino.insertar(valores);
                    cargados++;
                } catch (ErrorBD e) {
                    rechazados++;
                    if (errores.size() < 50) {
                        errores.add("Línea " + numero + ": " + e.getMessage());
                    }
                } catch (Exception e) {
                    throw new IOException("Error en la línea " + numero + ": " + e.getMessage(), e);
                }
            }
        }
        return new Resultado(cargados, rechazados, errores, (System.nanoTime() - inicio) / 1e9);
    }

    // Divide una línea CSV en sus valores, respetando las comillas.
    static List<String> dividir(String linea, char separador) {
        List<String> valores = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean enComillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char ch = linea.charAt(i);
            if (enComillas) {
                if (ch == '"' && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    actual.append('"');
                    i++;
                } else if (ch == '"') {
                    enComillas = false;
                } else {
                    actual.append(ch);
                }
            } else if (ch == '"') {
                enComillas = true;
            } else if (ch == separador) {
                valores.add(actual.toString());
                actual.setLength(0);
            } else {
                actual.append(ch);
            }
        }
        valores.add(actual.toString());
        return valores;
    }
}
