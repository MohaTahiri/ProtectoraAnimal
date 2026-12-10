package excepciones;

/**
 * Se lanza cuando se busca, actualiza o elimina un objeto cuyo ID no existe.
 * Hereda de ProtectoraException, así que quien solo quiera tratar
 * "cualquier error de datos" puede capturar la clase padre.
 */
public class EntidadNoEncontradaException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public EntidadNoEncontradaException(String mensaje) {
        super(mensaje);
    }

    /** Para traducir un error técnico (p. ej. una SQLException) sin perder la causa. */
    public EntidadNoEncontradaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
