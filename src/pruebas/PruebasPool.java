package pruebas;

import dao.FabricaDao;
import dao.jdbc.FabricaDaoJdbc;
import dao.jdbc.GestorConexiones;
import excepciones.AlmacenamientoException;
import excepciones.EntidadDuplicadaException;
import excepciones.EntidadNoEncontradaException;
import excepciones.ProtectoraException;
import modelo.Adopcion;
import modelo.Animal;
import modelo.Especie;
import modelo.EstadoSalud;
import modelo.TipoRegistro;

import java.sql.Connection;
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
 * Pruebas del pool de conexiones (HikariCP). Necesita la base de datos creada con
 * sql/01_crear_bd.sql y config/bd.properties con las credenciales correctas.
 *
 *  1. Muchos hilos con un pool pequeño: todas las operaciones terminan, no se
 *     supera el máximo de conexiones y al final todas han vuelto al pool.
 *  2. Las conexiones también se devuelven cuando la operación FALLA.
 *  3. Si se agotan las conexiones, la aplicación recibe un error controlado
 *     (no se queda colgada) y se recupera al devolverlas.
 */
public class PruebasPool {

    public static void main(String[] args) throws Exception {
        Verificador v = new Verificador();
        try {
            pruebaConcurrencia(v);
            pruebaErroresDevuelvenConexion(v);
            pruebaAgotamiento(v);
        } catch (AlmacenamientoException e) {
            System.err.println("No se pudo usar la base de datos: " + e.getMessage()
                    + (e.getCause() != null ? " / " + e.getCause().getMessage() : ""));
            System.exit(2);
        }
        System.exit(v.resumen());
    }

    // -----------------------------------------------------------------

    private static void pruebaConcurrencia(Verificador v) throws Exception {
        v.titulo("1. Concurrencia: 200 tareas, 16 hilos, pool de 4 conexiones");
        final int maxPool = 4;
        final int tareas = 200;
        try (GestorConexiones gestor = Entorno.nuevoPool(maxPool, 10_000);
             FabricaDaoJdbc fabrica = new FabricaDaoJdbc(gestor)) {
            Entorno.limpiar(fabrica);

            ExecutorService hilos = Executors.newFixedThreadPool(16);
            AtomicInteger picoActivas = new AtomicInteger();
            List<Future<Boolean>> resultados = new ArrayList<>();
            for (int i = 0; i < tareas; i++) {
                final String id = "T" + i;
                resultados.add(hilos.submit(() -> {
                    // Cada operación pide su conexión al pool y la devuelve al acabar
                    fabrica.animales().crear(new Animal(id, "Animal " + id, Especie.GATO, 1,
                            EstadoSalud.SANO, TipoRegistro.OTRO, true));
                    boolean existe = fabrica.animales().buscarPorId(id).isPresent();
                    picoActivas.accumulateAndGet(gestor.estadisticas().activas(), Math::max);
                    fabrica.animales().eliminar(id);
                    return existe;
                }));
            }
            hilos.shutdown();
            v.comprobar(hilos.awaitTermination(60, TimeUnit.SECONDS), "las 200 tareas terminan (nadie se queda esperando)");

            int correctas = 0;
            int conError = 0;
            for (Future<Boolean> f : resultados) {
                try {
                    if (f.get()) {
                        correctas++;
                    }
                } catch (Exception e) {
                    conError++;
                    System.out.println("    tarea fallida: " + e.getCause());
                }
            }
            v.igual(tareas, correctas, "todas las tareas completan crear + buscar + eliminar");
            v.igual(0, conError, "ninguna tarea falla por falta de conexiones");

            GestorConexiones.EstadisticasPool e = gestor.estadisticas();
            System.out.println("    " + e + ", pico de conexiones activas observado: " + picoActivas);
            v.comprobar(picoActivas.get() <= maxPool, "nunca hubo más conexiones activas que el máximo del pool");
            v.comprobar(e.total() <= maxPool, "el pool no ha superado su máximo (" + maxPool + ")");
            v.igual(0, e.activas(), "al terminar todas las conexiones han vuelto al pool (0 activas)");
            v.igual(0, e.hilosEsperando(), "no queda ningún hilo esperando conexión");
            v.comprobar(fabrica.animales().listarTodos().isEmpty(), "no queda ningún dato de prueba");
        }
    }

    // -----------------------------------------------------------------

    private static void pruebaErroresDevuelvenConexion(Verificador v) throws Exception {
        v.titulo("2. Las conexiones vuelven al pool aunque la operación falle");
        // Pool de SOLO 2 conexiones: si cada error "perdiera" una, tras 2 fallos el
        // programa se quedaría sin conexiones y los siguientes fallarían por timeout.
        try (GestorConexiones gestor = Entorno.nuevoPool(2, 2_000);
             FabricaDaoJdbc fabrica = new FabricaDaoJdbc(gestor)) {
            Entorno.limpiar(fabrica);
            fabrica.animales().crear(new Animal("E1", "Existente", Especie.PERRO, 2,
                    EstadoSalud.SANO, TipoRegistro.OTRO, true));

            int esperados = 0;
            for (int i = 0; i < 30; i++) {
                try {
                    fabrica.animales().crear(new Animal("E1", "Repetido", Especie.PERRO, 2,
                            EstadoSalud.SANO, TipoRegistro.OTRO, true)); // 23505
                } catch (EntidadDuplicadaException e) {
                    esperados++;
                }
                try {
                    fabrica.animales().eliminar("NO-EXISTE"); // 0 filas
                } catch (EntidadNoEncontradaException e) {
                    esperados++;
                }
                try {
                    fabrica.adopciones().registrarAdopcion(
                            new Adopcion("X" + i, "NO-EXISTE", "NO-EXISTE", LocalDate.now(), null)); // PR001
                } catch (EntidadNoEncontradaException e) {
                    esperados++;
                }
            }
            v.igual(90, esperados, "90 operaciones fallidas, cada una con su excepción esperada");
            v.igual(0, gestor.estadisticas().activas(), "tras 90 errores no hay conexiones activas (sin fugas)");
            v.noLanza(() -> fabrica.animales().buscarPorId("E1"),
                    "el pool sigue funcionando después de los errores");
            Entorno.limpiar(fabrica);
        }
    }

    // -----------------------------------------------------------------

    private static void pruebaAgotamiento(Verificador v) throws Exception {
        v.titulo("3. Pool agotado: error controlado y recuperación");
        try (GestorConexiones gestor = Entorno.nuevoPool(2, 1_000);
             FabricaDao fabrica = new FabricaDaoJdbc(gestor)) {

            Connection c1 = gestor.getConexion();
            Connection c2 = gestor.getConexion();
            try {
                v.igual(2, gestor.estadisticas().activas(), "con 2 conexiones prestadas hay 2 activas");

                long inicio = System.nanoTime();
                v.lanza(SQLException.class, gestor::getConexion,
                        "pedir una 3.ª conexión directamente al pool falla tras el timeout");
                long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
                v.comprobar(ms >= 900 && ms < 5_000, "esperó aproximadamente el timeout configurado (" + ms + " ms)");

                v.lanza(AlmacenamientoException.class, () -> fabrica.animales().listarTodos(),
                        "el DAO convierte el agotamiento del pool en AlmacenamientoException");
                v.comprobar(causaEsSqlException(() -> fabrica.animales().listarTodos()),
                        "la SQLException original se conserva como causa");
            } finally {
                c1.close(); // devolver las conexiones al pool
                c2.close();
            }
            v.igual(0, gestor.estadisticas().activas(), "al cerrar las conexiones vuelven al pool");
            v.noLanza(() -> fabrica.animales().listarTodos(), "tras devolverlas, el DAO vuelve a funcionar");
        }
    }

    private static boolean causaEsSqlException(Verificador.Accion accion) {
        try {
            accion.ejecutar();
            return false;
        } catch (ProtectoraException e) {
            return e.getCause() instanceof SQLException;
        } catch (Exception e) {
            return false;
        }
    }
}