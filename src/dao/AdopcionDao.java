package dao;

import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Adopcion;

import java.util.List;

/**
 * Interfaz DAO de Adopcion: operaciones CRUD y operaciones propias.
 * Cualquier fallo de acceso a los datos se avisa con ProtectoraException.
 */
public interface AdopcionDao {

    // ---- CRUD ----

    /**
     * Guarda la adopción y le asigna un ID nuevo (con setId).
     * @return el ID generado
     */
    int crear(Adopcion adopcion) throws ProtectoraException;

    /** @throws EntidadNoEncontradaException si no existe ninguna adopción con ese ID */
    Adopcion buscarPorId(int id) throws ProtectoraException;

    List<Adopcion> listarTodos() throws ProtectoraException;

    void actualizar(Adopcion adopcion) throws ProtectoraException;

    void eliminar(int id) throws ProtectoraException;

    // ---- Operaciones no CRUD ----

    /** Adopciones realizadas por un adoptante. */
    List<Adopcion> listarPorAdoptante(int adoptanteId) throws ProtectoraException;

    /** Historial de adopciones de un animal. */
    List<Adopcion> listarPorAnimal(int animalId) throws ProtectoraException;

    /**
     * Registra una adopción completa: comprueba que el animal esté disponible,
     * crea la adopción y marca el animal como NO disponible.
     * O se hace todo o no se hace nada.
     *
     * @return el ID de la adopción creada
     * @throws EntidadNoEncontradaException si el animal no existe
     * @throws excepciones.DatosInvalidosException si el animal ya no está disponible
     */
    int registrarAdopcion(Adopcion adopcion) throws ProtectoraException;

    /** Número de adopciones realizadas por un adoptante. */
    int contarAdopciones(int adoptanteId) throws ProtectoraException;
}