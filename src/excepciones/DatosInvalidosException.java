package excepciones;

/**
 * Se lanza cuando los datos recibidos por el DAO no son válidos (por ejemplo, un email repetido o un ID negativo).
 * Hereda de ProtectoraException, así que quien solo quiera tratar
 * "cualquier error de datos" puede capturar la clase padre.
 */
public class DatosInvalidosException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public DatosInvalidosException(String mensaje) {
        super(mensaje);
    }

    /** Para traducir un error técnico (p. ej. una SQLException) sin perder la causa. */
    public DatosInvalidosException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
