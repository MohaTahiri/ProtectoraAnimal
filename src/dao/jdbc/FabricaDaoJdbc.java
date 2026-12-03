package dao.jdbc;

import dao.AdopcionDao;
import dao.AdoptanteDao;
import dao.AnimalDao;
import dao.FabricaDao;
import dao.Validaciones;
import excepciones.AlmacenamientoException;

import java.nio.file.Path;

/**
 * Crea los tres DAO que guardan sus datos en una base de datos con JDBC.
 * Es la dueña del pool de conexiones: al cerrarla (close) se cierra el pool.
 */
public class FabricaDaoJdbc implements FabricaDao {

    private final GestorConexiones gestor;
    private final AnimalDao animales;
    private final AdoptanteDao adoptantes;
    private final AdopcionDao adopciones;

    /** Usa un pool que ya existe (la fábrica lo cerrará al terminar). */
    public FabricaDaoJdbc(GestorConexiones gestor) {
        Validaciones.requerirNoNulo(gestor, "El gestor de conexiones");
        this.gestor = gestor;
        this.animales = new AnimalDaoJdbc(gestor.dataSource());
        this.adoptantes = new AdoptanteDaoJdbc(gestor.dataSource());
        this.adopciones = new AdopcionDaoJdbc(gestor.dataSource());
    }

    /** Crea el pool leyendo la configuración de un fichero .properties. */
    public static FabricaDaoJdbc desdeFichero(Path configuracion) throws AlmacenamientoException {
        return new FabricaDaoJdbc(GestorConexiones.desdeFichero(configuracion));
    }

    public GestorConexiones gestor() {
        return gestor;
    }

    @Override
    public AnimalDao animales() {
        return animales;
    }

    @Override
    public AdoptanteDao adoptantes() {
        return adoptantes;
    }

    @Override
    public AdopcionDao adopciones() {
        return adopciones;
    }

    @Override
    public void close() {
        gestor.close();
    }
}