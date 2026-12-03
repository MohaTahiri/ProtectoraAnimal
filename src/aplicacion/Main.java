package aplicacion;

import dao.AdopcionDao;
import dao.AdoptanteDao;
import dao.AnimalDao;
import dao.FabricaDao;
import dao.jdbc.FabricaDaoJdbc;
import dao.FabricaDaoJson;
import excepciones.EntidadDuplicadaException;
import excepciones.OperacionNoPermitidaException;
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
 * Demostración de la aplicación. Se puede ejecutar con cualquiera de las dos
 * implementaciones del DAO pasando un argumento:
 *
 *   json  (por defecto)  -> ficheros JSON en la carpeta "datos"
 *   jdbc                 -> base de datos PostgreSQL (ver config/bd.properties)
 *
 * El método demostrar() no sabe cuál se está usando: solo trabaja con las interfaces.
 */
public class Main {

    private static final Path DATOS = Path.of("datos");
    private static final Path CONFIGURACION_BD = Path.of("config", "bd.properties");

    public static void main(String[] args) {
        String modo = args.length > 0 ? args[0].toLowerCase() : "json";

        // ÚNICO sitio que cambia según el almacenamiento elegido
        try (FabricaDao fabrica = crearFabrica(modo)) {
            demostrar(fabrica);
            if (modo.equals("json")) {
                demostrarFicheros();
            }
        } catch (ProtectoraException | IOException e) {
            System.err.println("Error: " + e.getMessage());
            if (e.getCause() != null) {
                System.err.println("Causa: " + e.getCause());
            }
            System.exit(1);
        } catch (IllegalArgumentException e) {
            System.err.println("Uso: Main [json|jdbc]  (" + e.getMessage() + ")");
            System.exit(2);
        }
    }

    private static FabricaDao crearFabrica(String modo) throws ProtectoraException {
        switch (modo) {
            case "json":
                return new FabricaDaoJson(DATOS);
            case "jdbc":
                return FabricaDaoJdbc.desdeFichero(CONFIGURACION_BD);
            default:
                throw new IllegalArgumentException("modo desconocido: " + modo);
        }
    }

    private static void demostrar(FabricaDao fabrica) throws ProtectoraException {
        AnimalDao animales = fabrica.animales();
        AdoptanteDao adoptantes = fabrica.adoptantes();
        AdopcionDao adopciones = fabrica.adopciones();

        // Partimos de datos limpios. Las adopciones primero: referencian a las demás.
        for (Adopcion a : adopciones.listarTodos()) {
            adopciones.eliminar(a.getId());
        }
        for (Animal a : animales.listarTodos()) {
            animales.eliminar(a.getId());
        }
        for (Adoptante a : adoptantes.listarTodos()) {
            adoptantes.eliminar(a.getId());
        }

        System.out.println("=== CREATE ===");
        animales.crear(new Animal("A1", "Toby", Especie.PERRO, 3,
                EstadoSalud.SANO, TipoRegistro.RESCATADO, true));
        animales.crear(new Animal("A2", "Misi", Especie.GATO, 2,
                EstadoSalud.EN_TRATAMIENTO, TipoRegistro.ENTREGADO_POR_DUENO, true));
        animales.crear(new Animal("A3", "Luna", Especie.PERRO, 5,
                EstadoSalud.SANO, TipoRegistro.NACIDO_EN_PROTECTORA, true));

        adoptantes.crear(new Adoptante("P1", "Ana Pérez", "ana@correo.com", "600111222"));
        adoptantes.crear(new Adoptante("P2", "Luis Gómez", "luis@correo.com", "600333444"));

        for (Animal a : animales.listarTodos()) {
            System.out.println(a);
        }

        System.out.println("\n=== READ ===");
        System.out.println(animales.buscarPorId("A1").orElseThrow());
        System.out.println("A99 -> " + animales.buscarPorId("A99").map(Animal::toString).orElse("no existe"));

        System.out.println("\n=== UPDATE ===");
        Animal misi = animales.buscarPorId("A2").orElseThrow();
        misi.setEstadoSalud(EstadoSalud.SANO);
        animales.actualizar(misi);
        System.out.println("Actualizado: " + animales.buscarPorId("A2").orElseThrow());

        System.out.println("\n=== REGISTRAR ADOPCIONES (operación atómica) ===");
        int total = adopciones.registrarAdopcion(
                new Adopcion("D1", "A1", "P1", LocalDate.of(2026, 10, 26), "Primera adopción"));
        System.out.println("Ana tiene ahora " + total + " adopción(es)");
        total = adopciones.registrarAdopcion(
                new Adopcion("D2", "A3", "P1", LocalDate.of(2026, 10, 27), "Segunda adopción"));
        System.out.println("Ana tiene ahora " + total + " adopción(es)");
        System.out.println("A1 disponible: " + animales.buscarPorId("A1").orElseThrow().isDisponible());

        System.out.println("\n=== OPERACIONES NO CRUD ===");
        System.out.println("Perros: " + animales.buscarPorEspecie(Especie.PERRO).size());
        System.out.println("Disponibles: " + animales.listarDisponibles().size());
        System.out.println("Sanos: " + animales.buscarPorEstadoSalud(EstadoSalud.SANO).size());
        System.out.println("Por email: " + adoptantes.buscarPorEmail("LUIS@correo.com").orElse(null));
        System.out.println("Adopciones de P1: " + adopciones.listarPorAdoptante("P1").size());
        System.out.println("Adopciones de A1: " + adopciones.listarPorAnimal("A1").size());

        System.out.println("\n=== DELETE ===");
        animales.eliminar("A2");
        System.out.println("Animales restantes: " + animales.listarTodos().size());

        System.out.println("\n=== ERRORES CONTROLADOS ===");
        // Cada tipo de error tiene su excepción y se puede tratar por separado.
        try {
            animales.crear(new Animal("A1", "Otro", Especie.GATO, 1,
                    EstadoSalud.SANO, TipoRegistro.OTRO, true));
        } catch (EntidadDuplicadaException e) {
            System.out.println("Duplicado: " + e.getMessage());
        }
        try {
            adopciones.registrarAdopcion(new Adopcion("D3", "A1", "P2", LocalDate.now(), null));
        } catch (OperacionNoPermitidaException e) {
            System.out.println("No permitido: " + e.getMessage());
        }
        try {
            animales.eliminar("A1"); // A1 tiene una adopción
        } catch (OperacionNoPermitidaException e) {
            System.out.println("No permitido: " + e.getMessage());
        }
        try {
            adopciones.eliminar("D99");
        } catch (ProtectoraException e) { // cualquier otro error de la aplicación
            System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        // Un dato inválido en el Java Bean es un error del programador: unchecked
        try {
            new Animal("A4", "Rex", Especie.PERRO, -3, EstadoSalud.SANO, TipoRegistro.OTRO, true);
        } catch (IllegalArgumentException e) {
            System.out.println("Bean inválido: " + e.getMessage());
        }
    }

    /** Operaciones de sistema de ficheros (java.nio.file), independientes del DAO. */
    private static void demostrarFicheros() throws IOException {
        System.out.println("\n=== SISTEMA DE FICHEROS ===");
        System.out.println("Contenido de " + DATOS + ":");
        SistemaFicheros.listarDirectorio(DATOS);

        Path movido = SistemaFicheros.moverFichero(DATOS.resolve("adopciones.json"), Path.of("archivo"));
        System.out.println("Fichero movido a: " + movido);

        // Nombre con fecha y hora para que no choque si se ejecuta varias veces
        String sufijo = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path renombrado = SistemaFicheros.renombrarDirectorio(Path.of("archivo"), "archivo_" + sufijo);
        System.out.println("Directorio renombrado a: " + renombrado);
    }
}