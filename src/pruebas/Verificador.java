package pruebas;

import java.util.Objects;

/**
 * Mini-herramienta de pruebas (sin JUnit): cuenta aciertos y fallos y muestra una
 * línea por comprobación. Cada clase de pruebas termina con System.exit(resumen()).
 */
public final class Verificador {

    /** Acción que puede lanzar cualquier excepción. */
    public interface Accion {
        void ejecutar() throws Exception;
    }

    private int aciertos;
    private int fallos;

    public void titulo(String texto) {
        System.out.println("\n--- " + texto + " ---");
    }

    public void comprobar(boolean condicion, String descripcion) {
        if (condicion) {
            aciertos++;
            System.out.println("  OK    " + descripcion);
        } else {
            fallos++;
            System.out.println("  FALLO " + descripcion);
        }
    }

    public void igual(Object esperado, Object real, String descripcion) {
        boolean ok = Objects.equals(esperado, real);
        comprobar(ok, descripcion + (ok ? "" : " (esperado: " + esperado + ", real: " + real + ")"));
    }

    /** Comprueba que la acción lanza una excepción de ese tipo (o de una subclase). */
    public void lanza(Class<? extends Throwable> tipo, Accion accion, String descripcion) {
        try {
            accion.ejecutar();
            comprobar(false, descripcion + " (no lanzó " + tipo.getSimpleName() + ")");
        } catch (Throwable t) {
            boolean ok = tipo.isInstance(t);
            comprobar(ok, descripcion + " -> " + t.getClass().getSimpleName()
                    + (ok ? "" : " (esperada " + tipo.getSimpleName() + "): " + t.getMessage()));
        }
    }

    /** Comprueba que la acción termina sin excepción. */
    public void noLanza(Accion accion, String descripcion) {
        try {
            accion.ejecutar();
            comprobar(true, descripcion);
        } catch (Throwable t) {
            comprobar(false, descripcion + " (lanzó " + t + ")");
        }
    }

    /** Muestra el resumen y devuelve el código de salida del programa (0 = todo bien). */
    public int resumen() {
        System.out.println("\n=== " + aciertos + " comprobaciones correctas, " + fallos + " fallidas ===");
        return fallos == 0 ? 0 : 1;
    }
}