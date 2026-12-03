package pruebas;

import dao.jdbc.FabricaDaoJdbc;
import dao.jdbc.GestorConexiones;
import excepciones.AlmacenamientoException;
import excepciones.EntidadDuplicadaException;
import excepciones.EntidadNoEncontradaException;
import excepciones.OperacionNoPermitidaException;
import excepciones.ProtectoraException;
import modelo.Adopcion;
import modelo.Adoptante;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;
import modelo.TipoRegistro;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pruebas del procedimiento almacenado registrar_adopcion (sql/01_crear_bd.sql),
 * invocado desde AdopcionDaoJdbc con CallableStatement:
 *  - resultado correcto (valor devuelto y efectos en las tablas),
 *  - tratamiento de cada error que puede producir (SQLState -> excepción propia),
 *  - atomicidad (si falla, no queda nada a medias),
 *  - concurrencia (dos adopciones simultáneas del mismo animal).
 */
public class PruebasProcedimiento {

    private static final LocalDate FECHA = LocalDate.of(2026, 11, 2);

    public static void main(String[] args) throws Exception {
        Verificador v = new Verificador();
        try (GestorConexiones gestor = Entorno.nuevoPool(10, 10_000);
             FabricaDaoJdbc fabrica = new FabricaDaoJdbc(gestor)) {

            preparar(fabrica);
            pruebaResultadoCorrecto(v, fabrica);
            pruebaErrores(v, fabrica);
            pruebaConcurrencia(v, fabrica);

            v.titulo("Pool");
            v.igual(0, gestor.estadisticas().activas(), "al terminar no queda ninguna conexión sin devolver");
            Entorno.limpiar(fabrica);
        } catch (AlmacenamientoException e) {
            System.err.println("No se pudo usar la base de datos: " + e.getMessage()
                    + (e.getCause() != null ? " / " + e.getCause().getMessage() : ""));
            System.exit(2);
        }
        System.exit(v.resumen());
    }

    private static Animal animal(String id, boolean disponible) {
        return new Animal(id, "Animal " + id, Especie.PERRO, 2, EstadoSalud.SANO,
                TipoRegistro.RESCATADO, disponible);
    }

    private static void preparar(FabricaDaoJdbc f) throws ProtectoraException {
        Entorno.limpiar(f);
        f.animales().crear(animal("A1", true));
        f.animales().crear(animal("A2", true));
        f.animales().crear(animal("A3", false)); // ya adoptado
        f.animales().crear(animal("A4", true));
        f.animales().crear(animal("A5", true));  // se usa en la prueba de concurrencia
        f.adoptantes().crear(new Adoptante("P1", "Ana", "ana@correo.com", null));
        for (int i = 1; i <= 12; i++) {
            f.adoptantes().crear(new Adoptante("Q" + i, "Persona " + i, "q" + i + "@correo.com", null));
        }
    }

    private static void pruebaResultadoCorrecto(Verificador v, FabricaDaoJdbc f) throws ProtectoraException {
        v.titulo("Resultado correcto");
        v.igual(1, f.adopciones().registrarAdopcion(new Adopcion("D1", "A1", "P1", FECHA, "Primera")),
                "la función devuelve 1 (total de adopciones de P1) por el parámetro de retorno");
        Adopcion guardada = f.adopciones().buscarPorId("D1").orElseThrow();
        v.igual(FECHA, guardada.getFecha(), "la adopción se ha insertado con su fecha");
        v.igual("Primera", guardada.getObservaciones(), "y con sus observaciones");
        v.comprobar(!f.animales().buscarPorId("A1").orElseThrow().isDisponible(),
                "el mismo procedimiento ha marcado el animal como no disponible");
        v.igual(2, f.adopciones().registrarAdopcion(new Adopcion("D2", "A2", "P1", FECHA, null)),
                "la segunda adopción de P1 devuelve 2");
        v.comprobar(f.adopciones().buscarPorId("D2").orElseThrow().getObservaciones() == null,
                "observaciones null llega como NULL a la base de datos");
    }

    private static void pruebaErrores(Verificador v, FabricaDaoJdbc f) throws ProtectoraException {
        v.titulo("Errores del procedimiento -> excepciones propias (con la SQLException como causa)");

        v.lanza(EntidadNoEncontradaException.class,
                () -> f.adopciones().registrarAdopcion(new Adopcion("E1", "NO", "P1", FECHA, null)),
                "PR001: animal inexistente");
        v.comprobar(estadoSqlDeLaCausa(() -> f.adopciones().registrarAdopcion(
                        new Adopcion("E1", "NO", "P1", FECHA, null)), "PR001"),
                "la causa es una SQLException con SQLState PR001");

        v.lanza(EntidadNoEncontradaException.class,
                () -> f.adopciones().registrarAdopcion(new Adopcion("E2", "A4", "NO", FECHA, null)),
                "PR002: adoptante inexistente");

        v.lanza(OperacionNoPermitidaException.class,
                () -> f.adopciones().registrarAdopcion(new Adopcion("E3", "A3", "P1", FECHA, null)),
                "PR003: animal no disponible");
        v.comprobar(estadoSqlDeLaCausa(() -> f.adopciones().registrarAdopcion(
                        new Adopcion("E3", "A3", "P1", FECHA, null)), "PR003"),
                "la causa es una SQLException con SQLState PR003");

        v.lanza(EntidadDuplicadaException.class,
                () -> f.adopciones().registrarAdopcion(new Adopcion("D1", "A4", "P1", FECHA, null)),
                "23505: id de adopción repetido (error de la propia tabla, no del procedimiento)");
        v.comprobar(f.animales().buscarPorId("A4").orElseThrow().isDisponible(),
                "atomicidad: tras ese error A4 sigue disponible (se deshizo todo)");
        v.igual(0, f.adopciones().listarPorAnimal("A4").size(), "y no quedó ninguna adopción de A4");

        v.lanza(IllegalArgumentException.class, () -> f.adopciones().registrarAdopcion(null),
                "argumento null: lo detecta el DAO antes de llamar a la base de datos");
        v.lanza(IllegalArgumentException.class,
                () -> new Adopcion("E4", " ", "P1", FECHA, null),
                "id de animal vacío: lo detecta el Java Bean");
    }

    private static void pruebaConcurrencia(Verificador v, FabricaDaoJdbc f) throws Exception {
        v.titulo("Concurrencia: 12 personas intentan adoptar A5 a la vez");
        ExecutorService hilos = Executors.newFixedThreadPool(12);
        AtomicInteger exitos = new AtomicInteger();
        AtomicInteger rechazos = new AtomicInteger();
        AtomicInteger otros = new AtomicInteger();
        List<Future<?>> tareas = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            final int n = i;
            tareas.add(hilos.submit(() -> {
                try {
                    f.adopciones().registrarAdopcion(new Adopcion("C" + n, "A5", "Q" + n, FECHA, null));
                    exitos.incrementAndGet();
                } catch (OperacionNoPermitidaException e) {
                    rechazos.incrementAndGet();
                } catch (ProtectoraException e) {
                    otros.incrementAndGet();
                    System.out.println("    inesperado: " + e);
                }
                return null;
            }));
        }
        for (Future<?> t : tareas) {
            t.get(30, TimeUnit.SECONDS);
        }
        hilos.shutdown();
        v.igual(1, exitos.get(), "exactamente 1 adopción tiene éxito");
        v.igual(11, rechazos.get(), "las otras 11 se rechazan con OperacionNoPermitidaException");
        v.igual(0, otros.get(), "ningún otro tipo de error");
        v.igual(1, f.adopciones().listarPorAnimal("A5").size(),
                "en la base de datos hay una sola adopción de A5 (el bloqueo FOR UPDATE funciona)");
    }

    /** Ejecuta la acción y comprueba que la SQLState de la causa es la esperada. */
    private static boolean estadoSqlDeLaCausa(Verificador.Accion accion, String esperado) {
        try {
            accion.ejecutar();
            return false;
        } catch (ProtectoraException e) {
            return e.getCause() instanceof SQLException
                    && esperado.equals(((SQLException) e.getCause()).getSQLState());
        } catch (Exception e) {
            return false;
        }
    }
}
