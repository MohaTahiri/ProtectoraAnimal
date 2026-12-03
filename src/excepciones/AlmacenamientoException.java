package excepciones;

/**
 * Fallo técnico al acceder al medio de almacenamiento, sea el que sea: fichero
 * ilegible o sin permisos, base de datos caída, pool de conexiones agotado...
 *
 * Es la única excepción del DAO que "envuelve" un error técnico. La causa
 * original (IOException, SQLException...) se conserva en getCause(), pero el
 * tipo de esta excepción no depende de ella.
 */
public class AlmacenamientoException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public AlmacenamientoException(String mensaje) {
        super(mensaje);
    }

    public AlmacenamientoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}