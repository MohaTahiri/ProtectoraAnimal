package excepciones;

/** Se lanza cuando se busca, actualiza o elimina un objeto cuyo ID no existe. */
public class EntidadNoEncontradaException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public EntidadNoEncontradaException(String mensaje) {
        super(mensaje);
    }
}
