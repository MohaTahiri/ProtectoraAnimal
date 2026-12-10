package dao;

import excepciones.DatosInvalidosException;

/**
 * Comprobaciones de argumentos comunes a todos los DAO (JSON y JDBC).
 * Se hacen ANTES de tocar el fichero o la base de datos, para no gastar
 * una lectura o una conexión en una petición que ya sabemos que es incorrecta.
 * Es de paquete (sin public): solo la usan las clases del paquete dao.
 */
final class Comprobaciones {

    private Comprobaciones() {
    }

    /** Un ID válido siempre es mayor que 0 (0 significa "todavía no guardado"). */
    static void id(int id, String deQue) throws DatosInvalidosException {
        if (id <= 0) {
            throw new DatosInvalidosException("El ID " + deQue + " debe ser mayor que 0 (recibido: " + id + ")");
        }
    }

    /** Comprueba que un argumento obligatorio no sea null. */
    static void noNulo(Object valor, String nombre) throws DatosInvalidosException {
        if (valor == null) {
            throw new DatosInvalidosException(nombre + " es obligatorio");
        }
    }
}
