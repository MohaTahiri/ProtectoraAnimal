package excepciones;

/**
 * Se intenta actualizar, eliminar o usar en una operación una entidad que no existe.
 *
 * Importante: las BÚSQUEDAS (buscarPorId, buscarPorEmail) no la lanzan; devuelven
 * Optional.empty(), porque no encontrar algo al buscar es un resultado normal.
 */
public class EntidadNoEncontradaException extends ProtectoraException {

    private static final long serialVersionUID = 1L;

    public EntidadNoEncontradaException(String mensaje) {
        super(mensaje);
    }

    public EntidadNoEncontradaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}