package aplicacion;

import dao.*;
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
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Demostración de la práctica:
 *  - PostgreSQL: pool de conexiones, creación de tablas, DAO JDBC,
 *    transacción y procedimiento almacenado (Tema 5).
 *  - DAO con CRUD y operaciones propias, guardando en ficheros JSON con JSON-B.
 *  - Operaciones de sistema de ficheros (java.nio.file) fuera del DAO.
 */
public class Main {

    public static void main(String[] args) {

        // ---- PostgreSQL: crear las tablas y comprobar la conexión (5.8 y 5.5.6) ----
        try {
            GestorConexiones.crearTablas();
        } catch (SQLException ex) {
            System.err.println("ERROR al crear las tablas: " + ex.getMessage());
        }
        // Cualquier objeto que implemente la interfaz AutoCloseable y se declare entre los paréntesis
        // del try se cierra automáticamente al salir del bloque, tanto si termina con normalidad o como si
        // se lanza una excepción.
        try (Connection conexion = GestorConexiones.getConexion();
             Statement sentencia = conexion.createStatement();
             ResultSet resultado = sentencia.executeQuery(
                     "SELECT COUNT(*) FROM animales")) {
            if (resultado.next()) {
                System.out.println("Animales en PostgreSQL: " + resultado.getInt(1) + "\n");
            }
        } catch (SQLException ex) {
            System.err.println("ERROR: " + ex.getMessage());
        } // aquí la conexión vuelve al pool, no se cierra

        // ---- Prueba de los DAO JDBC (PostgreSQL) ----
        AnimalDao animalesBD = new AnimalDaoJdbc();
        AdoptanteDao adoptantesBD = new AdoptanteDaoJdbc();
        AdopcionDao adopcionesBD = new AdopcionDaoJdbc();
        try {
            // Limpiar: primero adopciones, porque dependen de las otras dos tablas
            for (Adopcion a : adopcionesBD.listarTodos()) {
                adopcionesBD.eliminar(a.getId());
            }
            for (Animal a : animalesBD.listarTodos()) {
                animalesBD.eliminar(a.getId());
            }
            for (Adoptante a : adoptantesBD.listarTodos()) {
                adoptantesBD.eliminar(a.getId());
            }

            int rex = animalesBD.crear(new Animal("Rex", Especie.PERRO, 4,
                    EstadoSalud.SANO, TipoRegistro.RESCATADO, true));
            int marta = adoptantesBD.crear(new Adoptante("Marta Ruiz", "marta@correo.com", "611222333"));
            int adopcion = adopcionesBD.crear(new Adopcion(rex, marta, LocalDate.now(), "Prueba JDBC"));

            // Transacción (5.16): registrar una adopción completa
            int luna = animalesBD.crear(new Animal("Luna", Especie.GATO, 2,
                    EstadoSalud.SANO, TipoRegistro.RESCATADO, true));
            int adopcionLuna = adopcionesBD.registrarAdopcion(
                    new Adopcion(luna, marta, LocalDate.now(), "Con transacción"));
            System.out.println("BD -> Adopción " + adopcionLuna + " registrada. Luna disponible: "
                    + animalesBD.buscarPorId(luna).isDisponible());   // false

            // Luna ya no está disponible: la transacción hace rollback
            try {
                adopcionesBD.registrarAdopcion(new Adopcion(luna, marta, LocalDate.now(), "Otra vez"));
            } catch (ProtectoraException e) {
                System.out.println("BD -> Capturado: " + e.getMessage());
            }

            // El adoptante 9999 no existe: falla el INSERT (23503) y se deshace todo
            int nala = animalesBD.crear(new Animal("Nala", Especie.GATO, 1,
                    EstadoSalud.SANO, TipoRegistro.RESCATADO, true));
            try {
                adopcionesBD.registrarAdopcion(new Adopcion(nala, 9999, LocalDate.now(), "Fallará"));
            } catch (ProtectoraException e) {
                System.out.println("BD -> Capturado: " + e.getMessage());
            }
            System.out.println("BD -> Nala sigue disponible tras el rollback: "
                    + animalesBD.buscarPorId(nala).isDisponible());   // true
            System.out.println("BD -> " + animalesBD.buscarPorId(rex));
            System.out.println("BD -> " + adoptantesBD.buscarPorEmail("MARTA@correo.com"));
            System.out.println("BD -> " + adopcionesBD.buscarPorId(adopcion));
            System.out.println("BD -> Perros: " + animalesBD.buscarPorEspecie(Especie.PERRO).size());

            // Procedimiento almacenado (5.17)
            System.out.println("BD -> Adopciones de Marta (procedimiento): "
                    + adopcionesBD.contarAdopciones(marta));

            // Errores que ahora detecta PostgreSQL
            try {
                adoptantesBD.crear(new Adoptante("Otra Marta", "marta@correo.com", "600000000"));
            } catch (ProtectoraException e) {
                System.out.println("BD -> Capturado: " + e.getMessage());   // 23505
            }
            try {
                animalesBD.eliminar(rex);
            } catch (ProtectoraException e) {
                System.out.println("BD -> Capturado: " + e.getMessage());   // 23503
            }
            System.out.println();
        } catch (ProtectoraException e) {
            System.err.println("Error JDBC: " + e.getMessage());
        }

        // ---- Ficheros JSON ----
        Path datos = Path.of("datos");

        // Se declaran con el tipo de la interfaz: el Main no sabe que por debajo hay JSON
        AnimalDao animales = new AnimalDaoJson(datos);
        AdoptanteDao adoptantes = new AdoptanteDaoJson(datos);
        AdopcionDao adopciones = new AdopcionDaoJson(datos);

        try {
            // Partimos siempre de datos limpios para que la demo se pueda repetir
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
            int toby = animales.crear(new Animal("Toby", Especie.PERRO, 3,
                    EstadoSalud.SANO, TipoRegistro.RESCATADO, true));
            int misi = animales.crear(new Animal("Misi", Especie.GATO, 2,
                    EstadoSalud.EN_TRATAMIENTO, TipoRegistro.ENTREGADO_POR_DUENO, true));
            int luna = animales.crear(new Animal("Luna", Especie.PERRO, 5,
                    EstadoSalud.SANO, TipoRegistro.NACIDO_EN_PROTECTORA, false));

            int ana = adoptantes.crear(new Adoptante("Ana Pérez", "ana@correo.com", "600111222"));
            adoptantes.crear(new Adoptante("Luis Gómez", "luis@correo.com", "600333444"));

            int primeraAdopcion = adopciones.crear(new Adopcion(toby, ana,
                    LocalDate.of(2026, 10, 26), "Primera adopción"));
            adopciones.crear(new Adopcion(luna, ana,
                    LocalDate.of(2026, 10, 27), "Segunda adopción"));

            for (Animal a : animales.listarTodos()) {
                System.out.println(a);
            }

            System.out.println("\n=== READ ===");
            System.out.println(animales.buscarPorId(toby));
            System.out.println(adopciones.buscarPorId(primeraAdopcion));

            System.out.println("\n=== UPDATE ===");
            Animal animalMisi = animales.buscarPorId(misi);
            animalMisi.setEstadoSalud(EstadoSalud.SANO);
            animales.actualizar(animalMisi);
            System.out.println("Actualizado: " + animales.buscarPorId(misi));

            System.out.println("\n=== OPERACIONES NO CRUD ===");
            System.out.println("Perros: " + animales.buscarPorEspecie(Especie.PERRO).size());
            System.out.println("Disponibles: " + animales.listarDisponibles().size());
            System.out.println("Sanos: " + animales.buscarPorEstadoSalud(EstadoSalud.SANO).size());
            System.out.println("Por email: " + adoptantes.buscarPorEmail("LUIS@correo.com"));
            System.out.println("Adopciones de Ana: " + adopciones.listarPorAdoptante(ana).size());
            System.out.println("Adopciones de Toby: " + adopciones.listarPorAnimal(toby).size());

            System.out.println("\n=== DELETE ===");
            animales.eliminar(misi);
            System.out.println("Animales restantes: " + animales.listarTodos().size());

            System.out.println("\n=== ERRORES CONTROLADOS ===");
            // Buscar algo que no existe: el DAO lanza EntidadNoEncontradaException
            try {
                animales.buscarPorId(99);
            } catch (EntidadNoEncontradaException e) {
                System.out.println("Capturado: " + e.getMessage());
            }
            // Email repetido: el DAO lanza DatosInvalidosException
            try {
                adoptantes.crear(new Adoptante("Otra Ana", "ana@correo.com", "600999999"));
            } catch (ProtectoraException e) {
                System.out.println("Capturado: " + e.getMessage());
            }
            // Dato no válido en el Java Bean: el setter lanza IllegalArgumentException (unchecked)
            try {
                new Animal("Rex", Especie.PERRO, -3, EstadoSalud.SANO, TipoRegistro.OTRO, true);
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

        // Se cierra el pool una sola vez, al terminar la aplicación (5.5.6)
        GestorConexiones.cerrar();
    }
}