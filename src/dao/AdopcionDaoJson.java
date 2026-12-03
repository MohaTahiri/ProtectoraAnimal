package dao;

import dao.AdopcionDao;
import dao.AdoptanteDao;
import dao.AnimalDao;
import dao.Validaciones;
import excepciones.AlmacenamientoException;
import excepciones.DatosInvalidosException;
import excepciones.EntidadDuplicadaException;
import excepciones.EntidadNoEncontradaException;
import excepciones.OperacionNoPermitidaException;
import excepciones.ProtectoraException;
import modelo.Adopcion;
import modelo.Animal;

import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementación de AdopcionDao que guarda los datos en "adopciones.json" con JSON-B.
 *
 * Un fichero JSON no tiene claves ajenas, así que esta clase recibe los DAO de
 * animales y adoptantes y comprueba ella misma que las referencias existen
 * (lo que en la base de datos hace la restricción FOREIGN KEY).
 */
public class AdopcionDaoJson implements AdopcionDao {

    private static final Type TIPO_LISTA =
            new ArrayList<Adopcion>() {}.getClass().getGenericSuperclass();

    private final Path archivo;
    private final AnimalDao animales;
    private final AdoptanteDao adoptantes;

    public AdopcionDaoJson(Path directorio, AnimalDao animales, AdoptanteDao adoptantes) {
        Validaciones.requerirNoNulo(directorio, "El directorio");
        Validaciones.requerirNoNulo(animales, "El DAO de animales");
        Validaciones.requerirNoNulo(adoptantes, "El DAO de adoptantes");
        this.archivo = directorio.resolve("adopciones.json");
        this.animales = animales;
        this.adoptantes = adoptantes;
    }

    // ---------------- lectura / escritura ----------------

    private List<Adopcion> leer() throws AlmacenamientoException {
        List<Adopcion> lista = AlmacenamientoJson.leer(archivo, TIPO_LISTA);
        return lista == null ? new ArrayList<>() : lista;
    }

    private void guardar(List<Adopcion> lista) throws AlmacenamientoException {
        AlmacenamientoJson.guardar(archivo, lista);
    }

    private static int buscarPosicion(List<Adopcion> lista, String id) {
        for (int i = 0; i < lista.size(); i++) {
            if (id.equals(lista.get(i).getId())) {
                return i;
            }
        }
        return -1;
    }

    private static void comprobar(Adopcion adopcion) {
        Validaciones.requerirNoNulo(adopcion, "La adopción");
        Validaciones.requerirTexto(adopcion.getId(), "El id de la adopción");
        Validaciones.requerirTexto(adopcion.getAnimalId(), "El animal de la adopción");
        Validaciones.requerirTexto(adopcion.getAdoptanteId(), "El adoptante de la adopción");
        Validaciones.requerirNoNulo(adopcion.getFecha(), "La fecha de la adopción");
    }

    /** Equivale a la comprobación de claves ajenas de la base de datos. */
    private void comprobarReferencias(Adopcion adopcion) throws ProtectoraException {
        if (animales.buscarPorId(adopcion.getAnimalId()).isEmpty()) {
            throw new DatosInvalidosException("La adopción referencia un animal que no existe: "
                    + adopcion.getAnimalId());
        }
        if (adoptantes.buscarPorId(adopcion.getAdoptanteId()).isEmpty()) {
            throw new DatosInvalidosException("La adopción referencia un adoptante que no existe: "
                    + adopcion.getAdoptanteId());
        }
    }

    // ---------------- CRUD ----------------

    /*
     * Orden de las comprobaciones = el de la base de datos: primero id repetido,
     * después claves ajenas. Las referencias se comprueban FUERA de los bloques
     * synchronized de esta clase: consultan a los DAO de animales y adoptantes, que a
     * su vez consultan a este, y si se hiciera con el cerrojo cogido podría
     * producirse un interbloqueo (deadlock) entre hilos.
     */
    @Override
    public void crear(Adopcion adopcion) throws ProtectoraException {
        comprobar(adopcion);
        if (buscarPorId(adopcion.getId()).isPresent()) {
            throw new EntidadDuplicadaException("Ya existe una adopción con el id " + adopcion.getId());
        }
        comprobarReferencias(adopcion);
        insertar(adopcion);
    }

    private synchronized void insertar(Adopcion adopcion) throws ProtectoraException {
        List<Adopcion> lista = leer();
        if (buscarPosicion(lista, adopcion.getId()) != -1) {
            throw new EntidadDuplicadaException("Ya existe una adopción con el id " + adopcion.getId());
        }
        lista.add(adopcion);
        guardar(lista);
    }

    @Override
    public synchronized Optional<Adopcion> buscarPorId(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Adopcion> lista = leer();
        int posicion = buscarPosicion(lista, id);
        return posicion == -1 ? Optional.empty() : Optional.of(lista.get(posicion));
    }

    @Override
    public synchronized List<Adopcion> listarTodos() throws ProtectoraException {
        return leer();
    }

    @Override
    public void actualizar(Adopcion adopcion) throws ProtectoraException {
        comprobar(adopcion);
        if (buscarPorId(adopcion.getId()).isEmpty()) {
            throw new EntidadNoEncontradaException("No existe una adopción con el id " + adopcion.getId());
        }
        comprobarReferencias(adopcion);
        reemplazar(adopcion);
    }

    private synchronized void reemplazar(Adopcion adopcion) throws ProtectoraException {
        List<Adopcion> lista = leer();
        int posicion = buscarPosicion(lista, adopcion.getId());
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe una adopción con el id " + adopcion.getId());
        }
        lista.set(posicion, adopcion);
        guardar(lista);
    }

    @Override
    public synchronized void eliminar(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Adopcion> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe una adopción con el id " + id);
        }
        lista.remove(posicion);
        guardar(lista);
    }

    // ---------------- operaciones no CRUD ----------------

    @Override
    public synchronized List<Adopcion> listarPorAdoptante(String adoptanteId) throws ProtectoraException {
        Validaciones.requerirTexto(adoptanteId, "El id del adoptante");
        List<Adopcion> resultado = new ArrayList<>();
        for (Adopcion a : leer()) {
            if (adoptanteId.equals(a.getAdoptanteId())) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    @Override
    public synchronized List<Adopcion> listarPorAnimal(String animalId) throws ProtectoraException {
        Validaciones.requerirTexto(animalId, "El id del animal");
        List<Adopcion> resultado = new ArrayList<>();
        for (Adopcion a : leer()) {
            if (animalId.equals(a.getAnimalId())) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    /**
     * Mismas reglas y mismo ORDEN de comprobaciones que el procedimiento almacenado
     * de la base de datos. Aquí son dos ficheros distintos, así que no puede ser
     * atómico de verdad: si falla la segunda escritura se deshace la primera.
     */
    @Override
    public int registrarAdopcion(Adopcion adopcion) throws ProtectoraException {
        comprobar(adopcion);

        Animal animal = animales.buscarPorId(adopcion.getAnimalId()).orElseThrow(
                () -> new EntidadNoEncontradaException("No existe el animal " + adopcion.getAnimalId()));
        if (adoptantes.buscarPorId(adopcion.getAdoptanteId()).isEmpty()) {
            throw new EntidadNoEncontradaException("No existe el adoptante " + adopcion.getAdoptanteId());
        }
        if (!animal.isDisponible()) {
            throw new OperacionNoPermitidaException("El animal " + animal.getId() + " no está disponible");
        }

        crear(adopcion); // puede lanzar EntidadDuplicadaException

        animal.setDisponible(false);
        try {
            animales.actualizar(animal);
        } catch (ProtectoraException e) {
            // Compensación: se deshace la adopción guardada para no dejar datos a medias
            try {
                eliminar(adopcion.getId());
            } catch (ProtectoraException ex) {
                e.addSuppressed(ex);
            }
            throw e;
        }
        return listarPorAdoptante(adopcion.getAdoptanteId()).size();
    }
}