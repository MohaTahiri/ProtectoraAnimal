package dao;

import excepciones.DatosInvalidosException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Adoptante;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de AdoptanteDao que trabaja con PostgreSQL mediante JDBC (Tema 5).
 * Pide las conexiones al pool (GestorConexiones) y usa siempre
 * PreparedStatement para evitar la inyección SQL (5.12).
 */
public class AdoptanteDaoJdbc implements AdoptanteDao {

    /** Columnas que se leen siempre (nunca SELECT *, 5.9.1). */
    private static final String COLUMNAS = "id, nombre, email, telefono";

    // =====================================================================
    // Paso de fila a objeto (desfase objeto-relacional, 5.9.1)
    // =====================================================================

    /** Convierte la fila actual del ResultSet en un objeto Adoptante. */
    private Adoptante mapear(ResultSet resultado) throws SQLException {
        Adoptante adoptante = new Adoptante();
        adoptante.setId(resultado.getInt("id"));
        adoptante.setNombre(resultado.getString("nombre"));
        adoptante.setEmail(resultado.getString("email"));
        adoptante.setTelefono(resultado.getString("telefono"));
        return adoptante;
    }

    /** Comprueba si el error es una clave duplicada (SQLState 23505, 5.10). */
    private boolean esDuplicado(SQLException e) {
        return "23505".equals(e.getSQLState());
    }

    // =====================================================================
    // CRUD
    // =====================================================================

    @Override
    public int crear(Adoptante adoptante) throws ProtectoraException {
        if (adoptante == null) {
            throw new DatosInvalidosException("El adoptante es obligatorio");
        }
        if (adoptante.getId() != 0) {
            throw new DatosInvalidosException("El adoptante ya tiene ID (" + adoptante.getId() + "): usa actualizar()");
        }

        String insercion = """
                INSERT INTO adoptantes (nombre, email, telefono)
                VALUES (?, ?, ?)""";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(
                     insercion, new String[] {"id"})) {

            sentencia.setString(1, adoptante.getNombre());
            sentencia.setString(2, adoptante.getEmail());
            sentencia.setString(3, adoptante.getTelefono());
            sentencia.executeUpdate();

            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                if (claves.next()) {
                    int nuevoId = claves.getInt("id");
                    adoptante.setId(nuevoId);
                    return nuevoId;
                }
                throw new ProtectoraException("No se obtuvo el ID generado del adoptante");
            }
        } catch (SQLException e) {
            // El email es UNIQUE en la tabla: si se repite, PostgreSQL da 23505
            if (esDuplicado(e)) {
                throw new DatosInvalidosException("Ya existe un adoptante con el email " + adoptante.getEmail());
            }
            throw new ProtectoraException("Error al crear el adoptante: " + e.getMessage(), e);
        }
    }

    @Override
    public Adoptante buscarPorId(int id) throws ProtectoraException {
        Comprobaciones.id(id, "del adoptante");
        String consulta = "SELECT " + COLUMNAS + " FROM adoptantes WHERE id = ?";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {

            sentencia.setInt(1, id);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    return mapear(resultado);
                }
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al buscar el adoptante " + id, e);
        }
        throw new EntidadNoEncontradaException("No existe un adoptante con el ID " + id);
    }

    @Override
    public List<Adoptante> listarTodos() throws ProtectoraException {
        String consulta = "SELECT " + COLUMNAS + " FROM adoptantes ORDER BY id";
        List<Adoptante> lista = new ArrayList<>();

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultado = sentencia.executeQuery()) {
            while (resultado.next()) {
                lista.add(mapear(resultado));
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al listar los adoptantes", e);
        }
        return lista;
    }

    @Override
    public void actualizar(Adoptante adoptante) throws ProtectoraException {
        if (adoptante == null || adoptante.getId() == 0) {
            throw new DatosInvalidosException("El adoptante no tiene ID: primero hay que crearlo");
        }

        String actualizacion = """
                UPDATE adoptantes
                SET nombre = ?, email = ?, telefono = ?
                WHERE id = ?""";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(actualizacion)) {

            sentencia.setString(1, adoptante.getNombre());
            sentencia.setString(2, adoptante.getEmail());
            sentencia.setString(3, adoptante.getTelefono());
            sentencia.setInt(4, adoptante.getId());

            int filas = sentencia.executeUpdate();
            if (filas == 0) {
                throw new EntidadNoEncontradaException("No existe un adoptante con el ID " + adoptante.getId());
            }
        } catch (SQLException e) {
            if (esDuplicado(e)) {
                throw new DatosInvalidosException("Ya existe otro adoptante con el email " + adoptante.getEmail());
            }
            throw new ProtectoraException("Error al actualizar el adoptante " + adoptante.getId(), e);
        }
    }

    @Override
    public void eliminar(int id) throws ProtectoraException {
        Comprobaciones.id(id, "del adoptante");
        String borrado = "DELETE FROM adoptantes WHERE id = ?";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(borrado)) {

            sentencia.setInt(1, id);
            int filas = sentencia.executeUpdate();
            if (filas == 0) {
                throw new EntidadNoEncontradaException("No existe un adoptante con el ID " + id);
            }
        } catch (SQLException e) {
            // Clase 23: violación de integridad, el adoptante tiene adopciones (5.13.3)
            if (e.getSQLState() != null && e.getSQLState().startsWith("23")) {
                throw new DatosInvalidosException(
                        "No se puede borrar el adoptante " + id + ": tiene adopciones registradas");
            }
            throw new ProtectoraException("Error al eliminar el adoptante " + id, e);
        }
    }

    // =====================================================================
    // Operaciones no CRUD
    // =====================================================================

    @Override
    public Adoptante buscarPorEmail(String email) throws ProtectoraException {
        if (email == null || email.isBlank()) {
            throw new DatosInvalidosException("El email no puede estar vacío");
        }

        // LOWER() en los dos lados para no distinguir mayúsculas
        String consulta = "SELECT " + COLUMNAS + " FROM adoptantes WHERE LOWER(email) = LOWER(?)";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {

            sentencia.setString(1, email);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    return mapear(resultado);
                }
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al buscar el adoptante por email", e);
        }
        throw new EntidadNoEncontradaException("No existe ningún adoptante con el email " + email);
    }
}