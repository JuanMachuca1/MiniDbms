// Generador de datos de prueba para el caso de la aerolínea.
// NO es parte del Mini DBMS: es una herramienta aparte que solo escribe archivos CSV.
// El Mini DBMS no conoce esta estructura; los archivos y campos se definen desde su interfaz,
// y luego se cargan estos CSV con Registros → Ver, buscar y editar → Cargar CSV.
//
// Uso (desde la carpeta del proyecto, con JDK 21):
//   java generador/GeneradorDatos.java datos/csv-prueba 10000
// El segundo número es la cantidad de reservas (por defecto 10000; se puede usar 100000).

import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Random;

public class GeneradorDatos {

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "datos/csv-prueba");
        int reservas = args.length > 1 ? Integer.parseInt(args[1]) : 10000;
        int pasajeros = Math.max(5000, reservas / 2);
        dir.mkdirs();
        Random r = new Random(7);

        String[] paises = {"Honduras", "Guatemala", "El Salvador", "Nicaragua", "Costa Rica", "Panamá", "México", "Estados Unidos"};
        String[] iatas = new String[50];
        try (PrintWriter w = new PrintWriter(new File(dir, "aeropuertos.csv"), StandardCharsets.UTF_8)) {
            w.println("AeropuertoID,Nombre,Ciudad,Pais,ZonaHoraria");
            for (int i = 0; i < 50; i++) {
                iatas[i] = "" + (char) ('A' + i / 26 % 26) + (char) ('A' + i % 26) + (char) ('A' + (i * 7) % 26);
                w.println(iatas[i] + ",\"Aeropuerto " + i + ", Internacional\",Ciudad " + i + ","
                        + paises[i % paises.length] + ",America/Tegucigalpa");
            }
        }

        String[] estados = {"Programado", "Abordando", "En vuelo", "Aterrizado", "Cancelado"};
        try (PrintWriter w = new PrintWriter(new File(dir, "vuelos.csv"), StandardCharsets.UTF_8)) {
            w.println("VueloID,NumeroVuelo,OrigenID,DestinoID,FechaSalida,DuracionMin,Capacidad,EstadoVuelo,TarifaBase");
            for (int i = 1; i <= 1000; i++) {
                LocalDate f = LocalDate.of(2026, 1, 1).plusDays(r.nextInt(365));
                w.println(i + ",HN" + (100 + i) + "," + iatas[r.nextInt(50)] + "," + iatas[r.nextInt(50)] + "," + f + ","
                        + (40 + r.nextInt(300)) + "," + (100 + r.nextInt(200)) + "," + estados[r.nextInt(5)] + ","
                        + (100 + r.nextInt(900)) + "." + r.nextInt(100));
            }
        }

        try (PrintWriter w = new PrintWriter(new File(dir, "pasajeros.csv"), StandardCharsets.UTF_8)) {
            w.println("PasajeroID,NombreCompleto,Documento,Nacionalidad,FechaNacimiento,Correo,ViajeroFrecuente");
            for (int i = 1; i <= pasajeros; i++) {
                w.println(i + ",Pasajero Número " + i + ",DOC" + (100000 + i) + "," + paises[r.nextInt(paises.length)] + ","
                        + LocalDate.of(1950, 1, 1).plusDays(r.nextInt(20000)) + ","
                        + (r.nextInt(5) == 0 ? "" : "p" + i + "@correo.com") + "," + (r.nextBoolean() ? "Sí" : "No"));
            }
        }

        String[] clases = {"Económica", "Ejecutiva"};
        String[] er = {"Confirmada", "Abordada", "Cancelada"};
        try (PrintWriter w = new PrintWriter(new File(dir, "reservas.csv"), StandardCharsets.UTF_8)) {
            w.println("ReservaID,PasajeroID,VueloID,Asiento,Clase,EstadoReserva,FechaReserva,Precio,Observaciones");
            for (int i = 1; i <= reservas; i++) {
                // Observaciones de largo muy variable, para poner a prueba la avail list.
                String obs = r.nextInt(3) == 0 ? "" : "\"Nota " + "x".repeat(r.nextInt(250)) + ", con coma\"";
                w.println(i + "," + (1 + r.nextInt(pasajeros)) + "," + (1 + r.nextInt(1000)) + ","
                        + (1 + r.nextInt(30)) + "ABCDEF".charAt(r.nextInt(6)) + "," + clases[r.nextInt(2)] + ","
                        + er[r.nextInt(3)] + "," + LocalDate.of(2025, 6, 1).plusDays(r.nextInt(300)) + ","
                        + (50 + r.nextInt(900)) + "," + obs);
            }
            // Una reserva con un vuelo que no existe: la carga debe rechazarla (integridad referencial).
            w.println((reservas + 1) + ",1,99999,1A,Económica,Confirmada,2026-01-01,100,vuelo inexistente");
        }
        System.out.println("CSV generados en " + dir.getAbsolutePath() + " (" + reservas + " reservas)");
    }
}
