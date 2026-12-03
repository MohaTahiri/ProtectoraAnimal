package dao;

/**
 * Comprobaciones de argumentos comunes a todas las implementaciones del DAO.
 * Un argumento incorrecto (null, id vacío...) es un error del PROGRAMADOR que
 * llama, no un fallo del almacén, así que se avisa con IllegalArgumentException
 * (unchecked) y no con una excepción de la aplicación.
 */
public final class Validaciones {

    private Validaciones() {
    }

    public static void requerirNoNulo(Object valor, String nombre) {
        if (valor == null) {
            throw new IllegalArgumentException(nombre + " no puede ser null");
        }
    }

    public static void requerirTexto(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(nombre + " no puede ser null ni estar vacío");
        }
    }
}