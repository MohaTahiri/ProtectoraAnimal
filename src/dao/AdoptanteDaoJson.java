package dao;

import excepciones.DatosInvalidosException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;
import modelo.Adoptante;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de AdoptanteDao que guarda los datos en el fichero "adoptantes.json"
 * usando JSON-B (Tema 4, apartado 4.3.5).
 *
 * El fichero contiene un array JSON con todos los objetos. Como es un fichero
 * de acceso secuencial (Tema 3, 3.9.1), cada operación lee la lista entera,
 * la modifica en memoria y reescribe el fichero completo.
 */
public class AdoptanteDaoJson implements AdoptanteDao {

    /**
     * Tema 4, 4.3.5.1 - Borrado de tipos (type erasure): no existe
     * List<Adoptante>.class, así que se crea una subclase anónima de ArrayList<Adoptante>
     * que sí recuerda el tipo, y getGenericSuperclass() se lo pasa a JSON-B.
     */
    private static final Type TIPO_LISTA =
            new ArrayList<Adoptante>() {}.getClass().getGenericSuperclass();

    private final Path archivo;

    /**
     * Objeto JSON-B (Tema 4, 4.3.5). Se configura con formato (pretty print)
     * para que el fichero sea legible por personas (Tema 4, 4.3.4.1).
     */
    private final Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withFormatting(true));

    /** Usa el directorio "datos" (ruta relativa al directorio de trabajo). */
    public AdoptanteDaoJson() {
        this(Path.of("datos"));
    }

    public AdoptanteDaoJson(Path directorio) {
        if (directorio == null) {
            throw new IllegalArgumentException("El directorio no puede ser null");
        }
        this.archivo = directorio.resolve("adoptantes.json");
    }

    // =====================================================================
    // Lectura y escritura del fichero JSON
    // =====================================================================

    /** Unmarshalling: JSON -> lista de objetos. */
    private List<Adoptante> leer() throws ProtectoraException {
        try {
            if (!Files.exists(archivo) || Files.size(archivo) == 0) {
                return new ArrayList<>();
            }
            // try-with-resources: el lector se cierra solo (Tema 3, 3.4.3)
            try (BufferedReader lector = Files.newBufferedReader(archivo)) {
                List<Adoptante> lista = jsonb.fromJson(lector, TIPO_LISTA);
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
    private void guardar(List<Adoptante> lista) throws ProtectoraException {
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
    private int buscarPosicion(List<Adoptante> lista, String id) {
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void comprobarNoNulo(Adoptante adoptante) throws DatosInvalidosException {
        if (adoptante == null || adoptante.getId() == null) {
            throw new DatosInvalidosException("El adoptante y su ID son obligatorios");
        }
    }

    // =====================================================================
    // CRUD
    // =====================================================================

    @Override
    public void crear(Adoptante adoptante) throws ProtectoraException {
        comprobarNoNulo(adoptante);
        List<Adoptante> lista = leer();
        if (buscarPosicion(lista, adoptante.getId()) != -1) {
            throw new DatosInvalidosException("Ya existe un adoptante con el ID " + adoptante.getId());
        }
        lista.add(adoptante);
        guardar(lista);
    }

    @Override
    public Adoptante buscarPorId(String id) throws ProtectoraException {
        List<Adoptante> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un adoptante con el ID " + id);
        }
        return lista.get(posicion);
    }

    @Override
    public List<Adoptante> listarTodos() throws ProtectoraException {
        return leer();
    }

    @Override
    public void actualizar(Adoptante adoptante) throws ProtectoraException {
        comprobarNoNulo(adoptante);
        List<Adoptante> lista = leer();
        int posicion = buscarPosicion(lista, adoptante.getId());
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un adoptante con el ID " + adoptante.getId());
        }
        lista.set(posicion, adoptante);
        guardar(lista);
    }

    @Override
    public void eliminar(String id) throws ProtectoraException {
        List<Adoptante> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un adoptante con el ID " + id);
        }
        lista.remove(posicion);
        guardar(lista);
    }

    // =====================================================================
    // Operaciones no CRUD
    // =====================================================================

    @Override
    public Adoptante buscarPorEmail(String email) throws ProtectoraException {
        if (email == null || email.isBlank()) {
            throw new DatosInvalidosException("El email no puede estar vacío");
        }
        for (Adoptante a : leer()) {
            if (email.equalsIgnoreCase(a.getEmail())) {
                return a;
            }
        }
        throw new EntidadNoEncontradaException("No existe ningún adoptante con el email " + email);
    }
}
