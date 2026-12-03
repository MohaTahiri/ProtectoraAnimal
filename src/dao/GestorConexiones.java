package dao;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Pool de conexiones con HikariCP (Tema 5, 5.5.6).
 * Los datos de conexión se leen de "config.properties" para no
 * escribirlos en el código (buena práctica del 5.5.4).
 */
public final class GestorConexiones {

    private static final HikariDataSource POOL;

    static {
        // 1. Leer los datos de conexión del fichero
        Properties propiedades = new Properties();
        try (BufferedReader lector = Files.newBufferedReader(Path.of("config.properties"))) {
            propiedades.load(lector);
        } catch (IOException e) {
            // Un bloque static no puede lanzar excepciones checked:
            // se envuelve en una unchecked sin perder la causa
            throw new IllegalStateException("No se pudo leer config.properties", e);
        }

        // 2. Configurar el pool, igual que en el PDF
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(propiedades.getProperty("db.url"));
        config.setUsername(propiedades.getProperty("db.usuario"));
        config.setPassword(propiedades.getProperty("db.password"));
        config.setMaximumPoolSize(10);       // como mucho 10 conexiones
        config.setMinimumIdle(2);            // al menos 2 abiertas y libres
        config.setConnectionTimeout(30_000); // ms esperando una conexión libre

        POOL = new HikariDataSource(config);
    }

    private GestorConexiones() {
    }

    public static Connection getConexion() throws SQLException {
        return POOL.getConnection();
    }

    /** Se llama una vez, al cerrar la aplicación. */
    public static void cerrar() {
        POOL.close();
    }
}
