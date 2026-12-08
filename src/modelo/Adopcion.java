package modelo;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * Java Bean (Tema 3, 3.8.3): constructor sin argumentos, atributos privados
 * con get/set e implementa Serializable. Es lo que JSON-B necesita (Tema 4, 4.3.5).
 */
public class Adopcion implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;            // lo asigna el DAO al crear (0 = todavía no guardada)
    private int animalId;
    private int adoptanteId;
    private LocalDate fecha;   // Tema 4, 4.3.5.2: JSON-B trata java.time sin adaptadores
    private String observaciones;

    /** Constructor vacío: obligatorio para que JSON-B pueda reconstruir el objeto. */
    public Adopcion() {
    }

    /**
     * Constructor para el uso normal: pasa por los setters para validar los datos.
     * No recibe el ID: lo asigna el DAO al guardar la adopción.
     */
    public Adopcion(int animalId, int adoptanteId,
                    LocalDate fecha, String observaciones) {
        setAnimalId(animalId);
        setAdoptanteId(adoptanteId);
        setFecha(fecha);
        setObservaciones(observaciones);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("El ID de la adopción debe ser mayor que 0");
        }
        this.id = id;
    }

    public int getAnimalId() {
        return animalId;
    }

    public void setAnimalId(int animalId) {
        if (animalId <= 0) {
            throw new IllegalArgumentException("La adopción debe indicar el animal");
        }
        this.animalId = animalId;
    }

    public int getAdoptanteId() {
        return adoptanteId;
    }

    public void setAdoptanteId(int adoptanteId) {
        if (adoptanteId <= 0) {
            throw new IllegalArgumentException("La adopción debe indicar el adoptante");
        }
        this.adoptanteId = adoptanteId;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha de adopción es obligatoria");
        }
        this.fecha = fecha;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    @Override
    public String toString() {
        return "Adopcion [id: " + id + ", animal: " + animalId + ", adoptante: " + adoptanteId
                + ", fecha: " + fecha + ", observaciones: " + observaciones + "]";
    }
}
