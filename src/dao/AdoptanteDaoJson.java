package dao.json;

import dao.AdopcionDao;
import dao.AdoptanteDao;
import dao.AlmacenamientoJson;
import dao.Validaciones;
import excepciones.AlmacenamientoException;
import excepciones.EntidadDuplicadaException;
import excepciones.EntidadNoEncontradaException;
import excepciones.OperacionNoPermitidaException;
import excepciones.ProtectoraException;
import modelo.Adoptante;

import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementación de AdoptanteDao que guarda los datos en "adoptantes.json" con JSON-B.
 * Funciona igual que AnimalDaoJson (lee la lista, la modifica y reescribe el fichero).
 */
public class AdoptanteDaoJson implements AdoptanteDao {

    private static final Type TIPO_LISTA =
            new ArrayList<Adoptante>() {}.getClass().getGenericSuperclass();

    private final Path archivo;

    /** Ver AnimalDaoJson.adopciones. */
    private volatile AdopcionDao adopciones;

    public AdoptanteDaoJson(Path directorio) {
        Validaciones.requerirNoNulo(directorio, "El directorio");
        this.archivo = directorio.resolve("adoptantes.json");
    }

    public void setAdopciones(AdopcionDao adopciones) {
        this.adopciones = adopciones;
    }

    // ---------------- lectura / escritura ----------------

    private List<Adoptante> leer() throws AlmacenamientoException {
        List<Adoptante> lista = AlmacenamientoJson.leer(archivo, TIPO_LISTA);
        return lista == null ? new ArrayList<>() : lista;
    }

    private void guardar(List<Adoptante> lista) throws AlmacenamientoException {
        AlmacenamientoJson.guardar(archivo, lista);
    }

    private static int buscarPosicion(List<Adoptante> lista, String id) {
        for (int i = 0; i < lista.size(); i++) {
            if (id.equals(lista.get(i).getId())) {
                return i;
            }
        }
        return -1;
    }

    /** ¿Hay en la lista OTRO adoptante (distinto del id dado) con ese email? */
    private static boolean emailUsadoPorOtro(List<Adoptante> lista, String email, String idPropio) {
        for (Adoptante a : lista) {
            if (email.equalsIgnoreCase(a.getEmail()) && !idPropio.equals(a.getId())) {
                return true;
            }
        }
        return false;
    }

    private static void comprobar(Adoptante adoptante) {
        Validaciones.requerirNoNulo(adoptante, "El adoptante");
        Validaciones.requerirTexto(adoptante.getId(), "El id del adoptante");
        Validaciones.requerirTexto(adoptante.getEmail(), "El email del adoptante");
    }

    // ---------------- CRUD ----------------

    @Override
    public synchronized void crear(Adoptante adoptante) throws ProtectoraException {
        comprobar(adoptante);
        List<Adoptante> lista = leer();
        if (buscarPosicion(lista, adoptante.getId()) != -1) {
            throw new EntidadDuplicadaException("Ya existe un adoptante con el id " + adoptante.getId());
        }
        if (emailUsadoPorOtro(lista, adoptante.getEmail(), adoptante.getId())) {
            throw new EntidadDuplicadaException("Ya existe un adoptante con el email " + adoptante.getEmail());
        }
        lista.add(adoptante);
        guardar(lista);
    }

    @Override
    public synchronized Optional<Adoptante> buscarPorId(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Adoptante> lista = leer();
        int posicion = buscarPosicion(lista, id);
        return posicion == -1 ? Optional.empty() : Optional.of(lista.get(posicion));
    }

    @Override
    public synchronized List<Adoptante> listarTodos() throws ProtectoraException {
        return leer();
    }

    @Override
    public synchronized void actualizar(Adoptante adoptante) throws ProtectoraException {
        comprobar(adoptante);
        List<Adoptante> lista = leer();
        int posicion = buscarPosicion(lista, adoptante.getId());
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un adoptante con el id " + adoptante.getId());
        }
        if (emailUsadoPorOtro(lista, adoptante.getEmail(), adoptante.getId())) {
            throw new EntidadDuplicadaException("Ya existe otro adoptante con el email " + adoptante.getEmail());
        }
        lista.set(posicion, adoptante);
        guardar(lista);
    }

    @Override
    public synchronized void eliminar(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Adoptante> lista = leer();
        int posicion = buscarPosicion(lista, id);
        if (posicion == -1) {
            throw new EntidadNoEncontradaException("No existe un adoptante con el id " + id);
        }
        AdopcionDao adopcionesActuales = adopciones;
        if (adopcionesActuales != null && !adopcionesActuales.listarPorAdoptante(id).isEmpty()) {
            throw new OperacionNoPermitidaException(
                    "No se puede eliminar el adoptante " + id + ": tiene adopciones registradas");
        }
        lista.remove(posicion);
        guardar(lista);
    }

    // ---------------- operaciones no CRUD ----------------

    @Override
    public synchronized Optional<Adoptante> buscarPorEmail(String email) throws ProtectoraException {
        Validaciones.requerirTexto(email, "El email");
        for (Adoptante a : leer()) {
            if (email.equalsIgnoreCase(a.getEmail())) {
                return Optional.of(a);
            }
        }
        return Optional.empty();
    }
}