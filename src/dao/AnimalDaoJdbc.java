package dao;

import excepciones.DatosInvalidosException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;
import modelo.TipoRegistro;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de AnimalDao que trabaja con PostgreSQL mediante JDBC (Tema 5).
 * Pide las conexiones al pool (GestorConexiones) y usa siempre
 * PreparedStatement para evitar la inyección SQL (5.12).
 */
public class AnimalDaoJdbc implements AnimalDao {

    /** Columnas que se leen siempre (nunca SELECT *, 5.9.1). */
    private static final String COLUMNAS =
            "id, nombre, especie, edad, estado_salud, tipo_registro, disponible";

    // =====================================================================
    // Paso de fila a objeto (desfase objeto-relacional, 5.9.1)
    // =====================================================================

    /** Convierte la fila actual del ResultSet en un objeto Animal. */
    private Animal mapear(ResultSet resultado) throws SQLException {
        Animal animal = new Animal();
        animal.setId(resultado.getInt("id"));
        animal.setNombre(resultado.getString("nombre"));
        // Los enums se guardan como texto: valueOf() lo convierte de nuevo
        animal.setEspecie(Especie.valueOf(resultado.getString("especie")));
        animal.setEdad(resultado.getInt("edad"));

        String estado = resultado.getString("estado_salud");   // puede ser NULL
        if (estado != null) {
            animal.setEstadoSalud(EstadoSalud.valueOf(estado));
        }
        String registro = resultado.getString("tipo_registro"); // puede ser NULL
        if (registro != null) {
            animal.setTipoRegistro(TipoRegistro.valueOf(registro));
        }

        animal.setDisponible(resultado.getBoolean("disponible"));
        return animal;
    }

    /** Recorre el ResultSet y devuelve todos los animales que contiene. */
    private List<Animal> leerLista(ResultSet resultado) throws SQLException {
        List<Animal> lista = new ArrayList<>();
        while (resultado.next()) {
            lista.add(mapear(resultado));
        }
        return lista;
    }

    /** Pasa un enum a texto para guardarlo, respetando el NULL. */
    private String texto(Enum<?> valor) {
        return valor == null ? null : valor.name();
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

        // El ID no se inserta: lo genera PostgreSQL (GENERATED ALWAYS AS IDENTITY)
        String insercion = """
                INSERT INTO animales
                    (nombre, especie, edad, estado_salud, tipo_registro, disponible)
                VALUES (?, ?, ?, ?, ?, ?)""";

        // new String[] {"id"}: columna generada que queremos recuperar (5.13.2)
        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(
                     insercion, new String[] {"id"})) {

            sentencia.setString(1, animal.getNombre());
            sentencia.setString(2, texto(animal.getEspecie()));
            sentencia.setInt(3, animal.getEdad());
            sentencia.setString(4, texto(animal.getEstadoSalud()));
            sentencia.setString(5, texto(animal.getTipoRegistro()));
            sentencia.setBoolean(6, animal.isDisponible());
            sentencia.executeUpdate();

            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                if (claves.next()) {
                    int nuevoId = claves.getInt("id");
                    animal.setId(nuevoId);
                    return nuevoId;
                }
                throw new ProtectoraException("No se obtuvo el ID generado del animal");
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al crear el animal: " + e.getMessage(), e);
        }
    }

    @Override
    public Animal buscarPorId(int id) throws ProtectoraException {
        Comprobaciones.id(id, "del animal");
        String consulta = "SELECT " + COLUMNAS + " FROM animales WHERE id = ?";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {

            sentencia.setInt(1, id);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    return mapear(resultado);
                }
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al buscar el animal " + id, e);
        }
        throw new EntidadNoEncontradaException("No existe un animal con el ID " + id);
    }

    @Override
    public List<Animal> listarTodos() throws ProtectoraException {
        String consulta = "SELECT " + COLUMNAS + " FROM animales ORDER BY id";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultado = sentencia.executeQuery()) {
            return leerLista(resultado);
        } catch (SQLException e) {
            throw new ProtectoraException("Error al listar los animales", e);
        }
    }

    @Override
    public void actualizar(Animal animal) throws ProtectoraException {
        if (animal == null || animal.getId() == 0) {
            throw new DatosInvalidosException("El animal no tiene ID: primero hay que crearlo");
        }

        String actualizacion = """
                UPDATE animales
                SET nombre = ?, especie = ?, edad = ?, estado_salud = ?,
                    tipo_registro = ?, disponible = ?
                WHERE id = ?""";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(actualizacion)) {

            sentencia.setString(1, animal.getNombre());
            sentencia.setString(2, texto(animal.getEspecie()));
            sentencia.setInt(3, animal.getEdad());
            sentencia.setString(4, texto(animal.getEstadoSalud()));
            sentencia.setString(5, texto(animal.getTipoRegistro()));
            sentencia.setBoolean(6, animal.isDisponible());
            sentencia.setInt(7, animal.getId());

            // Que no salte excepción no significa que se haya modificado algo (5.13)
            int filas = sentencia.executeUpdate();
            if (filas == 0) {
                throw new EntidadNoEncontradaException("No existe un animal con el ID " + animal.getId());
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al actualizar el animal " + animal.getId(), e);
        }
    }

    @Override
    public void eliminar(int id) throws ProtectoraException {
        Comprobaciones.id(id, "del animal");
        String borrado = "DELETE FROM animales WHERE id = ?";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(borrado)) {

            sentencia.setInt(1, id);
            int filas = sentencia.executeUpdate();
            if (filas == 0) {
                throw new EntidadNoEncontradaException("No existe un animal con el ID " + id);
            }
        } catch (SQLException e) {
            // Clase 23: violación de integridad, p. ej. el animal tiene adopciones (5.13.3)
            if (e.getSQLState() != null && e.getSQLState().startsWith("23")) {
                throw new DatosInvalidosException(
                        "No se puede borrar el animal " + id + ": tiene adopciones registradas");
            }
            throw new ProtectoraException("Error al eliminar el animal " + id, e);
        }
    }

    // =====================================================================
    // Operaciones no CRUD: ahora filtra el SGBD con WHERE
    // =====================================================================

    @Override
    public List<Animal> buscarPorEspecie(Especie especie) throws ProtectoraException {
        Comprobaciones.noNulo(especie, "La especie");
        String consulta = "SELECT " + COLUMNAS + " FROM animales WHERE especie = ? ORDER BY id";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {

            sentencia.setString(1, texto(especie));
            try (ResultSet resultado = sentencia.executeQuery()) {
                return leerLista(resultado);
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al buscar animales por especie", e);
        }
    }

    @Override
    public List<Animal> listarDisponibles() throws ProtectoraException {
        String consulta = "SELECT " + COLUMNAS + " FROM animales WHERE disponible = TRUE ORDER BY id";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultado = sentencia.executeQuery()) {
            return leerLista(resultado);
        } catch (SQLException e) {
            throw new ProtectoraException("Error al listar los animales disponibles", e);
        }
    }

    @Override
    public List<Animal> buscarPorEstadoSalud(EstadoSalud estado) throws ProtectoraException {
        Comprobaciones.noNulo(estado, "El estado de salud");
        String consulta = "SELECT " + COLUMNAS + " FROM animales WHERE estado_salud = ? ORDER BY id";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {

            sentencia.setString(1, texto(estado));
            try (ResultSet resultado = sentencia.executeQuery()) {
                return leerLista(resultado);
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al buscar animales por estado de salud", e);
        }
    }
}
