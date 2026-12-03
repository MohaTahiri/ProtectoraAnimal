package dao;

import excepciones.ProtectoraException;
import modelo.Adoptante;

import java.util.List;
import java.util.Optional;

/**
 * DAO de Adoptante. Mismo contrato de errores que AnimalDao.
 * El email es único (sin distinguir mayúsculas de minúsculas).
 */
public interface AdoptanteDao {

    // ---- CRUD ----

    /**
     * Guarda un adoptante nuevo.
     * @throws excepciones.EntidadDuplicadaException si ya existe ese id o ese email
     */
    void crear(Adoptante adoptante) throws ProtectoraException;

    /** @return el adoptante, o Optional.empty() si no existe (no es un error) */
    Optional<Adoptante> buscarPorId(String id) throws ProtectoraException;

    /** @return todos los adoptantes; lista vacía si no hay ninguno (nunca null) */
    List<Adoptante> listarTodos() throws ProtectoraException;

    /**
     * Reemplaza los datos del adoptante que tiene ese id.
     * @throws excepciones.EntidadNoEncontradaException si no existe
     * @throws excepciones.EntidadDuplicadaException si el nuevo email ya es de otro adoptante
     */
    void actualizar(Adoptante adoptante) throws ProtectoraException;

    /**
     * Elimina el adoptante con ese id.
     * @throws excepciones.EntidadNoEncontradaException si no existe
     * @throws excepciones.OperacionNoPermitidaException si tiene adopciones registradas
     */
    void eliminar(String id) throws ProtectoraException;

    // ---- Operaciones no CRUD ----

    /**
     * Busca un adoptante por su email (sin distinguir mayúsculas).
     * @return el adoptante, o Optional.empty() si no hay ninguno con ese email
     */
    Optional<Adoptante> buscarPorEmail(String email) throws ProtectoraException;
}