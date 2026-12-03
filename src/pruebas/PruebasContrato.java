package pruebas;

import dao.AdopcionDao;
import dao.AdoptanteDao;
import dao.AnimalDao;
import dao.FabricaDao;
import dao.jdbc.FabricaDaoJdbc;
import dao.json.FabricaDaoJson;
import excepciones.AlmacenamientoException;
import excepciones.DatosInvalidosException;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Prueba de CONTRATO: exactamente las mismas comprobaciones se ejecutan contra la
 * implementación JSON y contra la JDBC. Si las dos pasan, se pueden usar
 * indistintamente: mismos resultados y mismas excepciones.
 *
 * Uso:  PruebasContrato [json|jdbc|ambos]   (por defecto: ambos)
 * Para jdbc hace falta la base de datos creada con sql/01_crear_bd.sql.
 */
public class PruebasContrato {

    private static final LocalDate FECHA = LocalDate.of(2026, 10, 26);

    public static void main(String[] args) throws Exception {
        String modo = args.length > 0 ? args[0].toLowerCase() : "ambos";
        Verificador v = new Verificador();

        if (modo.equals("json") || modo.equals("ambos")) {
            Path temporal = Files.createTempDirectory("protectora-pruebas");
            v.titulo("IMPLEMENTACIÓN JSON");
            try (FabricaDao fabrica = new FabricaDaoJson(temporal)) {
                ejecutar(v, fabrica);
            }
        }
        if (modo.equals("jdbc") || modo.equals("ambos")) {
            v.titulo("IMPLEMENTACIÓN JDBC");
            try (FabricaDao fabrica = FabricaDaoJdbc.desdeFichero(Entorno.CONFIGURACION_BD)) {
                ejecutar(v, fabrica);
            } catch (AlmacenamientoException e) {
                System.err.println("No se pudo usar la base de datos: " + e.getMessage()
                        + (e.getCause() != null ? " / " + e.getCause().getMessage() : ""));
                System.exit(2);
            }
        }
        System.exit(v.resumen());
    }

    private static Animal animal(String id, Especie especie, boolean disponible) {
        return new Animal(id, "Nombre" + id, especie, 3, EstadoSalud.SANO, TipoRegistro.RESCATADO, disponible);
    }

    static void ejecutar(Verificador v, FabricaDao fabrica) throws ProtectoraException {
        Entorno.limpiar(fabrica);
        AnimalDao animales = fabrica.animales();
        AdoptanteDao adoptantes = fabrica.adoptantes();
        AdopcionDao adopciones = fabrica.adopciones();

        // ---------- Animal: CRUD ----------
        v.titulo("Animal: CRUD y errores");
        v.comprobar(animales.listarTodos().isEmpty(), "listarTodos() sin datos devuelve lista vacía");
        animales.crear(animal("A1", Especie.PERRO, true));
        v.igual("Nombrea1".toLowerCase(), animales.buscarPorId("A1").orElseThrow().getNombre().toLowerCase(),
                "buscarPorId devuelve lo guardado");
        v.comprobar(animales.buscarPorId("A99").isEmpty(), "buscarPorId de un id inexistente -> Optional.empty");
        v.lanza(EntidadDuplicadaException.class, () -> animales.crear(animal("A1", Especie.GATO, true)),
                "crear con id repetido");
        v.lanza(EntidadNoEncontradaException.class, () -> animales.actualizar(animal("A99", Especie.GATO, true)),
                "actualizar un id inexistente");
        v.lanza(EntidadNoEncontradaException.class, () -> animales.eliminar("A99"),
                "eliminar un id inexistente");
        v.lanza(IllegalArgumentException.class, () -> animales.crear(null), "crear(null) es error del programador");
        v.lanza(IllegalArgumentException.class, () -> animales.buscarPorId(null), "buscarPorId(null)");
        v.lanza(IllegalArgumentException.class, () -> animales.buscarPorId("  "), "buscarPorId(id vacío)");
        Animal a1 = animales.buscarPorId("A1").orElseThrow();
        a1.setEstadoSalud(EstadoSalud.EN_TRATAMIENTO);
        animales.actualizar(a1);
        v.igual(EstadoSalud.EN_TRATAMIENTO, animales.buscarPorId("A1").orElseThrow().getEstadoSalud(),
                "actualizar cambia el dato");

        v.titulo("Animal: operaciones no CRUD");
        animales.crear(animal("A2", Especie.GATO, true));
        animales.crear(animal("A3", Especie.PERRO, false));
        v.igual(2, animales.buscarPorEspecie(Especie.PERRO).size(), "buscarPorEspecie(PERRO)");
        v.igual(0, animales.buscarPorEspecie(Especie.AVE).size(), "buscarPorEspecie sin resultados -> lista vacía");
        v.igual(2, animales.listarDisponibles().size(), "listarDisponibles");
        v.igual(2, animales.buscarPorEstadoSalud(EstadoSalud.SANO).size(), "buscarPorEstadoSalud");

        // ---------- Adoptante ----------
        v.titulo("Adoptante: CRUD, email único");
        adoptantes.crear(new Adoptante("P1", "Ana", "ana@correo.com", "600111222"));
        adoptantes.crear(new Adoptante("P2", "Luis", "luis@correo.com", null));
        v.comprobar(adoptantes.buscarPorId("P2").orElseThrow().getTelefono() == null,
                "un teléfono null se guarda y se recupera como null");
        v.lanza(EntidadDuplicadaException.class,
                () -> adoptantes.crear(new Adoptante("P1", "Otra", "otra@correo.com", null)),
                "crear adoptante con id repetido");
        v.lanza(EntidadDuplicadaException.class,
                () -> adoptantes.crear(new Adoptante("P3", "Otra", "ANA@correo.com", null)),
                "crear adoptante con email repetido (distinta capitalización)");
        v.igual("P2", adoptantes.buscarPorEmail("LUIS@Correo.com").orElseThrow().getId(),
                "buscarPorEmail ignora mayúsculas");
        v.comprobar(adoptantes.buscarPorEmail("nadie@correo.com").isEmpty(),
                "buscarPorEmail inexistente -> Optional.empty");
        v.lanza(EntidadDuplicadaException.class,
                () -> adoptantes.actualizar(new Adoptante("P2", "Luis", "ana@correo.com", null)),
                "actualizar con el email de otro adoptante");
        v.noLanza(() -> adoptantes.actualizar(new Adoptante("P2", "Luis G.", "luis@correo.com", "611")),
                "actualizar conservando el propio email");
        v.lanza(EntidadNoEncontradaException.class,
                () -> adoptantes.actualizar(new Adoptante("P99", "X", "x@correo.com", null)),
                "actualizar adoptante inexistente");

        // ---------- Adopcion ----------
        v.titulo("Adopción: CRUD y referencias");
        v.lanza(DatosInvalidosException.class,
                () -> adopciones.crear(new Adopcion("D1", "A99", "P1", FECHA, null)),
                "crear adopción con animal inexistente");
        v.lanza(DatosInvalidosException.class,
                () -> adopciones.crear(new Adopcion("D1", "A1", "P99", FECHA, null)),
                "crear adopción con adoptante inexistente");
        adopciones.crear(new Adopcion("D1", "A1", "P1", FECHA, null));
        Adopcion d1 = adopciones.buscarPorId("D1").orElseThrow();
        v.igual(FECHA, d1.getFecha(), "la fecha se guarda y se recupera igual");
        v.comprobar(d1.getObservaciones() == null, "observaciones null se recupera como null");
        v.lanza(EntidadDuplicadaException.class,
                () -> adopciones.crear(new Adopcion("D1", "A99", "P1", FECHA, null)),
                "id repetido + referencia inválida -> gana el id repetido");
        v.igual(1, adopciones.listarPorAnimal("A1").size(), "listarPorAnimal");
        v.igual(1, adopciones.listarPorAdoptante("P1").size(), "listarPorAdoptante");
        v.igual(0, adopciones.listarPorAdoptante("P2").size(), "listarPorAdoptante sin resultados -> vacía");
        v.lanza(EntidadNoEncontradaException.class,
                () -> adopciones.actualizar(new Adopcion("D99", "A1", "P99", FECHA, null)),
                "actualizar adopción inexistente (aunque la referencia también sea mala)");
        v.lanza(DatosInvalidosException.class,
                () -> adopciones.actualizar(new Adopcion("D1", "A99", "P1", FECHA, null)),
                "actualizar adopción apuntando a un animal inexistente");

        v.titulo("Integridad: no se borra lo que está referenciado");
        v.lanza(OperacionNoPermitidaException.class, () -> animales.eliminar("A1"),
                "eliminar un animal con adopciones");
        v.lanza(OperacionNoPermitidaException.class, () -> adoptantes.eliminar("P1"),
                "eliminar un adoptante con adopciones");
        adopciones.eliminar("D1");
        v.noLanza(() -> animales.eliminar("A1"), "eliminar el animal cuando ya no tiene adopciones");
        animales.crear(animal("A1", Especie.PERRO, true));

        // ---------- registrarAdopcion ----------
        v.titulo("registrarAdopcion (procedimiento almacenado en JDBC)");
        v.igual(1, adopciones.registrarAdopcion(new Adopcion("R1", "A1", "P1", FECHA, "Primera")),
                "devuelve el total de adopciones del adoptante (1)");
        v.comprobar(!animales.buscarPorId("A1").orElseThrow().isDisponible(),
                "el animal queda como no disponible");
        v.igual(1, adopciones.listarPorAnimal("A1").size(), "la adopción queda guardada");
        v.igual(2, adopciones.registrarAdopcion(new Adopcion("R2", "A2", "P1", FECHA, null)),
                "segunda adopción del mismo adoptante (2)");
        v.lanza(OperacionNoPermitidaException.class,
                () -> adopciones.registrarAdopcion(new Adopcion("R3", "A1", "P2", FECHA, null)),
                "adoptar un animal no disponible");
        v.lanza(EntidadNoEncontradaException.class,
                () -> adopciones.registrarAdopcion(new Adopcion("R3", "A99", "P2", FECHA, null)),
                "adoptar un animal inexistente");
        animales.crear(animal("A4", Especie.CONEJO, true));
        v.lanza(EntidadNoEncontradaException.class,
                () -> adopciones.registrarAdopcion(new Adopcion("R3", "A4", "P99", FECHA, null)),
                "adoptar con un adoptante inexistente");
        v.comprobar(animales.buscarPorId("A4").orElseThrow().isDisponible(),
                "tras un error el animal sigue disponible");
        v.lanza(EntidadDuplicadaException.class,
                () -> adopciones.registrarAdopcion(new Adopcion("R1", "A4", "P2", FECHA, null)),
                "adopción con un id que ya existe");
        v.comprobar(animales.buscarPorId("A4").orElseThrow().isDisponible(),
                "atomicidad: si falla el insert, el animal NO queda marcado como no disponible");
        v.lanza(OperacionNoPermitidaException.class,
                () -> adopciones.registrarAdopcion(new Adopcion("R1", "A1", "P2", FECHA, null)),
                "animal no disponible + id repetido -> gana 'no disponible'");
        v.lanza(IllegalArgumentException.class, () -> adopciones.registrarAdopcion(null),
                "registrarAdopcion(null)");

        Entorno.limpiar(fabrica);
        v.comprobar(animales.listarTodos().isEmpty() && adoptantes.listarTodos().isEmpty()
                && adopciones.listarTodos().isEmpty(), "limpieza final: todo vacío");
    }
}