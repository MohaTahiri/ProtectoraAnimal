package dao;

import excepciones.DatosInvalidosException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Adopcion;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de AdopcionDao que trabaja con PostgreSQL mediante JDBC (Tema 5).
 * Pide las conexiones al pool (GestorConexiones) y usa siempre
 * PreparedStatement para evitar la inyección SQL (5.12).
 */
public class AdopcionDaoJdbc implements AdopcionDao {

    /** Columnas que se leen siempre (nunca SELECT *, 5.9.1). */
    private static final String COLUMNAS =
            "id, animal_id, adoptante_id, fecha, observaciones";

    // =====================================================================
    // Paso de fila a objeto (desfase objeto-relacional, 5.9.1)
    // =====================================================================

    /** Convierte la fila actual del ResultSet en un objeto Adopcion. */
    private Adopcion mapear(ResultSet resultado) throws SQLException {
        Adopcion adopcion = new Adopcion();
        adopcion.setId(resultado.getInt("id"));
        adopcion.setAnimalId(resultado.getInt("animal_id"));
        adopcion.setAdoptanteId(resultado.getInt("adoptante_id"));
        // DATE -> LocalDate con getObject (tabla 5.2)
        adopcion.setFecha(resultado.getObject("fecha", LocalDate.class));
        adopcion.setObservaciones(resultado.getString("observaciones"));
        return adopcion;
    }

    /** Recorre el ResultSet y devuelve todas las adopciones que contiene. */
    private List<Adopcion> leerLista(ResultSet resultado) throws SQLException {
        List<Adopcion> lista = new ArrayList<>();
        while (resultado.next()) {
            lista.add(mapear(resultado));
        }
        return lista;
    }

    /** Comprueba si el error es una clave ajena que no existe (SQLState 23503, 5.10). */
    private boolean esClaveAjena(SQLException e) {
        return "23503".equals(e.getSQLState());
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

        String insercion = """
                INSERT INTO adopciones (animal_id, adoptante_id, fecha, observaciones)
                VALUES (?, ?, ?, ?)""";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(
                     insercion, new String[] {"id"})) {

            sentencia.setInt(1, adopcion.getAnimalId());
            sentencia.setInt(2, adopcion.getAdoptanteId());
            sentencia.setObject(3, adopcion.getFecha());   // LocalDate (5.13.2)
            sentencia.setString(4, adopcion.getObservaciones());
            sentencia.executeUpdate();

            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                if (claves.next()) {
                    int nuevoId = claves.getInt("id");
                    adopcion.setId(nuevoId);
                    return nuevoId;
                }
                throw new ProtectoraException("No se obtuvo el ID generado de la adopción");
            }
        } catch (SQLException e) {
            // Clave ajena: el animal o el adoptante no existen
            if (esClaveAjena(e)) {
                throw new DatosInvalidosException("No existe el animal " + adopcion.getAnimalId()
                        + " o el adoptante " + adopcion.getAdoptanteId());
            }
            throw new ProtectoraException("Error al crear la adopción: " + e.getMessage(), e);
        }
    }

    @Override
    public Adopcion buscarPorId(int id) throws ProtectoraException {
        Comprobaciones.id(id, "de la adopción");
        String consulta = "SELECT " + COLUMNAS + " FROM adopciones WHERE id = ?";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {

            sentencia.setInt(1, id);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    return mapear(resultado);
                }
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al buscar la adopción " + id, e);
        }
        throw new EntidadNoEncontradaException("No existe una adopción con el ID " + id);
    }

    @Override
    public List<Adopcion> listarTodos() throws ProtectoraException {
        String consulta = "SELECT " + COLUMNAS + " FROM adopciones ORDER BY id";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultado = sentencia.executeQuery()) {
            return leerLista(resultado);
        } catch (SQLException e) {
            throw new ProtectoraException("Error al listar las adopciones", e);
        }
    }

    @Override
    public void actualizar(Adopcion adopcion) throws ProtectoraException {
        if (adopcion == null || adopcion.getId() == 0) {
            throw new DatosInvalidosException("La adopción no tiene ID: primero hay que crearla");
        }

        String actualizacion = """
                UPDATE adopciones
                SET animal_id = ?, adoptante_id = ?, fecha = ?, observaciones = ?
                WHERE id = ?""";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(actualizacion)) {

            sentencia.setInt(1, adopcion.getAnimalId());
            sentencia.setInt(2, adopcion.getAdoptanteId());
            sentencia.setObject(3, adopcion.getFecha());
            sentencia.setString(4, adopcion.getObservaciones());
            sentencia.setInt(5, adopcion.getId());

            int filas = sentencia.executeUpdate();
            if (filas == 0) {
                throw new EntidadNoEncontradaException("No existe una adopción con el ID " + adopcion.getId());
            }
        } catch (SQLException e) {
            if (esClaveAjena(e)) {
                throw new DatosInvalidosException("No existe el animal " + adopcion.getAnimalId()
                        + " o el adoptante " + adopcion.getAdoptanteId());
            }
            throw new ProtectoraException("Error al actualizar la adopción " + adopcion.getId(), e);
        }
    }

    @Override
    public void eliminar(int id) throws ProtectoraException {
        Comprobaciones.id(id, "de la adopción");
        String borrado = "DELETE FROM adopciones WHERE id = ?";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(borrado)) {

            sentencia.setInt(1, id);
            int filas = sentencia.executeUpdate();
            if (filas == 0) {
                throw new EntidadNoEncontradaException("No existe una adopción con el ID " + id);
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al eliminar la adopción " + id, e);
        }
    }

    // =====================================================================
    // Operaciones no CRUD: ahora filtra el SGBD con WHERE
    // =====================================================================

    @Override
    public List<Adopcion> listarPorAdoptante(int adoptanteId) throws ProtectoraException {
        Comprobaciones.id(adoptanteId, "del adoptante");
        String consulta = "SELECT " + COLUMNAS + " FROM adopciones WHERE adoptante_id = ? ORDER BY fecha";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {

            sentencia.setInt(1, adoptanteId);
            try (ResultSet resultado = sentencia.executeQuery()) {
                return leerLista(resultado);
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al listar las adopciones del adoptante " + adoptanteId, e);
        }
    }

    @Override
    public List<Adopcion> listarPorAnimal(int animalId) throws ProtectoraException {
        Comprobaciones.id(animalId, "del animal");
        String consulta = "SELECT " + COLUMNAS + " FROM adopciones WHERE animal_id = ? ORDER BY fecha";

        try (Connection conexion = GestorConexiones.getConexion();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {

            sentencia.setInt(1, animalId);
            try (ResultSet resultado = sentencia.executeQuery()) {
                return leerLista(resultado);
            }
        } catch (SQLException e) {
            throw new ProtectoraException("Error al listar las adopciones del animal " + animalId, e);
        }
    }

    // =====================================================================
    // Transacción (Tema 5, 5.16)
    // =====================================================================

    /**
     * Registra una adopción en una única transacción:
     *  1. Comprueba que el animal existe y está disponible.
     *  2. Inserta la adopción.
     *  3. Marca el animal como no disponible.
     * Si algo falla, rollback(): no queda guardado nada.
     */
    @Override
    public int registrarAdopcion(Adopcion adopcion) throws ProtectoraException {
        if (adopcion == null) {
            throw new DatosInvalidosException("La adopción es obligatoria");
        }
        Comprobaciones.id(adopcion.getAnimalId(), "del animal");
        Comprobaciones.id(adopcion.getAdoptanteId(), "del adoptante");

        try (Connection conexion = GestorConexiones.getConexion()) {
            // Desactivamos el autocommit: a partir de aquí controlamos la transacción
            conexion.setAutoCommit(false);
            try {
                // 1. Comprobar el animal (con la MISMA conexión)
                comprobarDisponible(conexion, adopcion.getAnimalId());

                // 2. Insertar la adopción
                int nuevoId = insertarAdopcion(conexion, adopcion);

                // 3. Marcar el animal como no disponible
                marcarNoDisponible(conexion, adopcion.getAnimalId());

                // Todo ha ido bien: confirmamos
                conexion.commit();
                adopcion.setId(nuevoId);
                return nuevoId;

            } catch (SQLException e) {
                // Algo ha fallado en la BD: deshacemos TODO
                conexion.rollback();
                if (esClaveAjena(e)) {
                    throw new DatosInvalidosException("No existe el adoptante " + adopcion.getAdoptanteId());
                }
                throw new ProtectoraException("Error en la transacción, se ha deshecho: " + e.getMessage(), e);

            } catch (ProtectoraException e) {
                // Error de negocio (animal no existe o no disponible): también deshacemos
                conexion.rollback();
                throw e;

            } finally {
                // Dejamos la conexión como estaba antes de devolverla al pool
                conexion.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new ProtectoraException("No se pudo acceder a la base de datos", e);
        }
    }

    // Métodos auxiliares: RECIBEN la conexión para formar parte de la
    // transacción y NO la cierran (la cierra quien la abrió, 5.6 y 5.16)

    private void comprobarDisponible(Connection conexion, int animalId)
            throws SQLException, ProtectoraException {
        String consulta = "SELECT disponible FROM animales WHERE id = ?";
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setInt(1, animalId);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (!resultado.next()) {
                    throw new EntidadNoEncontradaException("No existe un animal con el ID " + animalId);
                }
                if (!resultado.getBoolean("disponible")) {
                    throw new DatosInvalidosException("El animal " + animalId + " no está disponible");
                }
            }
        }
    }

    private int insertarAdopcion(Connection conexion, Adopcion adopcion) throws SQLException {
        String insercion = """
                INSERT INTO adopciones (animal_id, adoptante_id, fecha, observaciones)
                VALUES (?, ?, ?, ?)""";
        try (PreparedStatement sentencia = conexion.prepareStatement(
                insercion, new String[] {"id"})) {
            sentencia.setInt(1, adopcion.getAnimalId());
            sentencia.setInt(2, adopcion.getAdoptanteId());
            sentencia.setObject(3, adopcion.getFecha());
            sentencia.setString(4, adopcion.getObservaciones());
            sentencia.executeUpdate();

            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getInt("id");
                }
                throw new SQLException("No se obtuvo el ID generado de la adopción");
            }
        }
    }

    private void marcarNoDisponible(Connection conexion, int animalId) throws SQLException {
        String actualizacion = "UPDATE animales SET disponible = FALSE WHERE id = ?";
        try (PreparedStatement sentencia = conexion.prepareStatement(actualizacion)) {
            sentencia.setInt(1, animalId);
            sentencia.executeUpdate();
        }
    }

    // =====================================================================
    // Procedimiento almacenado (Tema 5, 5.17)
    // =====================================================================

    /**
     * Llama al procedimiento almacenado contar_adopciones, que devuelve el
     * resultado en un parámetro INOUT (5.17.1.3).
     * Si el adoptante no existe, el procedimiento lanza el estado SQL P0002
     * y aquí se traduce a EntidadNoEncontradaException.
     * En PostgreSQL los procedimientos se llaman con CALL, SIN llaves (5.17.1).
     */
    @Override
    public int contarAdopciones(int adoptanteId) throws ProtectoraException {
        Comprobaciones.id(adoptanteId, "del adoptante");
        try (Connection conexion = GestorConexiones.getConexion();
             CallableStatement sentencia = conexion.prepareCall("CALL contar_adopciones(?, ?)")) {

            sentencia.setInt(1, adoptanteId);                  // parámetro IN
            sentencia.setInt(2, 0);                            // INOUT: valor de entrada
            sentencia.registerOutParameter(2, Types.INTEGER);  // INOUT: y de salida
            sentencia.execute();

            return sentencia.getInt(2);
        } catch (SQLException e) {
            // Error lanzado por el propio procedimiento con RAISE EXCEPTION (P0002)
            if ("P0002".equals(e.getSQLState())) {
                throw new EntidadNoEncontradaException("No existe un adoptante con el ID " + adoptanteId, e);
            }
            throw new ProtectoraException("Error al ejecutar el procedimiento contar_adopciones", e);
        }
    }
}