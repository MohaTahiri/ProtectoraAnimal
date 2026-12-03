package dao;

/**
 * Punto único donde se decide QUÉ implementación de los DAO se usa (JSON, JDBC...).
 * El resto de la aplicación solo conoce esta interfaz y las de los DAO, así que
 * cambiar de almacenamiento es cambiar una línea en Main.
 *
 * Es AutoCloseable porque algunas implementaciones tienen recursos que liberar
 * al terminar (el pool de conexiones de JDBC). close() no lanza excepciones
 * checked para poder usarla cómodamente en un try-with-resources.
 */
public interface FabricaDao extends AutoCloseable {

    AnimalDao animales();

    AdoptanteDao adoptantes();

    AdopcionDao adopciones();

    @Override
    void close();
}