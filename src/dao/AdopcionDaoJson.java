package dao;

import excepciones.DatosInvalidosException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;
import modelo.Adopcion;
import modelo.Animal;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de AdopcionDao que guarda los datos en el fichero "adopciones.json"
 * usando JSON-B (Tema 4, apartado 4.3.5).
 *
 * El fichero contiene un array JSON con todos los objetos. Como es un fichero
 * de acceso secuencial (Tema 3, 3.9.1), cada operación lee la lista entera,
 * la modifica en memoria y reescribe el fichero completo.
 */
public class AdopcionDaoJson implements AdopcionDao {

    /**
     * Tema 4, 4.3.5.1 - Borrado de tipos (type erasure): no existe
     * List<Adopcion>.class, así que se crea una subclase anónima de ArrayList<Adopcion>
     * que sí recuerda el tipo, y getGenericSuperclass() se lo pasa a JSON-B.
     */
    private static final Type TIPO_LISTA =
            new ArrayList<Adopcion>() {}.getClass().getGenericSuperclass();

    private final Path archivo;

    /**
     * Para comprobar que existen el animal y el adoptante (como haría una
     * clave ajena en la base de datos) y para actualizar el animal.
     */
    private final AnimalDao animales;
    private final AdoptanteDao adoptantes;

    /**
     * Objeto JSON-B (Tema 4, 4.3.5). Se configura con formato (pretty print)
     * para que el fichero sea legible por personas (Tema 4, 4.3.4.1).
     */
    private final Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withFormatting(true));

    /** Usa el directorio "datos" (ruta relativa al directorio de trabajo). */
    public AdopcionDaoJson() {
        this(Path.of("datos"));
    }

    public AdopcionDaoJson(Path directorio) {
        if (directorio == null) {
            throw new IllegalArgumentException("El directorio no puede ser null");
        }
        this.archivo = directorio.resolve("adopciones.json");
        this.animales = new AnimalDaoJson(directorio);
        this.adoptantes = new AdoptanteDaoJson(directorio);
    }

    // =====================================================================
    // Lectura y escritura del fichero JSON
    // =====================================================================

    /** Unmarshalling: JSON -> lista de objetos. */
    private List<Adopcion> leer() throws ProtectoraException {
        try {
            if (!Files.exists(archivo) || Files.size(archivo) == 0) {
                return new ArrayList<>();
            }
            // try-with-resources: el lector se cierra solo (Tema 3, 3.4.3)
            try (BufferedReader lector = Files.newBufferedReader(archivo)) {
                List<Adopcion> lista = jsonb.fromJson(lector, TIPO_LISTA);
                if (lista == null) {
                    return new ArrayList<>();
                }
                return lista;
            }
        } catch (IOException | JsonbException e) {
            // Tema 3, 3.4.2 opción 5: envolver en una checked propia SIN perder la causa
            throw new ProtectoraException("Error al leer el fichero " + archivo, e);
        }
    }

    /** Marshalling: lista de objetos -> JSON. Reescribe el fichero entero. */
    private void guardar(List<Adopcion> lista) throws ProtectoraException {
        try {
            Files.createDirectories(archivo.toAbsolutePath().getParent());
            try (BufferedWriter escritor = Files.newBufferedWriter(archivo)) {
                jsonb.toJson(lista, escritor);
            }
        } catch (IOException | JsonbException e) {
            throw new ProtectoraException("Error al guardar el fichero " + archivo, e);
        }
    }

    /** Devuelve la posición en la lista del objeto con ese ID, o -1 si no está. */
    private int buscarPosicion(List<Adopcion> lista, int id) {
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Simula las claves ajenas de la base de datos: el animal y el adoptante
     * de la adopción tienen que existir. Así JSON y JDBC se comportan igual.
     */
    private void comprobarReferencias(Adopcion adopcion) throws ProtectoraException {
        try {
            animales.buscarPorId(adopcion.getAnimalId());
            adoptantes.buscarPorId(adopcion.getAdoptanteId());
        } catch (EntidadNoEncontradaException | DatosInvalidosException e) {
            throw new DatosInvalidosException("No existe el animal " + adopcion.getAnimalId()
                    + " o el adoptante " + adopcion.getAdoptanteId(), e);
        }
    }

    /**
     * Como en un fichero no hay base de datos que genere el ID,
     * se calcula aquí: el mayor ID que exista + 1.
     */
    private int siguienteId(List<Adopcion> lista) {
        int maximo = 0;
        for (Adopcion a : lista) {
            if (a.getId() > maximo) {
                maximo = a.getId();
            }
        }
        return maximo + 1;
    }

    // =====================================================================
    // CRUD
    // =====================================================================

    @Override
    public int crear(Adopcion adopcion) throws ProtectoraException {
        if (adopcion == null) {
            throw new DatosInvalidosException("La adopción es obligatoria");
        }
        if (adopcion.getId() != 0) {
            throw new DatosInvalidosException("La adopción ya tiene ID (" + adopcion.getId() + "): usa actualizar()");
        }
        comprobarReferencias(adopcion);
        List<Adopcion> lista = leer();
        int nuevoId = siguienteId(lista);
        adopcion.setId(nuevoId);
        lista.add(adopcion);
        guardar(lista);
        return nuevoId;
    }

    @Override
    public Adopcion buscarPorId(int id) throws ProtectoraException {
        Comprobaciones.id(id, "de la adopción");
        List<Adopcion> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe una adopción con el ID " + id);
        }
        return lista.get(posicion);
    }

    @Override
    public List<Adopcion> listarTodos() throws ProtectoraException {
        return leer();
    }

    @Override
    public void actualizar(Adopcion adopcion) throws ProtectoraException {
        if (adopcion == null || adopcion.getId() == 0) {
            throw new DatosInvalidosException("La adopción no tiene ID: primero hay que crearla");
        }
        comprobarReferencias(adopcion);
        List<Adopcion> lista = leer();
        int posicion = buscarPosicion(lista, adopcion.getId());
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe una adopción con el ID " + adopcion.getId());
        }
        lista.set(posicion, adopcion);
        guardar(lista);
    }

    @Override
    public void eliminar(int id) throws ProtectoraException {
        Comprobaciones.id(id, "de la adopción");
        List<Adopcion> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe una adopción con el ID " + id);
        }
        lista.remove(posicion);
        guardar(lista);
    }

    // =====================================================================
    // Operaciones no CRUD
    // =====================================================================

    @Override
    public List<Adopcion> listarPorAdoptante(int adoptanteId) throws ProtectoraException {
        Comprobaciones.id(adoptanteId, "del adoptante");
        List<Adopcion> resultado = new ArrayList<>();
        for (Adopcion a : leer()) {
            if (a.getAdoptanteId() == adoptanteId) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    @Override
    public List<Adopcion> listarPorAnimal(int animalId) throws ProtectoraException {
        Comprobaciones.id(animalId, "del animal");
        List<Adopcion> resultado = new ArrayList<>();
        for (Adopcion a : leer()) {
            if (a.getAnimalId() == animalId) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    /**
     * Con ficheros NO hay transacciones: si fallara al guardar el animal,
     * la adopción ya estaría escrita. Es justo el problema que resuelven
     * las transacciones de la base de datos (Tema 5, 5.16).
     */
    @Override
    public int registrarAdopcion(Adopcion adopcion) throws ProtectoraException {
        if (adopcion == null) {
            throw new DatosInvalidosException("La adopción es obligatoria");
        }
        Comprobaciones.id(adopcion.getAnimalId(), "del animal");
        Comprobaciones.id(adopcion.getAdoptanteId(), "del adoptante");

        Animal animal = animales.buscarPorId(adopcion.getAnimalId());
        if (!animal.isDisponible()) {
            throw new DatosInvalidosException("El animal " + animal.getId() + " no está disponible");
        }
        try {
            adoptantes.buscarPorId(adopcion.getAdoptanteId());
        } catch (EntidadNoEncontradaException e) {
            throw new DatosInvalidosException("No existe el adoptante " + adopcion.getAdoptanteId(), e);
        }
        int id = crear(adopcion);
        animal.setDisponible(false);
        animales.actualizar(animal);
        return id;
    }

    @Override
    public int contarAdopciones(int adoptanteId) throws ProtectoraException {
        Comprobaciones.id(adoptanteId, "del adoptante");
        adoptantes.buscarPorId(adoptanteId);   // si no existe: EntidadNoEncontradaException, como el procedimiento
        return listarPorAdoptante(adoptanteId).size();
    }
}