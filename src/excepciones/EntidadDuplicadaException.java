package excepciones;

/** Se intenta guardar una entidad cuyo identificador (o email, en Adoptante) ya existe. */
public class EntidadDuplicadaException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public EntidadDuplicadaException(String mensaje) {
        super(mensaje);
    }

    public EntidadDuplicadaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}