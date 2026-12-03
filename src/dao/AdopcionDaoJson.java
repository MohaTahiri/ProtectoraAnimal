package dao;

import excepciones.DatosInvalidosException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;
import modelo.Adopcion;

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
    private int buscarPosicion(List<Adopcion> lista, String id) {
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void comprobarNoNulo(Adopcion adopcion) throws DatosInvalidosException {
        if (adopcion == null || adopcion.getId() == null) {
            throw new DatosInvalidosException("La adopción y su ID son obligatorios");
        }
    }

    // =====================================================================
    // CRUD
    // =====================================================================

    @Override
    public void crear(Adopcion adopcion) throws ProtectoraException {
        comprobarNoNulo(adopcion);
        List<Adopcion> lista = leer();
        if (buscarPosicion(lista, adopcion.getId()) != -1) {
            throw new DatosInvalidosException("Ya existe una adopción con el ID " + adopcion.getId());
        }
        lista.add(adopcion);
        guardar(lista);
    }

    @Override
    public Adopcion buscarPorId(String id) throws ProtectoraException {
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
        comprobarNoNulo(adopcion);
        List<Adopcion> lista = leer();
        int posicion = buscarPosicion(lista, adopcion.getId());
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe una adopción con el ID " + adopcion.getId());
        }
        lista.set(posicion, adopcion);
        guardar(lista);
    }

    @Override
    public void eliminar(String id) throws ProtectoraException {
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
    public List<Adopcion> listarPorAdoptante(String adoptanteId) throws ProtectoraException {
        List<Adopcion> resultado = new ArrayList<>();
        for (Adopcion a : leer()) {
            if (a.getAdoptanteId().equals(adoptanteId)) {
                resultado.add(a);
            }
        }
        return resultado;
    }

    @Override
    public List<Adopcion> listarPorAnimal(String animalId) throws ProtectoraException {
        List<Adopcion> resultado = new ArrayList<>();
        for (Adopcion a : leer()) {
            if (a.getAnimalId().equals(animalId)) {
                resultado.add(a);
            }
        }
        return resultado;
    }
}
