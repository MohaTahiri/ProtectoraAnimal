package dao.jdbc;

import excepciones.AlmacenamientoException;
import excepciones.DatosInvalidosException;
import excepciones.EntidadDuplicadaException;
import excepciones.EntidadNoEncontradaException;
import excepciones.OperacionNoPermitidaException;
import excepciones.ProtectoraException;

import java.sql.SQLException;

/**
 * Traduce las SQLException a las excepciones propias de la aplicación. Es el
 * ÚNICO lugar donde se mira el código de error de la base de datos, y se hace con
 * el SQLState (estándar y común a todos los SGBD) y no con la clase de la
 * excepción: pgJDBC lanza siempre PSQLException, nunca las subclases de JDBC.
 *
 * La SQLException original viaja como causa de la excepción devuelta.
 */
final class ErroresSql {

    // Estados SQL estándar de PostgreSQL
    static final String CLAVE_DUPLICADA = "23505";
    static final String CLAVE_AJENA = "23503";
    private static final String NO_NULO = "23502";
    private static final String CHECK = "23514";
    private static final String CLASE_DATOS_INCORRECTOS = "22";

    // Estados propios, lanzados con RAISE EXCEPTION en registrar_adopcion (ver sql/)
    private static final String ANIMAL_NO_EXISTE = "PR001";
    private static final String ADOPTANTE_NO_EXISTE = "PR002";
    private static final String ANIMAL_NO_DISPONIBLE = "PR003";

    private ErroresSql() {
    }

    /**
     * @param contexto qué se estaba haciendo ("crear el animal A1"), para el mensaje
     */
    static ProtectoraException traducir(SQLException e, String contexto) {
        String estado = e.getSQLState() == null ? "" : e.getSQLState();
        String mensaje = "No se pudo " + contexto;
        switch (estado) {
            case CLAVE_DUPLICADA:
                return new EntidadDuplicadaException(mensaje + ": ya existe (id o email repetido)", e);
            case CLAVE_AJENA:
                return new DatosInvalidosException(mensaje + ": referencia a un dato que no existe", e);
            case NO_NULO:
            case CHECK:
                return new DatosInvalidosException(mensaje + ": datos no válidos", e);
            case ANIMAL_NO_EXISTE:
            case ADOPTANTE_NO_EXISTE:
                return new EntidadNoEncontradaException(mensaje + ": " + limpiar(e), e);
            case ANIMAL_NO_DISPONIBLE:
                return new OperacionNoPermitidaException(mensaje + ": " + limpiar(e), e);
            default:
                if (estado.startsWith(CLASE_DATOS_INCORRECTOS)) { // 22xxx: dato demasiado largo, etc.
                    return new DatosInvalidosException(mensaje + ": datos no válidos", e);
                }
                // 08xxx (conexión), 57xxx, pool agotado, tabla inexistente...: fallo técnico
                return new AlmacenamientoException(mensaje + ": error de base de datos", e);
        }
    }

    /** Primera línea del mensaje del servidor, sin el prefijo "ERROR: ". */
    private static String limpiar(SQLException e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        int salto = m.indexOf('\n');
        if (salto >= 0) {
            m = m.substring(0, salto);
        }
        return m.startsWith("ERROR: ") ? m.substring("ERROR: ".length()) : m;
    }
}