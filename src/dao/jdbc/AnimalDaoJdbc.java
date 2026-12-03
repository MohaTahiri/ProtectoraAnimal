package dao.jdbc;

import dao.AnimalDao;
import dao.Validaciones;
import excepciones.AlmacenamientoException;
import excepciones.EntidadNoEncontradaException;
import excepciones.OperacionNoPermitidaException;
import excepciones.ProtectoraException;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;
import modelo.TipoRegistro;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementación de AnimalDao sobre una base de datos relacional con JDBC.
 *
 * Todas las operaciones siguen el mismo patrón: pedir una conexión al pool dentro de
 * un try-with-resources (así se devuelve SIEMPRE, también si hay error), usar
 * PreparedStatement (nunca concatenar valores en el SQL) y traducir la SQLException.
 */
public class AnimalDaoJdbc implements AnimalDao {

    private static final String COLUMNAS =
            "id, nombre, especie, edad, estado_salud, tipo_registro, disponible";

    private final DataSource origen;

    public AnimalDaoJdbc(DataSource origen) {
        Validaciones.requerirNoNulo(origen, "El DataSource");
        this.origen = origen;
    }

    /** Asigna los parámetros ? de una sentencia. */
    private interface Parametros {
        void asignar(PreparedStatement ps) throws SQLException;
    }

    private static final Parametros SIN_PARAMETROS = ps -> { };

    /** Ejecuta un SELECT y convierte cada fila en un Animal. */
    private List<Animal> consultar(String where, Parametros parametros, String contexto)
            throws ProtectoraException {
        String sql = "SELECT " + COLUMNAS + " FROM animal " + where + " ORDER BY id";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            parametros.asignar(ps);
            try (ResultSet rs = ps.executeQuery()) {
                List<Animal> resultado = new ArrayList<>();
                while (rs.next()) {
                    resultado.add(mapear(rs));
                }
                return resultado;
            }
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, contexto);
        } catch (IllegalArgumentException e) {
            // Una fila de la base de datos no se puede convertir en un Animal válido
            throw new AlmacenamientoException("Datos de animal corruptos en la base de datos", e);
        }
    }

    private static Animal mapear(ResultSet rs) throws SQLException {
        return new Animal(
                rs.getString("id"),
                rs.getString("nombre"),
                Especie.valueOf(rs.getString("especie")),
                rs.getInt("edad"),
                EstadoSalud.valueOf(rs.getString("estado_salud")),
                TipoRegistro.valueOf(rs.getString("tipo_registro")),
                rs.getBoolean("disponible"));
    }

    private static void asignarAnimal(PreparedStatement ps, Animal a, boolean idAlFinal) throws SQLException {
        int i = 1;
        if (!idAlFinal) {
            ps.setString(i++, a.getId());
        }
        ps.setString(i++, a.getNombre());
        ps.setString(i++, a.getEspecie().name());
        ps.setInt(i++, a.getEdad());
        ps.setString(i++, a.getEstadoSalud().name());
        ps.setString(i++, a.getTipoRegistro().name());
        ps.setBoolean(i++, a.isDisponible());
        if (idAlFinal) {
            ps.setString(i, a.getId());
        }
    }

    private static void comprobar(Animal animal) {
        Validaciones.requerirNoNulo(animal, "El animal");
        Validaciones.requerirTexto(animal.getId(), "El id del animal");
    }

    // ---------------- CRUD ----------------

    @Override
    public void crear(Animal animal) throws ProtectoraException {
        comprobar(animal);
        String sql = "INSERT INTO animal (" + COLUMNAS + ") VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            asignarAnimal(ps, animal, false);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, "crear el animal " + animal.getId());
        }
    }

    @Override
    public Optional<Animal> buscarPorId(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        List<Animal> encontrados = consultar("WHERE id = ?", ps -> ps.setString(1, id),
                "buscar el animal " + id);
        return encontrados.isEmpty() ? Optional.empty() : Optional.of(encontrados.get(0));
    }

    @Override
    public List<Animal> listarTodos() throws ProtectoraException {
        return consultar("", SIN_PARAMETROS, "listar los animales");
    }

    @Override
    public void actualizar(Animal animal) throws ProtectoraException {
        comprobar(animal);
        String sql = "UPDATE animal SET nombre = ?, especie = ?, edad = ?, estado_salud = ?, "
                + "tipo_registro = ?, disponible = ? WHERE id = ?";
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            asignarAnimal(ps, animal, true);
            if (ps.executeUpdate() == 0) {
                throw new EntidadNoEncontradaException("No existe un animal con el id " + animal.getId());
            }
        } catch (SQLException e) {
            throw ErroresSql.traducir(e, "actualizar el animal " + animal.getId());
        }
    }

    @Override
    public void eliminar(String id) throws ProtectoraException {
        Validaciones.requerirTexto(id, "El id");
        try (Connection conexion = origen.getConnection();
             PreparedStatement ps = conexion.prepareStatement("DELETE FROM animal WHERE id = ?")) {
            ps.setString(1, id);
            if (ps.executeUpdate() == 0) {
                throw new EntidadNoEncontradaException("No existe un animal con el id " + id);
            }
        } catch (SQLException e) {
            if (ErroresSql.CLAVE_AJENA.equals(e.getSQLState())) {
                // Al borrar, una clave ajena violada significa "todavía tiene adopciones"
                throw new OperacionNoPermitidaException(
                        "No se puede eliminar el animal " + id + ": tiene adopciones registradas", e);
            }
            throw ErroresSql.traducir(e, "eliminar el animal " + id);
        }
    }

    // ---------------- operaciones no CRUD ----------------

    @Override
    public List<Animal> buscarPorEspecie(Especie especie) throws ProtectoraException {
        Validaciones.requerirNoNulo(especie, "La especie");
        return consultar("WHERE especie = ?", ps -> ps.setString(1, especie.name()),
                "buscar animales por especie");
    }

    @Override
    public List<Animal> listarDisponibles() throws ProtectoraException {
        return consultar("WHERE disponible", SIN_PARAMETROS, "listar los animales disponibles");
    }

    @Override
    public List<Animal> buscarPorEstadoSalud(EstadoSalud estado) throws ProtectoraException {
        Validaciones.requerirNoNulo(estado, "El estado de salud");
        return consultar("WHERE estado_salud = ?", ps -> ps.setString(1, estado.name()),
                "buscar animales por estado de salud");
    }
}