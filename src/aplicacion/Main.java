package aplicacion;

import dao.*;
import excepciones.DatosInvalidosException;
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
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Demostración de la aplicación.
 *
 * El método demostracion() trabaja SOLO con las interfaces DAO y se ejecuta
 * dos veces, con la implementación JSON y con la JDBC, sin cambiar ni una
 * línea: es la prueba de que las dos implementaciones son intercambiables.
 *
 * Las pruebas específicas del pool y del procedimiento almacenado están
 * en la clase PruebasConectores.
 */
public class Main {

    public static void main(String[] args) {
        Path datos = Path.of("datos");

        // ---- Preparar PostgreSQL: tablas y procedimiento (5.8 y 5.17) ----
        try {
            GestorConexiones.crearTablas();
        } catch (SQLException ex) {
            System.err.println("ERROR al crear las tablas: " + ex.getMessage());
        }

        // ---- El MISMO código con las dos implementaciones ----
        demostracion("FICHEROS JSON",
                new AnimalDaoJson(datos), new AdoptanteDaoJson(datos), new AdopcionDaoJson(datos));

        demostracion("POSTGRESQL (JDBC)",
                new AnimalDaoJdbc(), new AdoptanteDaoJdbc(), new AdopcionDaoJdbc());

        // ---- Operaciones de sistema de ficheros (fuera del DAO) ----
        sistemaDeFicheros(datos);

        // Se cierra el pool una sola vez, al terminar la aplicación (5.5.6)
        GestorConexiones.cerrar();
    }

    /**
     * Recorre todas las operaciones del DAO. Solo conoce las interfaces:
     * no sabe si por debajo hay ficheros o una base de datos.
     */
    private static void demostracion(String titulo, AnimalDao animales,
                                     AdoptanteDao adoptantes, AdopcionDao adopciones) {
        System.out.println("\n################ " + titulo + " ################");
        try {
            // Partimos de datos limpios. Primero las adopciones, porque dependen de las otras dos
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
            // Los objetos se crean SIN ID: crear() lo asigna y lo devuelve
            int rex = animales.crear(new Animal("Rex", Especie.PERRO, 4,
                    EstadoSalud.SANO, TipoRegistro.RESCATADO, true));
            int misi = animales.crear(new Animal("Misi", Especie.GATO, 2,
                    EstadoSalud.EN_TRATAMIENTO, TipoRegistro.ENTREGADO_POR_DUENO, true));
            int luna = animales.crear(new Animal("Luna", Especie.GATO, 2,
                    EstadoSalud.SANO, TipoRegistro.RESCATADO, true));
            int nala = animales.crear(new Animal("Nala", Especie.GATO, 1,
                    EstadoSalud.SANO, TipoRegistro.NACIDO_EN_PROTECTORA, true));
            int marta = adoptantes.crear(new Adoptante("Marta Ruiz", "marta@correo.com", "611222333"));
            int luis = adoptantes.crear(new Adoptante("Luis Gómez", "luis@correo.com", "600333444"));
            int adopcionRex = adopciones.crear(new Adopcion(rex, marta, LocalDate.of(2026, 10, 26), "Primera adopción"));
            for (Animal a : animales.listarTodos()) {
                System.out.println(a);
            }

            System.out.println("\n=== READ ===");
            System.out.println(animales.buscarPorId(rex));
            System.out.println(adoptantes.buscarPorEmail("MARTA@correo.com"));
            System.out.println(adopciones.buscarPorId(adopcionRex));

            System.out.println("\n=== UPDATE ===");
            Animal animalMisi = animales.buscarPorId(misi);
            animalMisi.setEstadoSalud(EstadoSalud.SANO);
            animales.actualizar(animalMisi);
            System.out.println("Actualizado: " + animales.buscarPorId(misi));

            System.out.println("\n=== DELETE ===");
            animales.eliminar(misi);
            adoptantes.eliminar(luis);
            System.out.println("Animales restantes: " + animales.listarTodos().size()
                    + " | Adoptantes restantes: " + adoptantes.listarTodos().size());

            System.out.println("\n=== OPERACIONES NO CRUD ===");
            System.out.println("Perros: " + animales.buscarPorEspecie(Especie.PERRO).size());
            System.out.println("Gatos: " + animales.buscarPorEspecie(Especie.GATO).size());
            System.out.println("Sanos: " + animales.buscarPorEstadoSalud(EstadoSalud.SANO).size());
            System.out.println("Disponibles: " + animales.listarDisponibles().size());
            System.out.println("Adopciones de Rex: " + adopciones.listarPorAnimal(rex).size());

            System.out.println("\n=== TRANSACCIÓN: registrarAdopcion() ===");
            int adopcionLuna = adopciones.registrarAdopcion(
                    new Adopcion(luna, marta, LocalDate.now(), "Con transacción"));
            System.out.println("Adopción " + adopcionLuna + " registrada. Luna disponible: "
                    + animales.buscarPorId(luna).isDisponible());                     // false
            try {
                adopciones.registrarAdopcion(new Adopcion(luna, marta, LocalDate.now(), "Otra vez"));
            } catch (DatosInvalidosException e) {
                System.out.println("Capturado: " + e.getMessage());                    // no disponible
            }
            try {
                adopciones.registrarAdopcion(new Adopcion(nala, 9999, LocalDate.now(), "Fallará"));
            } catch (DatosInvalidosException e) {
                System.out.println("Capturado: " + e.getMessage());                    // adoptante inexistente
            }
            System.out.println("Nala sigue disponible (no se guardó nada): "
                    + animales.buscarPorId(nala).isDisponible());                     // true

            System.out.println("\n=== contarAdopciones() (en JDBC: procedimiento almacenado) ===");
            System.out.println("Adopciones de Marta: " + adopciones.contarAdopciones(marta)); // 2

            System.out.println("\n=== ERRORES CONTROLADOS ===");
            try {
                animales.buscarPorId(99999);
            } catch (EntidadNoEncontradaException e) {
                System.out.println("Capturado: " + e.getMessage());
            }
            try {
                adoptantes.crear(new Adoptante("Otra Marta", "marta@correo.com", "600000000"));
            } catch (DatosInvalidosException e) {
                System.out.println("Capturado: " + e.getMessage());                    // email repetido
            }
            try {
                animales.eliminar(rex);
            } catch (DatosInvalidosException e) {
                System.out.println("Capturado: " + e.getMessage());                    // tiene adopciones
            }
            try {
                animales.buscarPorId(-5);
            } catch (DatosInvalidosException e) {
                System.out.println("Capturado: " + e.getMessage());                    // argumento no válido
            }
            try {
                new Animal("Rex", Especie.PERRO, -3, EstadoSalud.SANO, TipoRegistro.OTRO, true);
            } catch (IllegalArgumentException e) {
                System.out.println("Capturado: " + e.getMessage());                    // Java Bean
            }

        } catch (ProtectoraException e) {
            System.err.println("Error en " + titulo + ": " + e.getMessage());
            // Mostramos la causa original que se envolvió (Tema 3, 3.4.2)
            if (e.getCause() != null) {
                System.err.println("Causa: " + e.getCause());
            }
        }
    }

    /** Operaciones de java.nio.file que no forman parte del DAO (Tema 3, 3.3). */
    private static void sistemaDeFicheros(Path datos) {
        System.out.println("\n################ SISTEMA DE FICHEROS ################");
        try {
            System.out.println("Contenido de " + datos + ":");
            SistemaFicheros.listarDirectorio(datos);

            Path movido = SistemaFicheros.moverFichero(datos.resolve("adopciones.json"), Path.of("archivo"));
            System.out.println("Fichero movido a: " + movido);

            // Nombre con fecha y hora para que no choque si se ejecuta varias veces
            String sufijo = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path renombrado = SistemaFicheros.renombrarDirectorio(Path.of("archivo"), "archivo_" + sufijo);
            System.out.println("Directorio renombrado a: " + renombrado);
        } catch (IOException e) {
            System.err.println("Error de ficheros: " + e.getMessage());
        }
    }
}
