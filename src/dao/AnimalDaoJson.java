package dao;

import excepciones.DatosInvalidosException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de AnimalDao que guarda los datos en el fichero "animales.json"
 * usando JSON-B (Tema 4, apartado 4.3.5).
 *
 * El fichero contiene un array JSON con todos los objetos. Como es un fichero
 * de acceso secuencial (Tema 3, 3.9.1), cada operación lee la lista entera,
 * la modifica en memoria y reescribe el fichero completo.
 */
public class AnimalDaoJson implements AnimalDao {

    /**
     * Tema 4, 4.3.5.1 - Borrado de tipos (type erasure): no existe
     * List<Animal>.class, así que se crea una subclase anónima de ArrayList<Animal>
     * que sí recuerda el tipo, y getGenericSuperclass() se lo pasa a JSON-B.
     */
    private static final Type TIPO_LISTA = new ArrayList<Animal>() {}.getClass().getGenericSuperclass();

    private final Path archivo;

    /** Carpeta de los datos, para consultar las adopciones al borrar. */
    private final Path directorio;

    /**
     * Objeto JSON-B (Tema 4, 4.3.5). Se configura con formato (pretty print)
     * para que el fichero sea legible por personas (Tema 4, 4.3.4.1).
     */
    private final Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withFormatting(true));

    /** Usa el directorio "datos" (ruta relativa al directorio de trabajo). */
    public AnimalDaoJson() {
        this(Path.of("datos"));
    }

    public AnimalDaoJson(Path directorio) {
        if (directorio == null) {
            throw new IllegalArgumentException("El directorio no puede ser null");
        }
        this.directorio = directorio;
        this.archivo = directorio.resolve("animales.json");
    }

    // =====================================================================
    // Lectura y escritura del fichero JSON
    // =====================================================================

    /** Unmarshalling: JSON -> lista de objetos. */
    private List<Animal> leer() throws ProtectoraException {
        try {
            if (!Files.exists(archivo) || Files.size(archivo) == 0) {
                return new ArrayList<>();
            }
            // try-with-resources: el lector se cierra solo (Tema 3, 3.4.3)
            try (BufferedReader lector = Files.newBufferedReader(archivo)) {
                List<Animal> lista = jsonb.fromJson(lector, TIPO_LISTA);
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
    private void guardar(List<Animal> lista) throws ProtectoraException {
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
    private int buscarPosicion(List<Animal> lista, int id) {
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Como en un fichero no hay base de datos que genere el ID,
     * se calcula aquí: el mayor ID que exista + 1.
     */
    private int siguienteId(List<Animal> lista) {
        int maximo = 0;
        for (Animal a : lista) {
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
    public int crear(Animal animal) throws ProtectoraException {
        if (animal == null) {
            throw new DatosInvalidosException("El animal es obligatorio");
        }
        if (animal.getId() != 0) {
            throw new DatosInvalidosException("El animal ya tiene ID (" + animal.getId() + "): usa actualizar()");
        }
        List<Animal> lista = leer();
        int nuevoId = siguienteId(lista);
        animal.setId(nuevoId);
        lista.add(animal);
        guardar(lista);
        return nuevoId;
    }

    @Override
    public Animal buscarPorId(int id) throws ProtectoraException {
        Comprobaciones.id(id, "del animal");
        List<Animal> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un animal con el ID " + id);
        }
        return lista.get(posicion);
    }

    @Override
    public List<Animal> listarTodos() throws ProtectoraException {
        return leer();
    }

    @Override
    public void actualizar(Animal animal) throws ProtectoraException {
        if (animal == null || animal.getId() == 0) {
            throw new DatosInvalidosException("El animal no tiene ID: primero hay que crearlo");
        }
        List<Animal> lista = leer();
        int posicion = buscarPosicion(lista, animal.getId());
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un animal con el ID " + animal.getId());
        }
        lista.set(posicion, animal);
        guardar(lista);
    }

    @Override
    public void eliminar(int id) throws ProtectoraException {
        Comprobaciones.id(id, "del animal");
        List<Animal> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un animal con el ID " + id);
        }
        // Simula la clave ajena de la base de datos: no se borra si tiene adopciones.
        // El DAO de adopciones se crea aquí (y no en el constructor) para no crear
        // un bucle: AdopcionDaoJson ya crea un AnimalDaoJson en su constructor.
        if (!new AdopcionDaoJson(directorio).listarPorAnimal(id).isEmpty()) {
            throw new DatosInvalidosException(
                    "No se puede borrar el animal " + id + ": tiene adopciones registradas");
        }
        lista.remove(posicion);
        guardar(lista);
    }

    // =====================================================================
    // Operaciones no CRUD
    // =====================================================================

    @Override
    public List<Animal> buscarPorEspecie(Especie especie) throws ProtectoraException {
        Comprobaciones.noNulo(especie, "La especie");
        List<Animal> resultado = new ArrayList<>();
        for (Animal a : leer()) {
            if (a.getEspecie() == especie) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    @Override
    public List<Animal> listarDisponibles() throws ProtectoraException {
        List<Animal> resultado = new ArrayList<>();
        for (Animal a : leer()) {
            if (a.isDisponible()) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    @Override
    public List<Animal> buscarPorEstadoSalud(EstadoSalud estado) throws ProtectoraException {
        Comprobaciones.noNulo(estado, "El estado de salud");
        List<Animal> resultado = new ArrayList<>();
        for (Animal a : leer()) {
            if (a.getEstadoSalud() == estado) {
                resultado.add(a);
            }
        }
        return resultado;
    }
}
