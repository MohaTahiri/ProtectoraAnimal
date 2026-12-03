package dao;

import excepciones.ProtectoraException;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;

import java.util.List;
import java.util.Optional;

/**
 * DAO de Animal. La interfaz no depende del medio de almacenamiento: no hay
 * rutas, ficheros, conexiones ni excepciones de JSON o SQL.
 *
 * Contrato de errores (igual para todas las implementaciones):
 *  - Argumento null o id vacío -> IllegalArgumentException (error del programador).
 *  - Cualquier fallo técnico del almacén -> AlmacenamientoException.
 *  - Los errores de negocio se indican en cada método.
 * Todas son subclases de ProtectoraException.
 */
public interface AnimalDao {

    // ---- CRUD ----

    /**
     * Guarda un animal nuevo.
     * @throws excepciones.EntidadDuplicadaException si ya existe un animal con ese id
     */
    void crear(Animal animal) throws ProtectoraException;

    /** @return el animal, o Optional.empty() si no existe (no es un error) */
    Optional<Animal> buscarPorId(String id) throws ProtectoraException;

    /** @return todos los animales; lista vacía si no hay ninguno (nunca null) */
    List<Animal> listarTodos() throws ProtectoraException;

    /**
     * Reemplaza los datos del animal que tiene ese id.
     * @throws excepciones.EntidadNoEncontradaException si no existe
     */
    void actualizar(Animal animal) throws ProtectoraException;

    /**
     * Elimina el animal con ese id.
     * @throws excepciones.EntidadNoEncontradaException si no existe
     * @throws excepciones.OperacionNoPermitidaException si tiene adopciones registradas
     */
    void eliminar(String id) throws ProtectoraException;

    // ---- Operaciones no CRUD ----

    /** Animales de una especie concreta (lista vacía si no hay). */
    List<Animal> buscarPorEspecie(Especie especie) throws ProtectoraException;

    /** Animales que se pueden adoptar ahora mismo. */
    List<Animal> listarDisponibles() throws ProtectoraException;

    /** Animales con un estado de salud concreto. */
    List<Animal> buscarPorEstadoSalud(EstadoSalud estado) throws ProtectoraException;
}