package aplicacion;

import dao.AdopcionDao;
import dao.AdopcionDaoJson;
import dao.AdoptanteDao;
import dao.AdoptanteDaoJson;
import dao.AnimalDao;
import dao.AnimalDaoJson;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Adopcion;
import modelo.Adoptante;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;
import modelo.TipoRegistro;
import servicio.SistemaFicheros;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Demostración de la práctica:
 *  - DAO con CRUD y operaciones propias, guardando en ficheros JSON con JSON-B.
 *  - Operaciones de sistema de ficheros (java.nio.file) fuera del DAO.
 */
public class Main {

    public static void main(String[] args) {




        Path datos = Path.of("datos");

        // Se declaran con el tipo de la interfaz: el Main no sabe que por debajo hay JSON
        AnimalDao animales = new AnimalDaoJson(datos);
        AdoptanteDao adoptantes = new AdoptanteDaoJson(datos);
        AdopcionDao adopciones = new AdopcionDaoJson(datos);

        try {
            // Partimos siempre de datos limpios para que la demo se pueda repetir
            for (Animal a : animales.listarTodos()) {
                animales.eliminar(a.getId());
            }
            for (Adoptante a : adoptantes.listarTodos()) {
                adoptantes.eliminar(a.getId());
            }
            for (Adopcion a : adopciones.listarTodos()) {
                adopciones.eliminar(a.getId());
            }

            System.out.println("=== CREATE ===");
            animales.crear(new Animal("A1", "Toby", Especie.PERRO, 3,
                    EstadoSalud.SANO, TipoRegistro.RESCATADO, true));
            animales.crear(new Animal("A2", "Misi", Especie.GATO, 2,
                    EstadoSalud.EN_TRATAMIENTO, TipoRegistro.ENTREGADO_POR_DUENO, true));
            animales.crear(new Animal("A3", "Luna", Especie.PERRO, 5,
                    EstadoSalud.SANO, TipoRegistro.NACIDO_EN_PROTECTORA, false));

            adoptantes.crear(new Adoptante("P1", "Ana Pérez", "ana@correo.com", "600111222"));
            adoptantes.crear(new Adoptante("P2", "Luis Gómez", "luis@correo.com", "600333444"));

            adopciones.crear(new Adopcion("D1", "A1", "P1", LocalDate.of(2026, 10, 26), "Primera adopción"));
            adopciones.crear(new Adopcion("D2", "A3", "P1", LocalDate.of(2026, 10, 27), "Segunda adopción"));

            for (Animal a : animales.listarTodos()) {
                System.out.println(a);
            }

            System.out.println("\n=== READ ===");
            System.out.println(animales.buscarPorId("A1"));
            System.out.println(adopciones.buscarPorId("D1"));

            System.out.println("\n=== UPDATE ===");
            Animal misi = animales.buscarPorId("A2");
            misi.setEstadoSalud(EstadoSalud.SANO);
            animales.actualizar(misi);
            System.out.println("Actualizado: " + animales.buscarPorId("A2"));

            System.out.println("\n=== OPERACIONES NO CRUD ===");
            System.out.println("Perros: " + animales.buscarPorEspecie(Especie.PERRO).size());
            System.out.println("Disponibles: " + animales.listarDisponibles().size());
            System.out.println("Sanos: " + animales.buscarPorEstadoSalud(EstadoSalud.SANO).size());
            System.out.println("Por email: " + adoptantes.buscarPorEmail("LUIS@correo.com"));
            System.out.println("Adopciones de P1: " + adopciones.listarPorAdoptante("P1").size());
            System.out.println("Adopciones de A1: " + adopciones.listarPorAnimal("A1").size());

            System.out.println("\n=== DELETE ===");
            animales.eliminar("A2");
            System.out.println("Animales restantes: " + animales.listarTodos().size());

            System.out.println("\n=== ERRORES CONTROLADOS ===");
            // Buscar algo que no existe: el DAO lanza EntidadNoEncontradaException
            try {
                animales.buscarPorId("A99");
            } catch (EntidadNoEncontradaException e) {
                System.out.println("Capturado: " + e.getMessage());
            }
            // Crear un ID repetido: el DAO lanza DatosInvalidosException
            try {
                animales.crear(new Animal("A1", "Otro", Especie.GATO, 1,
                        EstadoSalud.SANO, TipoRegistro.OTRO, true));
            } catch (ProtectoraException e) {
                System.out.println("Capturado: " + e.getMessage());
            }
            // Dato no válido en el Java Bean: el setter lanza IllegalArgumentException (unchecked)
            try {
                new Animal("A4", "Rex", Especie.PERRO, -3,
                        EstadoSalud.SANO, TipoRegistro.OTRO, true);
            } catch (IllegalArgumentException e) {
                System.out.println("Capturado: " + e.getMessage());
            }

            // ---- Operaciones de sistema de ficheros (fuera del DAO) ----
            System.out.println("\n=== SISTEMA DE FICHEROS ===");
            System.out.println("Contenido de " + datos + ":");
            SistemaFicheros.listarDirectorio(datos);

            Path movido = SistemaFicheros.moverFichero(datos.resolve("adopciones.json"), Path.of("archivo"));
            System.out.println("Fichero movido a: " + movido);

            // Nombre con fecha y hora para que no choque si se ejecuta varias veces
            String sufijo = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path renombrado = SistemaFicheros.renombrarDirectorio(Path.of("archivo"), "archivo_" + sufijo);
            System.out.println("Directorio renombrado a: " + renombrado);

        } catch (ProtectoraException | IOException e) {
            System.err.println("Error: " + e.getMessage());
            // Mostramos la causa original que se envolvió (Tema 3, 3.4.2)
            if (e.getCause() != null) {
                System.err.println("Causa: " + e.getCause());
            }
        }
    }
}
