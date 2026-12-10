package dao;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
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

    /**
     * Estado actual del pool, para las pruebas (5.5.6): conexiones en uso,
     * libres, totales e hilos esperando una conexión libre.
     */
    public static String estado() {
        HikariPoolMXBean pool = POOL.getHikariPoolMXBean();
        return "activas=" + pool.getActiveConnections()
                + ", libres=" + pool.getIdleConnections()
                + ", total=" + pool.getTotalConnections()
                + ", esperando=" + pool.getThreadsAwaitingConnection();
    }

    /** Conexiones en uso ahora mismo (prestadas y aún no devueltas al pool). */
    public static int conexionesActivas() {
        return POOL.getHikariPoolMXBean().getActiveConnections();
    }

    /** Máximo de conexiones que puede tener abiertas el pool. */
    public static int tamanoMaximo() {
        return POOL.getMaximumPoolSize();
    }

    /** Se llama una vez, al cerrar la aplicación. */
    public static void cerrar() {
        POOL.close();
    }

    /**
     * Crea las tablas si no existen (Tema 5, 5.8) y el procedimiento
     * almacenado contar_adopciones (5.17).
     * Los ID son columnas de identidad: PostgreSQL les asigna un valor
     * creciente en cada inserción (GENERATED ALWAYS AS IDENTITY).
     * El orden importa: adopciones depende de animales y adoptantes.
     */
    public static void crearTablas() throws SQLException {
        String tablaAnimales = """
                CREATE TABLE IF NOT EXISTS animales (
                    id            INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                    nombre        VARCHAR(50) NOT NULL,
                    especie       VARCHAR(20) NOT NULL,
                    edad          INT NOT NULL CHECK (edad >= 0),
                    estado_salud  VARCHAR(30),
                    tipo_registro VARCHAR(30),
                    disponible    BOOLEAN NOT NULL DEFAULT TRUE
                )""";

        String tablaAdoptantes = """
                CREATE TABLE IF NOT EXISTS adoptantes (
                    id       INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                    nombre   VARCHAR(100) NOT NULL,
                    email    VARCHAR(100) NOT NULL UNIQUE,
                    telefono VARCHAR(20)
                )""";

        String tablaAdopciones = """
                CREATE TABLE IF NOT EXISTS adopciones (
                    id            INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                    animal_id     INT NOT NULL,
                    adoptante_id  INT NOT NULL,
                    fecha         DATE NOT NULL,
                    observaciones VARCHAR(255),
                    CONSTRAINT fk_adopciones_animales
                        FOREIGN KEY (animal_id) REFERENCES animales (id),
                    CONSTRAINT fk_adopciones_adoptantes
                        FOREIGN KEY (adoptante_id) REFERENCES adoptantes (id)
                )""";

        // Procedimiento almacenado en PL/pgSQL (5.17.1). El cuerpo va entre $$.
        // Devuelve el número de adopciones de un adoptante en un parámetro INOUT.
        // Si el adoptante no existe lanza un error con el estado SQL P0002
        // (no_data_found), que Java traduce a EntidadNoEncontradaException.
        String procedimiento = """
                CREATE OR REPLACE PROCEDURE contar_adopciones(p_adoptante_id integer,
                                                              INOUT p_total integer)
                LANGUAGE plpgsql
                AS $$
                BEGIN
                    IF NOT EXISTS (SELECT 1 FROM adoptantes WHERE id = p_adoptante_id) THEN
                        RAISE EXCEPTION 'No existe el adoptante %', p_adoptante_id
                            USING ERRCODE = 'P0002';
                    END IF;

                    SELECT count(*) INTO p_total
                    FROM adopciones
                    WHERE adoptante_id = p_adoptante_id;
                END;
                $$""";

        try (Connection conexion = getConexion();
             Statement sentencia = conexion.createStatement()) {
            sentencia.executeUpdate(tablaAnimales);
            sentencia.executeUpdate(tablaAdoptantes);
            sentencia.executeUpdate(tablaAdopciones);
            sentencia.executeUpdate(procedimiento);
        }
    }
}