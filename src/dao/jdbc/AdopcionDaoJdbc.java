package dao.jdbc;

import dao.AdopcionDao;
import dao.Validaciones;
import excepciones.AlmacenamientoException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Adopcion;

import javax.sql.DataSource;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementación de AdopcionDao con JDBC. Las claves ajenas de la base de datos
 * garantizan que animal y adoptante existen. registrarAdopcion se hace con el
 * procedimiento almacenado registrar_adopcion, invocado con CallableStatement.
 */
public class AdopcionDaoJdbc implements AdopcionDao {

    private static final String COLUMNAS = "id, animal_id, adoptante_id, fecha, observaciones";

    private final DataSource origen;

    public AdopcionDaoJdbc(DataSource origen) {
        Validaciones.requerirNoNulo(origen, "El DataSource");
        this.origen = origen;
    }

    private interface Parametros {
        void asignar(PreparedStatement ps) throws SQLException;
    }

    private static final Parametros SIN_PARAMETROS = ps -> { };

    private List<Adopcion> consultar(String where, Parametros parametros, String contexto)
            throws ProtectoraException {
        String sql = "SELECT " + COLUMNAS + " FROM adopcion " + where + " ORDER BY id";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            parametros.asignar(ps);
            try (ResultSet rs = ps.executeQuery()) {
                List<Adopcion> resultado = new ArrayList<>();
                while (rs.next()) {
                    resultado.add(new Adopcion(rs.getString("id"), rs.getString("animal_id"),
                            rs.getString("adoptante_id"), rs.getDate("fecha").toLocalDate(),
                            rs.getString("observaciones")));
                }
                return resultado;
            }
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, contexto);
        } catch (IllegalArgumentException e) {
            throw new AlmacenamientoException("Datos de adopción corruptos en la base de datos", e);
        }
    }

    private static void comprobar(Adopcion adopcion) {
        Validaciones.requerirNoNulo(adopcion, "La adopción");
        Validaciones.requerirTexto(adopcion.getId(), "El id de la adopción");
        Validaciones.requerirTexto(adopcion.getAnimalId(), "El animal de la adopción");
        Validaciones.requerirTexto(adopcion.getAdoptanteId(), "El adoptante de la adopción");
        Validaciones.requerirNoNulo(adopcion.getFecha(), "La fecha de la adopción");
    }

    // ---------------- CRUD ----------------

    @Override
    public void crear(Adopcion adopcion) throws ProtectoraException {
        comprobar(adopcion);
        String sql = "INSERT INTO adopcion (" + COLUMNAS + ") VALUES (?, ?, ?, ?, ?)";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, adopcion.getId());
            ps.setString(2, adopcion.getAnimalId());
            ps.setString(3, adopcion.getAdoptanteId());
            ps.setDate(4, Date.valueOf(adopcion.getFecha()));
            ps.setString(5, adopcion.getObservaciones());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, "crear la adopción " + adopcion.getId());
        }
    }

    @Override
    public Optional<Adopcion> buscarPorId(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Adopcion> encontradas = consultar("WHERE id = ?", ps -> ps.setString(1, id),
                "buscar la adopción " + id);
        return encontradas.isEmpty() ? Optional.empty() : Optional.of(encontradas.get(0));
    }

    @Override
    public List<Adopcion> listarTodos() throws ProtectoraException {
        return consultar("", SIN_PARAMETROS, "listar las adopciones");
    }

    @Override
    public void actualizar(Adopcion adopcion) throws ProtectoraException {
        comprobar(adopcion);
        String sql = "UPDATE adopcion SET animal_id = ?, adoptante_id = ?, fecha = ?, "
                + "observaciones = ? WHERE id = ?";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, adopcion.getAnimalId());
            ps.setString(2, adopcion.getAdoptanteId());
            ps.setDate(3, Date.valueOf(adopcion.getFecha()));
            ps.setString(4, adopcion.getObservaciones());
            ps.setString(5, adopcion.getId());
            if (ps.executeUpdate() == 0) {
                throw new EntidadNoEncontradaException("No existe una adopción con el id " + adopcion.getId());
            }
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, "actualizar la adopción " + adopcion.getId());
        }
    }

    @Override
    public void eliminar(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement("DELETE FROM adopcion WHERE id = ?")) {
            ps.setString(1, id);
            if (ps.executeUpdate() == 0) {
                throw new EntidadNoEncontradaException("No existe una adopción con el id " + id);
            }
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, "eliminar la adopción " + id);
        }
    }

    // ---------------- operaciones no CRUD ----------------

    @Override
    public List<Adopcion> listarPorAdoptante(String adoptanteId) throws ProtectoraException {
        Validaciones.requerirTexto(adoptanteId, "El id del adoptante");
        return consultar("WHERE adoptante_id = ?", ps -> ps.setString(1, adoptanteId),
                "listar las adopciones del adoptante " + adoptanteId);
    }

    @Override
    public List<Adopcion> listarPorAnimal(String animalId) throws ProtectoraException {
        Validaciones.requerirTexto(animalId, "El id del animal");
        return consultar("WHERE animal_id = ?", ps -> ps.setString(1, animalId),
                "listar las adopciones del animal " + animalId);
    }

    /**
     * Llama a la función registrar_adopcion de la base de datos, que en una sola
     * transacción comprueba el animal y el adoptante, guarda la adopción y marca el
     * animal como no disponible. Sintaxis JDBC de función con valor de retorno:
     * {? = call nombre(?, ...)}; el primer ? es el valor devuelto.
     */
    @Override
    public int registrarAdopcion(Adopcion adopcion) throws ProtectoraException {
        comprobar(adopcion);
        String llamada = "{? = call registrar_adopcion(?, ?, ?, ?, ?)}";
        try (Connection conexion = origen.getConnection();
             CallableStatement cs = conexion.prepareCall(llamada)) {
            cs.registerOutParameter(1, Types.INTEGER);
            cs.setString(2, adopcion.getId());
            cs.setString(3, adopcion.getAnimalId());
            cs.setString(4, adopcion.getAdoptanteId());
            cs.setDate(5, Date.valueOf(adopcion.getFecha()));
            cs.setString(6, adopcion.getObservaciones());
            cs.execute();
            return cs.getInt(1);
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, "registrar la adopción " + adopcion.getId());
        }
    }
}