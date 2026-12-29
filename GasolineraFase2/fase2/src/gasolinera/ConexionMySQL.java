package gasolinera;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Configura y abre la conexión JDBC con MySQL.
 *
 * No hay credenciales en el código ni en Git:
 *   1) Si existe fase2/config/config.properties se lee de ahí (file ignorado por .gitignore).
 *   2) Si no, se leen las variables de entorno DB_URL, DB_USER y DB_PASSWORD.
 *
 * API JDBC = DriverManager/Connection/PreparedStatement (interfaz estándar de Java).
 * Controlador = mysql-connector-j-26.7.0.jar (traduce JDBC al protocolo MySQL).
 * Protocolo = MySQL wire protocol sobre TCP (puerto 3306 por defecto).
 */
public final class ConexionMySQL {

    private static final String PREFIJO = "jdbc:mysql://";

    private ConexionMySQL() {
    }

    private static Properties cargarConfig() throws SQLException {
        Path[] rutas = {
                Path.of("fase2", "config", "config.properties"),
                Path.of("config", "config.properties")
        };
        for (Path ruta : rutas) {
            if (Files.exists(ruta)) {
                Properties p = new Properties();
                try (InputStream in = Files.newInputStream(ruta)) {
                    p.load(in);
                } catch (IOException e) {
                    throw new SQLException("No se pudo leer " + ruta, e);
                }
                return p;
            }
        }

        // Sin fichero local: variables de entorno (ideal para no guardar contraseñas)
        String url = System.getenv("DB_URL");
        String user = System.getenv("DB_USER");
        String password = System.getenv("DB_PASSWORD");
        if (url == null || user == null || password == null) {
            throw new SQLException("Falta configuración de MySQL. Copia "
                    + "fase2/config/config.properties.example a config.properties "
                    + "y rellena tus credenciales, o define DB_URL, DB_USER y DB_PASSWORD.");
        }
        Properties p = new Properties();
        p.setProperty("db.url", url);
        p.setProperty("db.user", user);
        p.setProperty("db.password", password);
        return p;
    }

    /** Abre la conexión a la base de datos configurada (por defecto gasolinera_test). */
    public static Connection abrir() throws SQLException {
        Properties p = cargarConfig();
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Falta fase2/lib/mysql-connector-j-26.7.0.jar en el classpath", e);
        }
        return DriverManager.getConnection(
                p.getProperty("db.url"), p.getProperty("db.user"), p.getProperty("db.password"));
    }

    /** Abre la conexión al servidor (sin elegir base de datos), para crear la BD de pruebas. */
    public static Connection abrirServidor() throws SQLException {
        Properties p = cargarConfig();
        String urlServidor = urlServidor(p.getProperty("db.url"));
        return DriverManager.getConnection(
                urlServidor, p.getProperty("db.user"), p.getProperty("db.password"));
    }

    /** Nombre de la base de datos que aparece en db.url (o gasolinera_test por defecto). */
    public static String nombreBaseDatos() throws SQLException {
        String url = cargarConfig().getProperty("db.url");
        int inicio = url.indexOf('/', PREFIJO.length());
        if (inicio < 0) {
            return "gasolinera_test";
        }
        int fin = url.indexOf('?', inicio);
        String nombre = fin < 0 ? url.substring(inicio + 1) : url.substring(inicio + 1, fin);
        return nombre.isEmpty() ? "gasolinera_test" : nombre;
    }

    private static String urlServidor(String url) {
        int inicio = url.indexOf('/', PREFIJO.length());
        if (inicio < 0) {
            return url;
        }
        return url.substring(0, inicio) + "/" + url.substring(inicio).replaceFirst("^/[^?]*", "");
    }
}
