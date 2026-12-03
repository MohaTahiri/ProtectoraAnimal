package dao.jdbc;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import dao.Validaciones;
import excepciones.AlmacenamientoException;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Pool de conexiones de la aplicación (HikariCP). Las conexiones NUNCA se abren con
 * DriverManager en cada operación: se piden al pool y, al hacer close(), vuelven a él.
 *
 * Se crea UNA vez al arrancar y se cierra UNA vez al terminar (close()). Los DAO
 * reciben el DataSource (interfaz estándar javax.sql), no esta clase, así que no
 * saben qué pool hay por debajo.
 */
public final class GestorConexiones implements AutoCloseable {

    private final HikariDataSource pool;

    /**
     * @param url        cadena JDBC, p. ej. jdbc:postgresql://localhost:5432/protectora
     * @param maxConexiones número máximo de conexiones del pool (al menos 1)
     * @param timeoutMs  milisegundos que espera quien pide una conexión si no hay libres
     */
    public GestorConexiones(String url, String usuario, String password,
                            int maxConexiones, long timeoutMs) throws AlmacenamientoException {
        Validaciones.requerirTexto(url, "La url");
        Validaciones.requerirTexto(usuario, "El usuario");
        Validaciones.requerirNoNulo(password, "La contraseña");
        if (maxConexiones < 1) {
            throw new IllegalArgumentException("El pool necesita al menos 1 conexión");
        }
        if (timeoutMs < 250) {
            throw new IllegalArgumentException("El timeout mínimo de HikariCP es 250 ms");
        }

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(usuario);
        config.setPassword(password);
        config.setPoolName("pool-protectora");
        config.setMaximumPoolSize(maxConexiones);
        config.setMinimumIdle(Math.min(2, maxConexiones)); // abiertas y libres
        config.setConnectionTimeout(timeoutMs);

        try {
            this.pool = new HikariDataSource(config); // abre las primeras conexiones
        } catch (RuntimeException e) {
            // HikariCP avisa con excepciones UNCHECKED (PoolInitializationException, o
            // IllegalArgumentException si la configuración no vale) cuando la base de
            // datos no está disponible al arrancar. Se convierten en la checked propia.
            throw new AlmacenamientoException("No se pudo crear el pool de conexiones: " + e.getMessage(), e);
        }
    }

    /**
     * Lee la configuración de un fichero .properties (claves bd.url, bd.usuario,
     * bd.password, bd.maxConexiones, bd.timeoutMs). La contraseña también puede
     * venir de la variable de entorno PROTECTORA_BD_PASSWORD, que tiene prioridad,
     * para no tener que dejarla escrita en un fichero.
     */
    public static GestorConexiones desdeFichero(Path fichero) throws AlmacenamientoException {
        Validaciones.requerirNoNulo(fichero, "El fichero de configuración");
        Properties props = new Properties();
        try (Reader lector = Files.newBufferedReader(fichero)) {
            props.load(lector);
        } catch (IOException e) {
            throw new AlmacenamientoException("No se pudo leer la configuración " + fichero, e);
        }
        String password = System.getenv("PROTECTORA_BD_PASSWORD");
        if (password == null) {
            password = props.getProperty("bd.password", "");
        }
        try {
            return new GestorConexiones(
                    props.getProperty("bd.url"),
                    props.getProperty("bd.usuario"),
                    password,
                    Integer.parseInt(props.getProperty("bd.maxConexiones", "10")),
                    Long.parseLong(props.getProperty("bd.timeoutMs", "5000")));
        } catch (IllegalArgumentException e) { // incluye NumberFormatException
            throw new AlmacenamientoException("Configuración de base de datos incorrecta en " + fichero
                    + ": " + e.getMessage(), e);
        }
    }

    public DataSource dataSource() {
        return pool;
    }

    /** Pide una conexión al pool. Quien la pide DEBE cerrarla (try-with-resources). */
    public Connection getConexion() throws SQLException {
        return pool.getConnection();
    }

    /** Estado actual del pool; sirve para comprobar en las pruebas que no hay fugas. */
    public EstadisticasPool estadisticas() {
        HikariPoolMXBean mx = pool.getHikariPoolMXBean();
        return new EstadisticasPool(mx.getActiveConnections(), mx.getIdleConnections(),
                mx.getTotalConnections(), mx.getThreadsAwaitingConnection());
    }

    @Override
    public void close() {
        pool.close();
    }

    /** Foto del estado del pool. */
    public static final class EstadisticasPool {
        private final int activas;
        private final int libres;
        private final int total;
        private final int hilosEsperando;

        EstadisticasPool(int activas, int libres, int total, int hilosEsperando) {
            this.activas = activas;
            this.libres = libres;
            this.total = total;
            this.hilosEsperando = hilosEsperando;
        }

        /** Conexiones prestadas ahora mismo (no devueltas todavía). */
        public int activas() { return activas; }

        /** Conexiones abiertas y disponibles en el pool. */
        public int libres() { return libres; }

        /** Conexiones abiertas en total (activas + libres). */
        public int total() { return total; }

        /** Hilos bloqueados esperando una conexión. */
        public int hilosEsperando() { return hilosEsperando; }

        @Override
        public String toString() {
            return "Pool[activas=" + activas + ", libres=" + libres + ", total=" + total
                    + ", esperando=" + hilosEsperando + "]";
        }
    }
}