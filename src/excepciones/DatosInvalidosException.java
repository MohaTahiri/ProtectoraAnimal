package excepciones;

/** Se lanza cuando los datos recibidos por el DAO no son válidos (por ejemplo, un ID repetido). */
public class DatosInvalidosException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public DatosInvalidosException(String mensaje) {
        super(mensaje);
    }
}
