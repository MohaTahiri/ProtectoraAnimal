package dao.jdbc;

import dao.AdoptanteDao;
import dao.Validaciones;
import excepciones.AlmacenamientoException;
import excepciones.EntidadNoEncontradaException;
import excepciones.OperacionNoPermitidaException;
import excepciones.ProtectoraException;
import modelo.Adoptante;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implementación de AdoptanteDao con JDBC. Mismo patrón que AnimalDaoJdbc. */
public class AdoptanteDaoJdbc implements AdoptanteDao {

    private static final String COLUMNAS = "id, nombre, email, telefono";

    private final DataSource origen;

    public AdoptanteDaoJdbc(DataSource origen) {
        Validaciones.requerirNoNulo(origen, "El DataSource");
        this.origen = origen;
    }

    private interface Parametros {
        void asignar(PreparedStatement ps) throws SQLException;
    }

    private static final Parametros SIN_PARAMETROS = ps -> { };

    private List<Adoptante> consultar(String where, Parametros parametros, String contexto)
            throws ProtectoraException {
        String sql = "SELECT " + COLUMNAS + " FROM adoptante " + where + " ORDER BY id";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            parametros.asignar(ps);
            try (ResultSet rs = ps.executeQuery()) {
                List<Adoptante> resultado = new ArrayList<>();
                while (rs.next()) {
                    resultado.add(new Adoptante(rs.getString("id"), rs.getString("nombre"),
                            rs.getString("email"), rs.getString("telefono")));
                }
                return resultado;
            }
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, contexto);
        } catch (IllegalArgumentException e) {
            throw new AlmacenamientoException("Datos de adoptante corruptos en la base de datos", e);
        }
    }

    private static void comprobar(Adoptante adoptante) {
        Validaciones.requerirNoNulo(adoptante, "El adoptante");
        Validaciones.requerirTexto(adoptante.getId(), "El id del adoptante");
        Validaciones.requerirTexto(adoptante.getEmail(), "El email del adoptante");
    }

    // ---------------- CRUD ----------------

    @Override
    public void crear(Adoptante adoptante) throws ProtectoraException {
        comprobar(adoptante);
        String sql = "INSERT INTO adoptante (" + COLUMNAS + ") VALUES (?, ?, ?, ?)";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, adoptante.getId());
            ps.setString(2, adoptante.getNombre());
            ps.setString(3, adoptante.getEmail());
            ps.setString(4, adoptante.getTelefono());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, "crear el adoptante " + adoptante.getId());
        }
    }

    @Override
    public Optional<Adoptante> buscarPorId(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Adoptante> encontrados = consultar("WHERE id = ?", ps -> ps.setString(1, id),
                "buscar el adoptante " + id);
        return encontrados.isEmpty() ? Optional.empty() : Optional.of(encontrados.get(0));
    }

    @Override
    public List<Adoptante> listarTodos() throws ProtectoraException {
        return consultar("", SIN_PARAMETROS, "listar los adoptantes");
    }

    @Override
    public void actualizar(Adoptante adoptante) throws ProtectoraException {
        comprobar(adoptante);
        String sql = "UPDATE adoptante SET nombre = ?, email = ?, telefono = ? WHERE id = ?";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, adoptante.getNombre());
            ps.setString(2, adoptante.getEmail());
            ps.setString(3, adoptante.getTelefono());
            ps.setString(4, adoptante.getId());
            if (ps.executeUpdate() == 0) {
                throw new EntidadNoEncontradaException("No existe un adoptante con el id " + adoptante.getId());
            }
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, "actualizar el adoptante " + adoptante.getId());
        }
    }

    @Override
    public void eliminar(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement("DELETE FROM adoptante WHERE id = ?")) {
            ps.setString(1, id);
            if (ps.executeUpdate() == 0) {
                throw new EntidadNoEncontradaException("No existe un adoptante con el id " + id);
            }
        } catch (SQLException e) {
            if (ErroresSql.CLAVE_AJENA.equals(e.getSQLState())) {
                throw new OperacionNoPermitidaException(
                        "No se puede eliminar el adoptante " + id + ": tiene adopciones registradas", e);
            }
            throw ErroresSql.traducir(e, "eliminar el adoptante " + id);
        }
    }

    // ---------------- operaciones no CRUD ----------------

    @Override
    public Optional<Adoptante> buscarPorEmail(String email) throws ProtectoraException {
        Validaciones.requerirTexto(email, "El email");
        List<Adoptante> encontrados = consultar("WHERE lower(email) = lower(?)",
                ps -> ps.setString(1, email), "buscar el adoptante por email");
        return encontrados.isEmpty() ? Optional.empty() : Optional.of(encontrados.get(0));
    }
}