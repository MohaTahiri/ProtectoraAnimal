package aplicacion;

import dao.AdopcionDao;
import dao.AdopcionDaoJdbc;
import dao.AdoptanteDao;
import dao.AdoptanteDaoJdbc;
import dao.AnimalDao;
import dao.AnimalDaoJdbc;
import dao.GestorConexiones;
import excepciones.DatosInvalidosException;
import excepciones.EntidadNoEncontradaException;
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
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pruebas que pide la Práctica de conectores:
 *  1. El pool de conexiones: muchos hilos y operaciones que obtienen y
 *     liberan conexiones sin agotar el pool.
 *  2. El pool también recupera las conexiones cuando hay errores.
 *  3. El procedimiento almacenado: resultados correctos y tratamiento de errores.
 *
 * Necesita PostgreSQL en marcha y config.properties. Cada prueba termina con
 * OK o FALLO y al final se muestra el resumen.
 */
public class PruebasConectores {

    private static final int HILOS = 20;                 // el doble que el máximo del pool
    private static final int OPERACIONES_POR_HILO = 25;  // 500 operaciones en total
    private static final int ERRORES_PROVOCADOS = 50;    // más que conexiones tiene el pool

    private static int superadas = 0;
    private static int fallidas = 0;

    public static void main(String[] args) {
        try {
            GestorConexiones.crearTablas();
        } catch (SQLException e) {
            System.err.println("No se pudo preparar la base de datos: " + e.getMessage());
            GestorConexiones.cerrar();
            return;
        }

        pruebaPoolConHilos();
        pruebaPoolConErrores();
        pruebaProcedimiento();

        System.out.println("\n================ RESUMEN ================");
        System.out.println("Comprobaciones superadas: " + superadas + " | fallidas: " + fallidas);

        GestorConexiones.cerrar();
    }

    /** Muestra el resultado de una comprobación y lo cuenta. */
    private static void comprobar(String descripcion, boolean correcto) {
        if (correcto) {
            superadas++;
            System.out.println("  OK    " + descripcion);
        } else {
            fallidas++;
            System.out.println("  FALLO " + descripcion);
        }
    }

    // =====================================================================
    // 1. Pool con varios hilos
    // =====================================================================

    /**
     * 20 hilos hacen 25 consultas cada uno (500 en total) con un pool de
     * como mucho 10 conexiones. Como hay más hilos que conexiones, los hilos
     * tienen que esperar y REUTILIZAR las conexiones que otros devuelven.
     * Un hilo "vigilante" anota el máximo de conexiones en uso a la vez.
     */
    private static void pruebaPoolConHilos() {
        System.out.println("\n===== 1. POOL: " + HILOS + " hilos x " + OPERACIONES_POR_HILO
                + " operaciones (máximo del pool: " + GestorConexiones.tamanoMaximo() + ") =====");
        System.out.println("Antes:   " + GestorConexiones.estado());

        AnimalDao animales = new AnimalDaoJdbc();   // sin estado: la pueden compartir los hilos
        AtomicInteger correctas = new AtomicInteger();
        AtomicInteger conError = new AtomicInteger();
        AtomicInteger maximoActivas = new AtomicInteger();

        // Hilo vigilante: mira el pool cada milisegundo mientras trabajan los demás
        Thread vigilante = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                maximoActivas.accumulateAndGet(GestorConexiones.conexionesActivas(), Math::max);
                try {
                    Thread.sleep(1);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        vigilante.start();

        List<Thread> hilos = new ArrayList<>();
        long inicio = System.currentTimeMillis();
        for (int h = 0; h < HILOS; h++) {
            Thread hilo = new Thread(() -> {
                for (int i = 0; i < OPERACIONES_POR_HILO; i++) {
                    try {
                        // Cada operación pide una conexión al pool y la devuelve al terminar
                        if (i % 2 == 0) {
                            animales.listarTodos();
                        } else {
                            animales.buscarPorEspecie(Especie.GATO);
                        }
                        correctas.incrementAndGet();
                    } catch (ProtectoraException e) {
                        conError.incrementAndGet();
                    }
                }
            });
            hilos.add(hilo);
            hilo.start();
        }

        // Esperamos a que terminen todos los hilos
        for (Thread hilo : hilos) {
            try {
                hilo.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        long duracion = System.currentTimeMillis() - inicio;
        vigilante.interrupt();

        System.out.println("Después: " + GestorConexiones.estado());
        System.out.println("Operaciones correctas: " + correctas.get() + " | con error: " + conError.get()
                + " | tiempo: " + duracion + " ms");
        System.out.println("Máximo de conexiones en uso a la vez: " + maximoActivas.get());

        int total = HILOS * OPERACIONES_POR_HILO;
        comprobar("Las " + total + " operaciones terminan bien", correctas.get() == total);
        comprobar("Nunca se usan más conexiones que el máximo del pool",
                maximoActivas.get() <= GestorConexiones.tamanoMaximo());
        comprobar("Al terminar, todas las conexiones han vuelto al pool (activas = 0)",
                GestorConexiones.conexionesActivas() == 0);
    }

    // =====================================================================
    // 2. Pool con errores
    // =====================================================================

    /**
     * Se provocan 50 errores, más que conexiones tiene el pool. Si alguna
     * conexión no se devolviera al pool al fallar, a partir del error 11 el
     * programa se quedaría bloqueado esperando una conexión libre (connection
     * leak). Como todas se abren con try-with-resources, vuelven siempre.
     */
    private static void pruebaPoolConErrores() {
        System.out.println("\n===== 2. POOL: " + ERRORES_PROVOCADOS + " operaciones que fallan =====");
        System.out.println("Antes:   " + GestorConexiones.estado());

        AnimalDao animales = new AnimalDaoJdbc();
        AdopcionDao adopciones = new AdopcionDaoJdbc();
        int erroresCapturados = 0;

        for (int i = 0; i < ERRORES_PROVOCADOS; i++) {
            try {
                switch (i % 3) {
                    // No encontrado: la consulta funciona pero no hay fila
                    case 0 -> animales.buscarPorId(999_999);
                    // Error de la BD: clave ajena inexistente (SQLState 23503)
                    case 1 -> adopciones.crear(new Adopcion(999_999, 999_999, LocalDate.now(), "Error"));
                    // Error lanzado por el procedimiento almacenado (SQLState P0002)
                    default -> adopciones.contarAdopciones(999_999);
                }
            } catch (ProtectoraException e) {
                erroresCapturados++;
            }
        }

        System.out.println("Después: " + GestorConexiones.estado());
        System.out.println("Errores capturados: " + erroresCapturados);

        comprobar("Se capturan los " + ERRORES_PROVOCADOS + " errores", erroresCapturados == ERRORES_PROVOCADOS);
        comprobar("Tras los errores, todas las conexiones han vuelto al pool (activas = 0)",
                GestorConexiones.conexionesActivas() == 0);
        try {
            animales.listarTodos();
            comprobar("Después de los errores el pool sigue dando conexiones", true);
        } catch (ProtectoraException e) {
            comprobar("Después de los errores el pool sigue dando conexiones", false);
        }
    }

    // =====================================================================
    // 3. Procedimiento almacenado
    // =====================================================================

    /**
     * Prueba contar_adopciones con datos propios (que se borran al final):
     * un adoptante con 2 adopciones, otro sin ninguna, uno que no existe
     * y un ID no válido.
     */
    private static void pruebaProcedimiento() {
        System.out.println("\n===== 3. PROCEDIMIENTO ALMACENADO contar_adopciones =====");

        AnimalDao animales = new AnimalDaoJdbc();
        AdoptanteDao adoptantes = new AdoptanteDaoJdbc();
        AdopcionDao adopciones = new AdopcionDaoJdbc();

        // Email distinto en cada ejecución para no chocar con el UNIQUE
        long marca = System.currentTimeMillis();
        List<Integer> idsAdopciones = new ArrayList<>();
        List<Integer> idsAnimales = new ArrayList<>();
        List<Integer> idsAdoptantes = new ArrayList<>();

        try {
            // ---- Preparar los datos de prueba ----
            int conDos = adoptantes.crear(new Adoptante("Prueba con dos", "dos" + marca + "@prueba.com", null));
            int sinNinguna = adoptantes.crear(new Adoptante("Prueba sin adopciones", "cero" + marca + "@prueba.com", null));
            idsAdoptantes.add(conDos);
            idsAdoptantes.add(sinNinguna);
            for (int i = 1; i <= 2; i++) {
                int animal = animales.crear(new Animal("Prueba " + i, Especie.PERRO, i,
                        EstadoSalud.SANO, TipoRegistro.OTRO, true));
                idsAnimales.add(animal);
                idsAdopciones.add(adopciones.crear(new Adopcion(animal, conDos, LocalDate.now(), "Prueba")));
            }

            // ---- Caso 1: resultado correcto con datos ----
            int resultado = adopciones.contarAdopciones(conDos);
            System.out.println("Adoptante con 2 adopciones -> " + resultado);
            comprobar("Devuelve 2 para el adoptante con dos adopciones", resultado == 2);

            // ---- Caso 2: resultado correcto sin datos ----
            resultado = adopciones.contarAdopciones(sinNinguna);
            System.out.println("Adoptante sin adopciones -> " + resultado);
            comprobar("Devuelve 0 para el adoptante sin adopciones", resultado == 0);

            // ---- Caso 3: error lanzado por el procedimiento (RAISE EXCEPTION, P0002) ----
            try {
                adopciones.contarAdopciones(999_999);
                comprobar("Adoptante inexistente -> EntidadNoEncontradaException", false);
            } catch (EntidadNoEncontradaException e) {
                System.out.println("Adoptante inexistente -> " + e.getMessage());
                // La causa es la SQLException original del procedimiento
                if (e.getCause() instanceof SQLException sql) {
                    System.out.println("   causa: SQLState " + sql.getSQLState() + " (lanzado por el procedimiento)");
                }
                comprobar("Adoptante inexistente -> EntidadNoEncontradaException", true);
            }

            // ---- Caso 4: argumento no válido, se detecta en Java antes de llamar ----
            try {
                adopciones.contarAdopciones(-1);
                comprobar("ID negativo -> DatosInvalidosException", false);
            } catch (DatosInvalidosException e) {
                System.out.println("ID negativo -> " + e.getMessage());
                comprobar("ID negativo -> DatosInvalidosException", true);
            }

            // ---- Caso 5: el resultado cambia al añadir una adopción ----
            int otroAnimal = animales.crear(new Animal("Prueba 3", Especie.GATO, 3,
                    EstadoSalud.SANO, TipoRegistro.OTRO, true));
            idsAnimales.add(otroAnimal);
            idsAdopciones.add(adopciones.registrarAdopcion(
                    new Adopcion(otroAnimal, sinNinguna, LocalDate.now(), "Prueba")));
            resultado = adopciones.contarAdopciones(sinNinguna);
            System.out.println("Tras registrar una adopción -> " + resultado);
            comprobar("Pasa de 0 a 1 tras registrar una adopción", resultado == 1);

        } catch (ProtectoraException e) {
            comprobar("Preparar los datos de prueba (" + e.getMessage() + ")", false);
        } finally {
            // ---- Borrar los datos de prueba: primero las adopciones ----
            try {
                for (int id : idsAdopciones) {
                    adopciones.eliminar(id);
                }
                for (int id : idsAnimales) {
                    animales.eliminar(id);
                }
                for (int id : idsAdoptantes) {
                    adoptantes.eliminar(id);
                }
            } catch (ProtectoraException e) {
                System.err.println("No se pudieron borrar los datos de prueba: " + e.getMessage());
            }
        }
    }
}
