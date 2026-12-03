package pruebas;

import dao.FabricaDao;
import dao.jdbc.GestorConexiones;
import excepciones.AlmacenamientoException;
import excepciones.ProtectoraException;
import modelo.Adopcion;
import modelo.Adoptante;
import modelo.Animal;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Utilidades comunes a las pruebas. */
final class Entorno {

    static final Path CONFIGURACION_BD = Path.of("config", "bd.properties");

    private Entorno() {
    }

    /** Borra todos los datos usando solo los DAO (adopciones primero: referencian al resto). */
    static void limpiar(FabricaDao fabrica) throws ProtectoraException {
        for (Adopcion a : fabrica.adopciones().listarTodos()) {
            fabrica.adopciones().eliminar(a.getId());
        }
        for (Animal a : fabrica.animales().listarTodos()) {
            fabrica.animales().eliminar(a.getId());
        }
        for (Adoptante a : fabrica.adoptantes().listarTodos()) {
            fabrica.adoptantes().eliminar(a.getId());
        }
    }

    /** Crea un pool PROPIO (con el tamaño y timeout que pida la prueba) a la misma base de datos. */
    static GestorConexiones nuevoPool(int maxConexiones, long timeoutMs)
            throws AlmacenamientoException {
        Properties p = new Properties();
        try (Reader lector = Files.newBufferedReader(CONFIGURACION_BD)) {
            p.load(lector);
        } catch (IOException e) {
            throw new AlmacenamientoException("No se pudo leer " + CONFIGURACION_BD, e);
        }
        String password = System.getenv("PROTECTORA_BD_PASSWORD");
        if (password == null) {
            password = p.getProperty("bd.password", "");
        }
        return new GestorConexiones(p.getProperty("bd.url"), p.getProperty("bd.usuario"),
                password, maxConexiones, timeoutMs);
    }
}