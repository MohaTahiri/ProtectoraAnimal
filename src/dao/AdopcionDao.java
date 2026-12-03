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

    void crear(Adopcion adopcion) throws ProtectoraException;

    /** @throws EntidadNoEncontradaException si no existe ninguna adopción con ese ID */
    Adopcion buscarPorId(String id) throws ProtectoraException;

    List<Adopcion> listarTodos() throws ProtectoraException;

    void actualizar(Adopcion adopcion) throws ProtectoraException;

    void eliminar(String id) throws ProtectoraException;

    // ---- Operaciones no CRUD ----

    /** Adopciones realizadas por un adoptante. */
    List<Adopcion> listarPorAdoptante(String adoptanteId) throws ProtectoraException;

    /** Historial de adopciones de un animal. */
    List<Adopcion> listarPorAnimal(String animalId) throws ProtectoraException;
}
