package dao;

import excepciones.ProtectoraException;
import modelo.Adopcion;

import java.util.List;
import java.util.Optional;

/**
 * DAO de Adopcion. Mismo contrato de errores que AnimalDao.
 * Una adopción siempre referencia a un animal y a un adoptante que existen.
 */
public interface AdopcionDao {

    // ---- CRUD ----

    /**
     * Guarda una adopción tal cual (no cambia la disponibilidad del animal;
     * para eso está registrarAdopcion).
     * @throws excepciones.EntidadDuplicadaException si ya existe una adopción con ese id
     * @throws excepciones.DatosInvalidosException si el animal o el adoptante no existen
     */
    void crear(Adopcion adopcion) throws ProtectoraException;

    /** @return la adopción, o Optional.empty() si no existe (no es un error) */
    Optional<Adopcion> buscarPorId(String id) throws ProtectoraException;

    /** @return todas las adopciones; lista vacía si no hay ninguna (nunca null) */
    List<Adopcion> listarTodos() throws ProtectoraException;

    /**
     * Reemplaza los datos de la adopción que tiene ese id.
     * @throws excepciones.EntidadNoEncontradaException si no existe
     * @throws excepciones.DatosInvalidosException si el animal o el adoptante no existen
     */
    void actualizar(Adopcion adopcion) throws ProtectoraException;

    /**
     * Elimina la adopción con ese id.
     * @throws excepciones.EntidadNoEncontradaException si no existe
     */
    void eliminar(String id) throws ProtectoraException;

    // ---- Operaciones no CRUD ----

    /** Adopciones realizadas por un adoptante (lista vacía si no hay). */
    List<Adopcion> listarPorAdoptante(String adoptanteId) throws ProtectoraException;

    /** Historial de adopciones de un animal (lista vacía si no hay). */
    List<Adopcion> listarPorAnimal(String animalId) throws ProtectoraException;

    /**
     * Registra una adopción COMPLETA como una sola operación: guarda la adopción
     * y marca el animal como no disponible. O se hacen las dos cosas o ninguna.
     * (En la implementación JDBC es un procedimiento almacenado.)
     *
     * @return el número total de adopciones que tiene ya ese adoptante (incluida esta)
     * @throws excepciones.EntidadNoEncontradaException si el animal o el adoptante no existen
     * @throws excepciones.OperacionNoPermitidaException si el animal no está disponible
     * @throws excepciones.EntidadDuplicadaException si ya existe una adopción con ese id
     */
    int registrarAdopcion(Adopcion adopcion) throws ProtectoraException;
}