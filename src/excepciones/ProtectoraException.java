package excepciones;

/**
 * Raíz de las excepciones de la aplicación. Es una excepción checked y abstracta:
 * nunca se lanza directamente, siempre una de sus subclases, que indican QUÉ ha
 * pasado:
 *
 *   ProtectoraException
 *     |- DatosInvalidosException        los datos no cumplen las reglas
 *     |- EntidadNoEncontradaException   el objeto a modificar/borrar no existe
 *     |- EntidadDuplicadaException      ya existe (id o email repetido)
 *     |- OperacionNoPermitidaException  la regla de negocio no lo permite
 *     |- AlmacenamientoException        fallo técnico del medio de almacenamiento
 *
 * Quien usa un DAO puede capturar la raíz (cualquier fallo) o una subclase
 * concreta (para reaccionar de forma distinta). Ninguna de ellas menciona
 * ficheros, JSON, SQL ni conexiones: así la interfaz DAO no depende del medio.
 * Las excepciones técnicas (IOException, SQLException...) viajan SIEMPRE como
 * "causa" (getCause()) para no perder la traza original.
 */
public abstract class ProtectoraException extends Exception {

    private static final long serialVersionUID = 1L;

    protected ProtectoraException(String mensaje) {
        super(mensaje);
    }

    protected ProtectoraException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}