package dao;

import excepciones.AlmacenamientoException;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Lectura y escritura de ficheros JSON compartida por los tres DAO JSON.
 * Es el ÚNICO sitio donde aparecen IOException y JsonbException, y ambas se
 * convierten aquí en AlmacenamientoException (con la causa original).
 */
public final class AlmacenamientoJson {

    /**
     * Jsonb es costoso de crear y se puede compartir entre hilos, así que hay uno
     * solo para toda la aplicación (no uno por DAO como antes). Con formato legible.
     */
    private static final Jsonb JSONB = JsonbBuilder.create(new JsonbConfig().withFormatting(true));

    private AlmacenamientoJson() {
    }

    /**
     * Unmarshalling: JSON -> objetos.
     * @return el contenido, o null si el fichero no existe o está vacío
     */
    public static <T> T leer(Path archivo, Type tipo) throws AlmacenamientoException {
        try {
            if (!Files.exists(archivo) || Files.size(archivo) == 0) {
                return null;
            }
            // try-with-resources: el lector se cierra siempre, aunque falle la lectura
            try (BufferedReader lector = Files.newBufferedReader(archivo)) {
                return JSONB.fromJson(lector, tipo);
            }
        } catch (IOException | JsonbException e) {
            throw new AlmacenamientoException("No se pudo leer " + archivo, e);
        }
    }

    /**
     * Marshalling: objetos -> JSON. Se escribe primero en un fichero temporal y
     * después se sustituye el original, para que un fallo a mitad de escritura
     * no deje el fichero de datos truncado o corrupto.
     */
    public static void guardar(Path archivo, Object datos) throws AlmacenamientoException {
        Path temporal = archivo.resolveSibling(archivo.getFileName() + ".tmp");
        try {
            Path carpeta = archivo.toAbsolutePath().getParent();
            if (carpeta != null) {
                Files.createDirectories(carpeta);
            }
            try (BufferedWriter escritor = Files.newBufferedWriter(temporal)) {
                JSONB.toJson(datos, escritor);
            }
            Files.move(temporal, archivo, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | JsonbException e) {
            try {
                Files.deleteIfExists(temporal);
            } catch (IOException ignorada) {
                // limpieza "de mejor esfuerzo": el error importante es el original
                e.addSuppressed(ignorada);
            }
            throw new AlmacenamientoException("No se pudo guardar " + archivo, e);
        }
    }
}