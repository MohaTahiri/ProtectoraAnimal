package dao;

import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Adoptante;

import java.util.List;

/**
 * Interfaz DAO de Adoptante: operaciones CRUD y operaciones propias.
 * Cualquier fallo de acceso a los datos se avisa con ProtectoraException.
 */
public interface AdoptanteDao {

    // ---- CRUD ----

    /**
     * Guarda el adoptante y le asigna un ID nuevo (con setId).
     * @return el ID generado
     */
    int crear(Adoptante adoptante) throws ProtectoraException;

    /** @throws EntidadNoEncontradaException si no existe ningún adoptante con ese ID */
    Adoptante buscarPorId(int id) throws ProtectoraException;

    List<Adoptante> listarTodos() throws ProtectoraException;

    void actualizar(Adoptante adoptante) throws ProtectoraException;

    void eliminar(int id) throws ProtectoraException;

    // ---- Operaciones no CRUD ----

    /**
     * Busca un adoptante por su email (sin distinguir mayúsculas).
     * @throws EntidadNoEncontradaException si no existe ningún adoptante con ese email
     */
    Adoptante buscarPorEmail(String email) throws ProtectoraException;
}
