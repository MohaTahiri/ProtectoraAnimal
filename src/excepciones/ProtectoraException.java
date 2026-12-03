package excepciones;

/**
 * Excepción checked propia de la aplicación (Tema 3, 3.4.2, opción 5).
 * Sirve para envolver los errores técnicos (IOException, JsonbException...)
 * y que quien usa el DAO no dependa de la tecnología que hay por debajo.
 * Siempre se pasa la excepción original como causa para no perder la traza.
 */
public class ProtectoraException extends Exception {

    private static final long serialVersionUID = 1L;

    public ProtectoraException(String mensaje) {
        super(mensaje);
    }

    public ProtectoraException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
