package gasolinera;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Utilidad Java que ejecuta el DDL y deja la base de datos de pruebas en su estado inicial.
 *
 * Uso: java -cp "fase2/lib/*;fase2/out" gasolinera.PrepararBD
 * Scripts que lanza, en orden: 01_esquema.sql, 02_triggers.sql,
 * 03_procedimiento.sql y 04_datos.sql.
 */
public final class PrepararBD {

    private static final String[] SCRIPTS = {
            "fase2/sql/01_esquema.sql",
            "fase2/sql/02_triggers.sql",
            "fase2/sql/03_procedimiento.sql",
            "fase2/sql/04_datos.sql"
    };

    public static void main(String[] args) throws Exception {
        preparar();
        System.out.println("Base de datos de pruebas lista: " + ConexionMySQL.nombreBaseDatos());
    }

    /** Vuelve a crear la BD y cargar los datos de prueba. Lo llaman también los tests JUnit. */
    public static void preparar() throws SQLException {
        String nombreBD = ConexionMySQL.nombreBaseDatos();
        if (!nombreBD.matches("[A-Za-z0-9_]+")) {
            throw new SQLException("Nombre de base de datos no válido: " + nombreBD);
        }
        try (Connection servidor = ConexionMySQL.abrirServidor();
             Statement st = servidor.createStatement()) {
            st.execute("CREATE DATABASE IF NOT EXISTS " + nombreBD
                    + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
        try (Connection bd = ConexionMySQL.abrir()) {
            for (String ruta : SCRIPTS) {
                ejecutarScript(bd, Path.of(ruta));
            }
        }
    }

    private static void ejecutarScript(Connection bd, Path ruta) throws SQLException {
        String contenido;
        try {
            contenido = Files.readString(ruta, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new SQLException("No se pudo leer " + ruta, e);
        }
        List<String> sentencias = separarSentencias(contenido);
        try (Statement st = bd.createStatement()) {
            for (String sql : sentencias) {
                try {
                    st.execute(sql);
                } catch (SQLException e) {
                    throw new SQLException("Error en " + ruta + ": " + e.getMessage()
                            + "\nSentencia: " + sql, e);
                }
            }
        }
        System.out.println("OK -> " + ruta + " (" + sentencias.size() + " sentencias)");
    }

    /**
     * Separa sentencias MySQL. Los bloques CREATE TRIGGER / CREATE PROCEDURE
     * terminan en $$ (porque dentro tienen varios ';'); el resto termina en ';'.
     */
    static List<String> separarSentencias(String sql) {
        // 1) Quitar las líneas DELIMITER: son para MySQL Workbench, Java no las usa.
        StringBuilder limpio = new StringBuilder();
        for (String linea : sql.split("\\r?\\n")) {
            if (linea.trim().toUpperCase(Locale.ROOT).startsWith("DELIMITER")) {
                continue;
            }
            limpio.append(linea).append('\n');
        }
        String texto = limpio.toString();

        // 2) Separar por ';', pero dentro de CREATE TRIGGER / CREATE PROCEDURE
        //    los ';' internos no cortan: ahí el final es '$$'.
        List<String> resultado = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean enComilla = false;
        boolean enComentarioLinea = false;
        boolean enComentarioBloque = false;
        boolean enBloque = false;

        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            char sig = i + 1 < texto.length() ? texto.charAt(i + 1) : ' ';

            if (enComentarioLinea) {
                if (c == '\n') {
                    enComentarioLinea = false;
                    actual.append('\n');
                }
                continue;
            }
            if (enComentarioBloque) {
                if (c == '*' && sig == '/') {
                    enComentarioBloque = false;
                    i++;
                }
                continue;
            }
            if (c == '-' && sig == '-' && !enComilla) {
                enComentarioLinea = true;
                i++;
                continue;
            }
            if (c == '/' && sig == '*' && !enComilla) {
                enComentarioBloque = true;
                i++;
                continue;
            }
            if (c == '\'' && !enComilla) {
                enComilla = true;
                actual.append(c);
                continue;
            }
            if (c == '\'' && enComilla) {
                if (sig == '\'') { // '' escapada dentro de una cadena SQL
                    actual.append("''");
                    i++;
                    continue;
                }
                enComilla = false;
                actual.append(c);
                continue;
            }
            if (!enComilla && c == '$' && sig == '$') {
                actual.append("$$");
                i++;
                resultado.add(limpiar(actual.toString()));
                actual.setLength(0);
                enBloque = false;
                continue;
            }
            if (!enComilla && c == ';') {
                actual.append(c);
                if (!enBloque && (actual.toString().trim().toUpperCase(Locale.ROOT).startsWith("CREATE TRIGGER")
                        || actual.toString().trim().toUpperCase(Locale.ROOT).startsWith("CREATE PROCEDURE"))) {
                    enBloque = true;
                } else if (!enBloque) {
                    resultado.add(limpiar(actual.toString()));
                    actual.setLength(0);
                }
                continue;
            }
            actual.append(c);
        }
        String ultima = limpiar(actual.toString());
        if (!ultima.isEmpty()) {
            resultado.add(ultima);
        }
        return resultado;
    }

    /** Quita los delimitadores $$ (de Workbench) y el ';' final: JDBC no los necesita. */
    private static String limpiar(String sentencia) {
        String s = sentencia.trim();
        if (s.endsWith("$$")) {
            s = s.substring(0, s.length() - 2).trim();
        }
        while (s.endsWith(";")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        return s;
    }
}
