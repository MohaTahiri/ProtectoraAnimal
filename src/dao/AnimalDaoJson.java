package dao.json;

import dao.AdopcionDao;
import dao.AlmacenamientoJson;
import dao.AnimalDao;
import dao.Validaciones;
import excepciones.AlmacenamientoException;
import excepciones.EntidadDuplicadaException;
import excepciones.EntidadNoEncontradaException;
import excepciones.OperacionNoPermitidaException;
import excepciones.ProtectoraException;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;

import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementación de AnimalDao que guarda los datos en "animales.json" con JSON-B.
 *
 * El fichero es un array JSON. Como es de acceso secuencial, cada operación lee
 * la lista entera, la modifica en memoria y reescribe el fichero. Los métodos
 * son synchronized para que dos hilos no se pisen al leer-modificar-escribir.
 */
public class AnimalDaoJson implements AnimalDao {

    /** Type erasure: no existe List<Animal>.class, se obtiene con una subclase anónima. */
    private static final Type TIPO_LISTA =
            new ArrayList<Animal>() {}.getClass().getGenericSuperclass();

    private final Path archivo;

    /**
     * Para respetar la regla "no se borra un animal con adopciones" (que en la base
     * de datos hace la clave ajena). La asigna FabricaDaoJson; si es null no se comprueba.
     */
    private volatile AdopcionDao adopciones;

    public AnimalDaoJson(Path directorio) {
        Validaciones.requerirNoNulo(directorio, "El directorio");
        this.archivo = directorio.resolve("animales.json");
    }

    public void setAdopciones(AdopcionDao adopciones) {
        this.adopciones = adopciones;
    }

    // ---------------- lectura / escritura ----------------

    private List<Animal> leer() throws AlmacenamientoException {
        List<Animal> lista = AlmacenamientoJson.leer(archivo, TIPO_LISTA);
        return lista == null ? new ArrayList<>() : lista;
    }

    private void guardar(List<Animal> lista) throws AlmacenamientoException {
        AlmacenamientoJson.guardar(archivo, lista);
    }

    /** Posición del animal con ese id, o -1 si no está. */
    private static int buscarPosicion(List<Animal> lista, String id) {
        for (int i = 0; i < lista.size(); i++) {
            if (id.equals(lista.get(i).getId())) {
                return i;
            }
        }
        return -1;
    }

    private static void comprobar(Animal animal) {
        Validaciones.requerirNoNulo(animal, "El animal");
        Validaciones.requerirTexto(animal.getId(), "El id del animal");
    }

    // ---------------- CRUD ----------------

    @Override
    public synchronized void crear(Animal animal) throws ProtectoraException {
        comprobar(animal);
        List<Animal> lista = leer();
        if (buscarPosicion(lista, animal.getId()) != -1) {
            throw new EntidadDuplicadaException("Ya existe un animal con el id " + animal.getId());
        }
        lista.add(animal);
        guardar(lista);
    }

    @Override
    public synchronized Optional<Animal> buscarPorId(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Animal> lista = leer();
        int posicion = buscarPosicion(lista, id);
        return posicion == -1 ? Optional.empty() : Optional.of(lista.get(posicion));
    }

    @Override
    public synchronized List<Animal> listarTodos() throws ProtectoraException {
        return leer();
    }

    @Override
    public synchronized void actualizar(Animal animal) throws ProtectoraException {
        comprobar(animal);
        List<Animal> lista = leer();
        int posicion = buscarPosicion(lista, animal.getId());
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un animal con el id " + animal.getId());
        }
        lista.set(posicion, animal);
        guardar(lista);
    }

    @Override
    public synchronized void eliminar(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Animal> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un animal con el id " + id);
        }
        AdopcionDao adopcionesActuales = adopciones;
        if (adopcionesActuales != null && !adopcionesActuales.listarPorAnimal(id).isEmpty()) {
            throw new OperacionNoPermitidaException(
                    "No se puede eliminar el animal " + id + ": tiene adopciones registradas");
        }
        lista.remove(posicion);
        guardar(lista);
    }

    // ---------------- operaciones no CRUD ----------------

    @Override
    public synchronized List<Animal> buscarPorEspecie(Especie especie) throws ProtectoraException {
        Validaciones.requerirNoNulo(especie, "La especie");
        List<Animal> resultado = new ArrayList<>();
        for (Animal a : leer()) {
            if (a.getEspecie() == especie) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    @Override
    public synchronized List<Animal> listarDisponibles() throws ProtectoraException {
        List<Animal> resultado = new ArrayList<>();
        for (Animal a : leer()) {
            if (a.isDisponible()) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    @Override
    public synchronized List<Animal> buscarPorEstadoSalud(EstadoSalud estado) throws ProtectoraException {
        Validaciones.requerirNoNulo(estado, "El estado de salud");
        List<Animal> resultado = new ArrayList<>();
        for (Animal a : leer()) {
            if (a.getEstadoSalud() == estado) {
                resultado.add(a);
            }
        }
        return resultado;
    }
}