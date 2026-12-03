package excepciones;

/**
 * La operación es válida en sí misma pero una regla de la aplicación la impide:
 * adoptar un animal que no está disponible, o borrar un animal/adoptante que
 * tiene adopciones registradas.
 */
public class OperacionNoPermitidaException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public OperacionNoPermitidaException(String mensaje) {
        super(mensaje);
    }

    public OperacionNoPermitidaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}