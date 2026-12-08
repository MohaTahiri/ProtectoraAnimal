package dao;

import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;

import java.util.List;

/**
 * Interfaz DAO de Animal: operaciones CRUD y operaciones propias.
 * Cualquier fallo de acceso a los datos se avisa con ProtectoraException.
 */
public interface AnimalDao {

    // ---- CRUD ----

    /**
     * Guarda el animal y le asigna un ID nuevo (con setId).
     * @return el ID generado
     */
    int crear(Animal animal) throws ProtectoraException;

    /** @throws EntidadNoEncontradaException si no existe ningún animal con ese ID */
    Animal buscarPorId(int id) throws ProtectoraException;

    List<Animal> listarTodos() throws ProtectoraException;

    void actualizar(Animal animal) throws ProtectoraException;

    void eliminar(int id) throws ProtectoraException;

    // ---- Operaciones no CRUD ----

    /** Animales de una especie concreta. */
    List<Animal> buscarPorEspecie(Especie especie) throws ProtectoraException;

    /** Animales que se pueden adoptar ahora mismo. */
    List<Animal> listarDisponibles() throws ProtectoraException;

    /** Animales con un estado de salud concreto. */
    List<Animal> buscarPorEstadoSalud(EstadoSalud estado) throws ProtectoraException;
}
