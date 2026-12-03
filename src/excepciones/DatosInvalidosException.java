package excepciones;

/**
 * Los datos entregados al DAO son válidos como objeto Java pero el almacén los
 * rechaza: por ejemplo, una adopción que apunta a un animal que no existe, o un
 * valor que no cumple una restricción de la base de datos.
 *
 * (Un argumento null o un objeto mal construido NO es esto: es un error del
 * programador y se avisa con IllegalArgumentException.)
 */
public class DatosInvalidosException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public DatosInvalidosException(String mensaje) {
        super(mensaje);
    }

    public DatosInvalidosException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}