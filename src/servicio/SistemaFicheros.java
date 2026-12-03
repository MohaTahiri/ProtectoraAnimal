package servicio;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

/**
 * Operaciones sobre ficheros y directorios con la API java.nio.file
 * (Tema 3, apartado 3.3). No forman parte de la interfaz DAO.
 *
 * Las excepciones de java.nio.file son checked (IOException y sus hijas),
 * así que aquí se propagan con throws (Tema 3, 3.4.2, opción 3) para que
 * decida quien llama.
 */
public class SistemaFicheros {

    private SistemaFicheros() {
    }

    /**
     * Muestra el contenido de un directorio (Tema 3, Ejercicio 3.1.1).
     */
    public static void listarDirectorio(Path directorio) throws IOException {
        if (!Files.isDirectory(directorio)) {
            throw new NoSuchFileException("No es un directorio: " + directorio);
        }
        // Files.list devuelve un stream que hay que cerrar: try-with-resources
        try (Stream<Path> contenido = Files.list(directorio)) {
            contenido.forEach(p -> System.out.println("  " + p.getFileName()));
        }
    }

    /**
     * Mueve un fichero a otro directorio (lo crea si no existe),
     * conservando el nombre del fichero.
     *
     * @return la nueva ruta del fichero
     */
    public static Path moverFichero(Path fichero, Path directorioDestino) throws IOException {
        if (!Files.isRegularFile(fichero)) {
            throw new NoSuchFileException("No existe el fichero: " + fichero);
        }
        Files.createDirectories(directorioDestino);
        return Files.move(fichero, directorioDestino.resolve(fichero.getFileName()),
                StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Renombra un directorio (por ejemplo "archivo" -> "archivo_2026").
     *
     * @return la nueva ruta del directorio
     */
    public static Path renombrarDirectorio(Path directorio, String nuevoNombre) throws IOException {
        if (!Files.isDirectory(directorio)) {
            throw new NoSuchFileException("No existe el directorio: " + directorio);
        }
        if (nuevoNombre == null || nuevoNombre.isBlank()) {
            throw new IllegalArgumentException("El nuevo nombre no puede estar vacío");
        }
        Path destino = directorio.resolveSibling(nuevoNombre);
        if (Files.exists(destino)) {
            throw new FileAlreadyExistsException("Ya existe: " + destino);
        }
        return Files.move(directorio, destino);
    }
}
